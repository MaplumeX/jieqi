package com.jieqi.server;

import com.fasterxml.jackson.databind.JsonNode;
import com.jieqi.account.Account;
import com.jieqi.account.AccountStore;
import com.jieqi.common.ErrorCode;
import com.jieqi.domain.Color;
import com.jieqi.domain.Coord;
import com.jieqi.game.Game;
import com.jieqi.game.MoveBroadcaster;
import com.jieqi.game.MoveResult;
import com.jieqi.protocol.Fields;
import com.jieqi.protocol.Json;
import com.jieqi.protocol.MessageType;
import com.jieqi.protocol.messages.MoveMessage;
import com.jieqi.protocol.messages.ServerMessage;
import com.jieqi.room.Room;
import com.jieqi.room.RoomStore;
import com.jieqi.room.UserSession;
import com.jieqi.room.WebSocketChannel;
import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 揭棋 WebSocket 服务器。默认端口 8887。
 *
 * 维护：
 *  - sessionByConn: WebSocket 连接 -> UserSession
 *  - sessionByUser: userId -> UserSession（用于重复登录判定）
 *
 * 所有消息处理在 WebSocketServer 的事件线程内完成。
 */
public final class JieqiWebSocketServer extends WebSocketServer {

    private static final Logger log = LoggerFactory.getLogger(JieqiWebSocketServer.class);

