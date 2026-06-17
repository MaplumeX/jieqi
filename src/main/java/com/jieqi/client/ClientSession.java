package com.jieqi.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.jieqi.domain.Color;
import com.jieqi.domain.Coord;
import com.jieqi.protocol.Json;
import com.jieqi.protocol.MessageType;
import com.jieqi.protocol.messages.ServerMessage;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 客户端会话状态机：登录 -> 匹配 -> 准备 -> 对局 -> 终局。
 * 由 JieqiClient 接收的 JSON 消息分发到对应的回调。
 */
public final class ClientSession implements JieqiClient.Listener {

    public interface Callback {
        void onInfo(String msg);
        void onError(String msg);
        void onBoard();
        void onGameState();
        void onGameOver(String winner, String reason);
    }

    private final JieqiClient client;
    private final Callback callback;

    private volatile String userId;
    private volatile String nickname;
    private volatile String roomId;
    private volatile String opponentId;
    private volatile String opponentNickname;
    private volatile String redNickname;
    private volatile String blackNickname;
    private volatile Color myColor;
    private volatile boolean gameStarted;
    private volatile boolean gameOver;

    /** 棋盘状态：x(0..8) y(0..9) -> 棋子字符串（如 "R.rook" 或 "B.hidden"）。 */
    private final Map<String, String> board = new HashMap<>();
    private volatile Color currentTurn;
    private volatile long stepStartTime;
    private volatile long stepDeadlineMs;
    private volatile int halfMoveClock;

    public ClientSession(String host, int port, Callback cb) throws Exception {
        this.client = new JieqiClient(new URI("ws://" + host + ":" + port));
        this.client.addListener(this);
        this.callback = cb;
    }

    public void connect() throws Exception {
        if (!client.connectBlocking()) throw new RuntimeException("连接失败");
    }

    public void close() {
        client.close();
    }

    public void register(String userId, String password, String nickname) {
        Map<String, Object> m = ServerMessage.of(MessageType.REGISTER);
        m.put("userId", userId);
        m.put("password", password);
        m.put("nickname", nickname);
        client.sendJson(m);
    }

    public void login(String userId, String password) {
        Map<String, Object> m = ServerMessage.of(MessageType.LOGIN);
        m.put("userId", userId);
        m.put("password", password);
        client.sendJson(m);
    }

    public void startMatch() {
        client.sendJson(ServerMessage.of(MessageType.START_MATCH));
    }

    public void cancelMatch() {
        client.sendJson(ServerMessage.of(MessageType.CANCEL_MATCH));
    }

    public void ready() {
        client.sendJson(ServerMessage.of(MessageType.READY));
    }

    public void move(Coord from, Coord to) {
        Map<String, Object> m = ServerMessage.of(MessageType.MOVE);
        m.put("fromX", from.xWire());
        m.put("fromY", from.y());
        m.put("toX", to.xWire());
        m.put("toY", to.y());
        m.put("isFlip", false);
        client.sendJson(m);
    }

    public void resign() {
        client.sendJson(ServerMessage.of(MessageType.RESIGN));
    }

    public void ping() {
        Map<String, Object> m = ServerMessage.of(MessageType.PING);
        m.put("timestamp", System.currentTimeMillis());
        client.sendJson(m);
    }

    // ---------- Listener ----------

    @Override
    public void onOpen() {
        callback.onInfo("已连接到服务器");
    }

    @Override
    public void onMessage(JsonNode node) {
        String mt = node.has("messageType") ? node.get("messageType").asText() : "";
        MessageType t = MessageType.fromWire(mt);
        if (t == null) {
            // 未知消息静默忽略
            return;
        }
        switch (t) {
            case LOGIN_RESULT -> handleLoginResult(node);
            case MATCH_SUCCESS -> handleMatchSuccess(node);
            case ROOM_INFO -> handleRoomInfo(node);
            case GAME_START -> handleGameStart(node);
            case MOVE_RESULT -> handleMoveResult(node);
            case GAME_OVER -> handleGameOver(node);
            case TIMEOUT -> handleTimeout(node);
            case ERROR -> handleError(node);
            case PONG -> { /* ignore */ }
            default -> {}
        }
    }

    @Override
    public void onClose(int code, String reason) {
        callback.onInfo("连接已关闭 (code=" + code + ", reason=" + reason + ")");
    }

    @Override
    public void onError(Exception ex) {
        callback.onError("连接错误: " + ex.getMessage());
    }

    private void handleLoginResult(JsonNode node) {
        boolean success = node.path("success").asBoolean(false);
        String msg = node.path("message").asText();
        if (success) {
            this.userId = node.path("userId").asText();
            callback.onInfo("登录成功: " + this.userId);
        } else {
            int code = node.path("code").asInt();
            callback.onError("登录失败: " + msg + " (code=" + code + ")");
        }
    }

    private void handleMatchSuccess(JsonNode node) {
        this.roomId = node.path("roomId").asText();
        String oppId = node.path("opponentId").asText("");
        String oppNick = node.path("opponentNickname").asText("");
        if (!oppId.isEmpty()) {
            this.opponentId = oppId;
            this.opponentNickname = oppNick;
        }
        if (oppId.isEmpty()) {
            callback.onInfo("匹配中，等待对手... roomId=" + roomId);
        } else {
            callback.onInfo("匹配成功: roomId=" + roomId + " 对手=" + oppId + "(" + oppNick + ")");
            callback.onInfo("请按 ready 准备");
        }
    }

    private void handleRoomInfo(JsonNode node) {
        boolean oppReady = node.path("opponentReady").asBoolean(false);
        callback.onInfo("对手准备状态: " + (oppReady ? "已准备" : "未准备"));
    }