    private final Map<WebSocket, UserSession> sessionByConn = new ConcurrentHashMap<>();
    private final Map<String, UserSession> sessionByUser = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "jieqi-timeout");
        t.setDaemon(true);
        return t;
    });

    public JieqiWebSocketServer(int port) {
        super(new InetSocketAddress(port));
        setReuseAddr(true);
    }

    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        log.info("OPEN {}", conn.getRemoteSocketAddress());
        WebSocketChannel ch = new JavaWebSocketChannel(conn);
        UserSession session = new UserSession(conn.getRemoteSocketAddress().toString(), ch);
        sessionByConn.put(conn, session);
    }

    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        log.info("CLOSE {} code={} reason={} remote={}", conn.getRemoteSocketAddress(), code, reason, remote);
        UserSession session = sessionByConn.remove(conn);
        if (session == null) return;
        handleDisconnect(session);
    }

    @Override
    public void onMessage(WebSocket conn, String message) {
        UserSession session = sessionByConn.get(conn);
        if (session == null) return;
        try {
            handle(session, message);
        } catch (Exception e) {
            log.error("处理消息异常: {}", message, e);
            sendError(session, ErrorCode.JSON_FORMAT_ERROR.code(), "JSON 处理失败");
        }
    }

    @Override
    public void onError(WebSocket conn, Exception ex) {
        log.error("WebSocket error", ex);
    }

    @Override
    public void onStart() {
        log.info("揭棋服务器已启动，端口 {}", getPort());
        // 启动超时调度
        scheduler.scheduleAtFixedRate(this::checkTimeouts, 500, 500, TimeUnit.MILLISECONDS);
    }

    public void shutdown() {
        try {
            scheduler.shutdownNow();
        } finally {
            try { stop(0); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }

    private void checkTimeouts() {
        for (Room room : RoomStore.getInstance().allRooms()) {
            Game game = room.game();
            if (game == null || game.isFinished()) continue;
            if (game.checkTimeout()) {
                // 超时：判当前方负
                MoveBroadcaster.sendTimeout(room, game);
                room.finishGame();
            }
        }
    }

    // ---------- dispatch ----------

    private void handle(UserSession session, String raw) {
        JsonNode root;
        try {
            root = Json.parse(raw);
        } catch (Exception e) {
            sendError(session, ErrorCode.JSON_FORMAT_ERROR.code(), "JSON 格式错误");
            return;
        }
        Optional<String> mtOpt = Fields.messageType(root);
        if (mtOpt.isEmpty()) {
            sendError(session, ErrorCode.JSON_FORMAT_ERROR.code(), "缺少 messageType");
            return;
        }
        MessageType mt = MessageType.fromWire(mtOpt.get());
        if (mt == null) {
            // 静默忽略未知 messageType
            log.warn("未知 messageType: {}", mtOpt.get());
            return;
        }
        switch (mt) {
            case REGISTER -> handleRegister(session, root);
            case LOGIN -> handleLogin(session, root);
            case START_MATCH -> handleStartMatch(session);
            case CANCEL_MATCH -> handleCancelMatch(session);
            case READY -> handleReady(session);
            case MOVE -> handleMove(session, root);
            case RESIGN -> handleResign(session);
            case PING -> handlePing(session, root);
            case REQUEST_FIRST_HAND -> {
                // 兼容字段，PRD 中标为可选/兼容；我们不修改先后手判定，静默忽略。
                log.debug("收到 requestFirstHand（兼容字段，已忽略）");
            }
            default -> log.warn("非预期服务端处理 messageType: {}", mt);
        }
    }

    // ---------- account ----------

    private void handleRegister(UserSession session, JsonNode root) {
        String userId = Fields.str(root, "userId").orElse(null);
        String password = Fields.str(root, "password").orElse(null);
        String nickname = Fields.str(root, "nickname").orElse(null);
        if (userId == null || password == null || nickname == null) {
            sendError(session, ErrorCode.JSON_FORMAT_ERROR.code(), "register 字段不完整");
            return;
        }
        AccountStore.RegisterResult r = AccountStore.getInstance().register(userId, password, nickname);
        if (r == AccountStore.RegisterResult.SUCCESS) {
            session.send(Json.toCompactJson(ServerMessage.loginResult(true, "注册成功", userId)));
        } else {
            session.send(Json.toCompactJson(ServerMessage.loginResult(false, "userId 已存在", null)));
        }
    }

    private void handleLogin(UserSession session, JsonNode root) {
        String userId = Fields.str(root, "userId").orElse(null);
        String password = Fields.str(root, "password").orElse(null);
        if (userId == null || password == null) {
            sendError(session, ErrorCode.JSON_FORMAT_ERROR.code(), "Login 字段不完整");
            return;
        }
        AccountStore.LoginResponse resp = AccountStore.getInstance().login(userId, password);
        if (resp.result == AccountStore.LoginResult.SUCCESS) {
            // 重复登录检测
            UserSession existing = sessionByUser.get(userId);
            if (existing != null && existing != session && existing.channel().isOpen()) {
                session.send(Json.toCompactJson(ServerMessage.loginResult(false, "重复登录", null)));
                sendError(session, ErrorCode.DUPLICATE_LOGIN.code(), ErrorCode.DUPLICATE_LOGIN.message());
                return;
            }
            session.setAccount(resp.account);
            sessionByUser.put(userId, session);
            session.send(Json.toCompactJson(ServerMessage.loginResult(true, "登录成功", userId)));
        } else if (resp.result == AccountStore.LoginResult.NOT_FOUND) {
            sendError(session, ErrorCode.LOGIN_FAILED.code(), ErrorCode.LOGIN_FAILED.message());
        } else {
            sendError(session, ErrorCode.LOGIN_FAILED.code(), ErrorCode.LOGIN_FAILED.message());
        }
    }

    // ---------- match / room ----------

    private void handleStartMatch(UserSession session) {
        if (!requireLogin(session)) return;
        RoomStore.getInstance().matchOrJoin(session);
    }

    private void handleCancelMatch(UserSession session) {
        if (!requireLogin(session)) return;
        RoomStore.getInstance().cancelMatch(session);
    }

    private void handleReady(UserSession session) {
        if (!requireLogin(session)) return;
        Room room = RoomStore.getInstance().get(session.currentRoomId());
        if (room == null) {
            sendError(session, ErrorCode.ROOM_NOT_FOUND.code(), ErrorCode.ROOM_NOT_FOUND.message());
            return;
        }
        room.markReady(session);
        // 通知对方「对手已准备」
        UserSession opp = room.redSession() == session ? room.blackSession() : room.redSession();
        if (opp != null) {
            opp.send(Json.toCompactJson(ServerMessage.roomInfo(true)));
        }
    }

    // ---------- move ----------

    private void handleMove(UserSession session, JsonNode root) {
        if (!requireLogin(session)) return;
        Room room = RoomStore.getInstance().get(session.currentRoomId());
        if (room == null || room.state() != Room.State.IN_GAME) {
            sendError(session, ErrorCode.ROOM_NOT_FOUND.code(), "房间不存在或未开局");
            return;
        }
        Game game = room.game();
        if (game == null) {
            sendError(session, ErrorCode.ROOM_NOT_FOUND.code(), "对局未开始");
            return;
        }
        Optional<MoveMessage> mm = MoveMessage.parse(root);
        if (mm.isEmpty()) {
            MoveResult illegal = MoveResult.illegal("move 字段不完整");
            MoveBroadcaster.sendIllegalMove(session, illegal);
            return;
        }
        Coord from;
        Coord to;
        try {
            from = Coord.of(mm.get().fromX(), mm.get().fromY());
            to = Coord.of(mm.get().toX(), mm.get().toY());
        } catch (IllegalArgumentException e) {
            MoveResult illegal = MoveResult.illegal("坐标越界");
            MoveBroadcaster.sendIllegalMove(session, illegal);
            return;
        }
        MoveResult result = game.applyMove(session.userId(), from, to, mm.get().isFlip());

        if (!result.valid()) {
            MoveBroadcaster.sendIllegalMove(session, result);
            return;
        }
        MoveBroadcaster.broadcastValidMove(room, game, result);

        if (game.isFinished()) {
            room.finishGame();
            // 房间在终局后保留一段时间以便客户端拉取；这里直接关闭房间
            // RoomStore.getInstance().remove(room.roomId());
        }
    }

    private void handleResign(UserSession session) {
        if (!requireLogin(session)) return;
        Room room = RoomStore.getInstance().get(session.currentRoomId());
        if (room == null) {
            sendError(session, ErrorCode.ROOM_NOT_FOUND.code(), ErrorCode.ROOM_NOT_FOUND.message());
            return;
        }
        Game game = room.game();
        if (game == null || game.isFinished()) {
            sendError(session, ErrorCode.ROOM_NOT_FOUND.code(), "对局不存在或已结束");
            return;
        }
        game.resign(session.userId());
        MoveBroadcaster.broadcastGameOver(room, game);
        room.finishGame();
    }

    private void handlePing(UserSession session, JsonNode root) {
        long ts = Fields.longVal(root, "timestamp").orElse(Instant.now().toEpochMilli());
        session.send(Json.toCompactJson(ServerMessage.pong(ts)));
    }

    // ---------- disconnect ----------

    private void handleDisconnect(UserSession session) {
        if (session.userId() != null) {
            sessionByUser.remove(session.userId());
        }
        Room room = session.currentRoomId() == null ? null : RoomStore.getInstance().get(session.currentRoomId());
        if (room != null) {
            Game game = room.game();
            if (game != null && !game.isFinished()) {
                game.disconnect(session.userId());
                MoveBroadcaster.broadcastGameOver(room, game);
                room.finishGame();
            } else if (room.state() == Room.State.WAITING || room.state() == Room.State.READY_PENDING) {
                room.leave(session);
                if (room.isEmpty()) {
                    RoomStore.getInstance().remove(room.roomId());
                }
            }
        }
    }

    // ---------- helpers ----------

    private boolean requireLogin(UserSession session) {
        if (!session.isLoggedIn()) {
            sendError(session, ErrorCode.LOGIN_FAILED.code(), "未登录");
            return false;
        }
        return true;
    }

    private void sendError(UserSession session, int code, String message) {
        session.send(Json.toCompactJson(ServerMessage.error(code, message)));
    }
}