    private void handleGameStart(JsonNode node) {
        this.gameStarted = true;
        this.gameOver = false;
        this.myColor = Color.fromWire(node.path("yourColor").asText());
        this.currentTurn = Color.fromWire(node.path("turn").asText(
                node.path("firstHand").asText()));
        this.stepStartTime = node.path("stepStartTime").asLong(System.currentTimeMillis());
        this.stepDeadlineMs = node.path("stepDeadlineMs").asLong(65_000L);
        this.halfMoveClock = node.path("halfMoveClock").asInt(0);
        if (node.has("redNickname") && node.has("blackNickname")) {
            // 用于 UI 显示对手昵称
            this.redNickname = node.path("redNickname").asText();
            this.blackNickname = node.path("blackNickname").asText();
        }
        // 解析 initialBoard
        board.clear();
        JsonNode arr = node.get("initialBoard");
        if (arr != null && arr.isArray()) {
            for (JsonNode item : arr) {
                String x = item.path("x").asText();
                int y = item.path("y").asInt();
                String color = item.path("color").asText();
                String type = item.path("type").asText();
                boolean revealed = item.path("revealed").asBoolean();
                String key = x + y;
                String val = color + ":" + (revealed ? type : "?");
                board.put(key, val);
            }
        }
        callback.onInfo("gameStart! 你的阵营=" + myColor.wire() + " 先手=" + currentTurn.wire());
        callback.onBoard();
        callback.onGameState();
    }

    private void handleMoveResult(JsonNode node) {
        boolean valid = node.path("valid").asBoolean(false);
        if (!valid) {
            String msg = node.path("message").asText();
            int code = node.path("errorCode").asInt();
            callback.onError("非法走子: " + msg + " (code=" + code + ")");
            return;
        }
        JsonNode mv = node.path("move");
        String fromX = mv.path("fromX").asText();
        int fromY = mv.path("fromY").asInt();
        String toX = mv.path("toX").asText();
        int toY = mv.path("toY").asInt();
        String moverColor = node.path("moverColor").asText();
        String flip = node.path("flipResult").asText(null);
        String captured = node.path("capturedType").asText(null);

        // 服务器权威的计时/回合/无吃子半步
        if (node.has("turn")) {
            Color t = Color.fromWire(node.path("turn").asText());
            if (t != null) currentTurn = t;
        }
        if (node.has("stepStartTime")) {
            stepStartTime = node.path("stepStartTime").asLong();
        }
        if (node.has("stepDeadlineMs")) {
            stepDeadlineMs = node.path("stepDeadlineMs").asLong();
        }
        if (node.has("halfMoveClock")) {
            halfMoveClock = node.path("halfMoveClock").asInt();
        }

        // 更新本地棋盘
        String fromKey = fromX + fromY;
        String toKey = toX + toY;
        String movingPiece = board.remove(fromKey);
        if (movingPiece == null) {
            movingPiece = moverColor + ":?";
        }
        if (flip != null && !flip.isEmpty() && !flip.equals("null")) {
            String existingColor = movingPiece.contains(":") ? movingPiece.substring(0, movingPiece.indexOf(':')) : moverColor;
            movingPiece = existingColor + ":" + flip;
        }
        board.remove(toKey);
        board.put(toKey, movingPiece);

        Color mover = Color.fromWire(moverColor);
        if (mover != null && currentTurn == null) currentTurn = mover.opponent();

        String capMsg = (captured != null && !captured.equals("null")) ? " 吃子=" + captured : "";
        callback.onInfo((mover == null ? "?" : mover.wire()) + " 走子 " + fromX + fromY + "->" + toX + toY
                + (flip != null && !flip.equals("null") ? " 翻明=" + flip : "") + capMsg);
        callback.onBoard();
        callback.onGameState();
    }

    private void handleGameOver(JsonNode node) {
        this.gameOver = true;
        String winner = node.path("winner").asText();
        String reason = node.path("reason").asText();
        callback.onGameOver(winner, reason);
    }

    private void handleTimeout(JsonNode node) {
        String loserId = node.path("loserId").asText("");
        String winnerId = node.path("winnerId").asText("");
        callback.onInfo("超时: loserId=" + loserId + " winnerId=" + winnerId);
    }

    private void handleError(JsonNode node) {
        int code = node.path("code").asInt();
        String message = node.path("message").asText();
        callback.onError("[error " + code + "] " + message);
    }

    // ---------- getters ----------

    public String userId() { return userId; }
    public String nickname() { return nickname; }
    public String roomId() { return roomId; }
    public String opponentId() { return opponentId; }
    public String opponentNickname() { return opponentNickname; }
    public String redNickname() { return redNickname; }
    public String blackNickname() { return blackNickname; }
    public Color myColor() { return myColor; }
    public Color currentTurn() { return currentTurn; }
    public boolean gameStarted() { return gameStarted; }
    public boolean gameOver() { return gameOver; }
    public long stepStartTime() { return stepStartTime; }
    public long stepDeadlineMs() { return stepDeadlineMs; }
    public int halfMoveClock() { return halfMoveClock; }
    public Map<String, String> board() { return Map.copyOf(board); }
    public Optional<String> pieceAt(String x, int y) { return Optional.ofNullable(board.get(x + y)); }

    /** 距离本步超时还剩多少毫秒（可能为负，表示已超时）。 */
    public long stepRemainingMs() {
        long now = System.currentTimeMillis();
        return (stepStartTime + stepDeadlineMs) - now;
    }
}
