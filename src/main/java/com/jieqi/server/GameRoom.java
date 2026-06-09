package com.jieqi.server;

import com.jieqi.domain.ApplyResult;
import com.jieqi.domain.Color;
import com.jieqi.domain.Game;
import com.jieqi.domain.Move;
import com.jieqi.protocol.Json;
import com.jieqi.protocol.MessageTypes;
import com.jieqi.protocol.Messages;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

final class GameRoom {
    private static final long TURN_LIMIT_MS = 60_000L;
    private static final long NETWORK_GRACE_MS = 5_000L;
    private static final long PRE_GAME_WAIT_MS = 10_000L;
    private static final int LOBBY_POLL_MS = 200;

    final String roomId = "room-" + UUID.randomUUID().toString().substring(0, 8);
    private final PlayerConnection first;
    private final PlayerConnection second;
    private final Random random = new Random();
    private final Game game = new Game(random);
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final RecordWriter recordWriter = new RecordWriter();
    private PlayerConnection red;
    private PlayerConnection black;
    private volatile long turnStartTime = System.currentTimeMillis();

    GameRoom(PlayerConnection first, PlayerConnection second) {
        this.first = first;
        this.second = second;
    }

    void start() {
        try {
            sendMatchSuccess();
            collectPreGameMessages();
            if (!first.matching || !second.matching) {
                return;
            }
            assignColors(chooseRedPlayer());
            turnStartTime = System.currentTimeMillis();
            sendStart(red, black);
            sendStart(black, red);
            scheduler.scheduleAtFixedRate(this::checkTimeout, 1, 1, TimeUnit.SECONDS);
            Thread redThread = new Thread(() -> readLoop(red), "red-reader");
            Thread blackThread = new Thread(() -> readLoop(black), "black-reader");
            redThread.start();
            blackThread.start();
            redThread.join();
            blackThread.join();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } finally {
            scheduler.shutdownNow();
            first.close();
            second.close();
            recordWriter.save(roomId, game.notation());
        }
    }

    private void sendMatchSuccess() {
        first.send(Messages.matchSuccess(roomId, second.userId, second.nickname));
        second.send(Messages.matchSuccess(roomId, first.userId, first.nickname));
    }

    private void collectPreGameMessages() {
        long deadline = System.currentTimeMillis() + PRE_GAME_WAIT_MS;
        while (System.currentTimeMillis() < deadline && first.matching && second.matching) {
            if (first.ready && second.ready) {
                break;
            }
            readLobbyMessage(first, deadline);
            readLobbyMessage(second, deadline);
        }
        clearTimeout(first);
        clearTimeout(second);
    }

    private void readLobbyMessage(PlayerConnection player, long deadline) {
        long remaining = deadline - System.currentTimeMillis();
        if (remaining <= 0 || !player.matching) {
            return;
        }
        try {
            player.socket.setSoTimeout((int) Math.min(LOBBY_POLL_MS, remaining));
            String line = player.in.readLine();
            if (line == null) {
                player.matching = false;
                return;
            }
            handleLobbyMessage(player, Json.asObject(Json.parse(line)));
        } catch (SocketTimeoutException ignored) {
            // 没有大厅消息时继续等待另一方，超时后自动开局。
        } catch (RuntimeException ex) {
            player.send(Messages.error(400, "大厅消息格式错误: " + ex.getMessage()));
        } catch (IOException ex) {
            player.matching = false;
        } finally {
            clearTimeout(player);
        }
    }

    private void handleLobbyMessage(PlayerConnection player, Map<String, Object> message) {
        String type = MessageTypes.typeOf(message);
        if (MessageTypes.LOGIN.equalsIgnoreCase(type) || MessageTypes.REGISTER.equalsIgnoreCase(type)) {
            player.applyIdentity(message);
            player.send(Messages.loginResult(player.userId));
            sendMatchSuccess();
            return;
        }
        if (MessageTypes.START_MATCH.equalsIgnoreCase(type)) {
            player.send(Messages.roomInfo(opponentOf(player).ready));
            return;
        }
        if (MessageTypes.READY.equalsIgnoreCase(type)) {
            player.ready = true;
            sendRoomInfo();
            return;
        }
        if (MessageTypes.REQUEST_FIRST_HAND.equalsIgnoreCase(type)) {
            player.wannaFirst = Boolean.TRUE.equals(message.get("wannaFirst"));
            return;
        }
        if (MessageTypes.CANCEL_MATCH.equalsIgnoreCase(type)) {
            player.matching = false;
            opponentOf(player).send(Messages.error(409, "对手取消匹配"));
            return;
        }
        if (MessageTypes.PING.equalsIgnoreCase(type)) {
            player.send(Messages.pong(message.getOrDefault("timestamp", System.currentTimeMillis())));
            return;
        }
        player.send(Messages.error(404, "匹配阶段不支持的 messageType: " + type));
    }

    private void sendRoomInfo() {
        first.send(Messages.roomInfo(second.ready));
        second.send(Messages.roomInfo(first.ready));
    }

    private PlayerConnection chooseRedPlayer() {
        Boolean firstWants = first.wannaFirst;
        Boolean secondWants = second.wannaFirst;
        if (firstWants != null && secondWants != null) {
            if (firstWants && !secondWants) {
                return first;
            }
            if (!firstWants && secondWants) {
                return second;
            }
        } else if (firstWants != null) {
            return firstWants ? first : second;
        } else if (secondWants != null) {
            return secondWants ? second : first;
        }
        return random.nextBoolean() ? first : second;
    }

    private void assignColors(PlayerConnection redPlayer) {
        red = redPlayer;
        black = redPlayer == first ? second : first;
        red.color = Color.RED;
        black.color = Color.BLACK;
    }

    private PlayerConnection opponentOf(PlayerConnection player) {
        return player == first ? second : first;
    }

    private void clearTimeout(PlayerConnection player) {
        try {
            player.socket.setSoTimeout(0);
        } catch (IOException ignored) {
        }
    }

    private void sendStart(PlayerConnection self, PlayerConnection opponent) {
        self.send(Json.obj(
                MessageTypes.MESSAGE_TYPE, MessageTypes.GAME_START,
                "roomId", roomId,
                "redPlayerId", red.userId,
                "blackPlayerId", black.userId,
                "opponentId", opponent.userId,
                "yourColor", self.color.wire(),
                "firstHand", self.color == Color.RED,
                "turn", game.turn().wire(),
                "turnStartTime", turnStartTime,
                "initialBoard", game.board().publicCells()
        ));
    }

    private void readLoop(PlayerConnection player) {
        try {
            String line;
            while (!game.over() && (line = player.in.readLine()) != null) {
                handle(player, line);
            }
        } catch (IOException ex) {
            if (!game.over()) {
                synchronized (game) {
                    if (!game.over()) {
                        game.resign(player.color);
                        broadcastGameOver();
                    }
                }
            }
        }
    }

    private void handle(PlayerConnection player, String line) {
        Map<String, Object> message;
        try {
            message = Json.asObject(Json.parse(line));
        } catch (RuntimeException ex) {
            player.send(Messages.error(400, "JSON 格式错误: " + ex.getMessage()));
            return;
        }
        String type = MessageTypes.typeOf(message);
        if (MessageTypes.LOGIN.equalsIgnoreCase(type) || MessageTypes.REGISTER.equalsIgnoreCase(type)) {
            player.applyIdentity(message);
            player.send(Messages.loginResult(player.userId));
            return;
        }
        if (MessageTypes.START_MATCH.equalsIgnoreCase(type)) {
            player.send(Messages.roomInfo("对局已经开始"));
            return;
        }
        if (MessageTypes.READY.equalsIgnoreCase(type)) {
            player.ready = true;
            sendRoomInfo();
            return;
        }
        if (MessageTypes.REQUEST_FIRST_HAND.equalsIgnoreCase(type)) {
            player.send(Messages.error(409, "对局已经开始，不能再请求先手"));
            return;
        }
        if (MessageTypes.CANCEL_MATCH.equalsIgnoreCase(type)) {
            handleResign(player);
            return;
        }
        if (MessageTypes.PING.equalsIgnoreCase(type)) {
            player.send(Messages.pong(message.getOrDefault("timestamp", System.currentTimeMillis())));
            return;
        }
        if (MessageTypes.RESIGN.equalsIgnoreCase(type) || "resign".equalsIgnoreCase(type)) {
            handleResign(player);
            return;
        }
        if (!MessageTypes.MOVE.equalsIgnoreCase(type)) {
            player.send(Messages.error(404, "不支持的 messageType: " + type));
            return;
        }
        handleMove(player, message);
    }

    private void handleMove(PlayerConnection player, Map<String, Object> message) {
        long serverReceiveTime = System.currentTimeMillis();
        Move move;
        try {
            move = Move.fromMessage(message);
        } catch (RuntimeException ex) {
            player.send(Messages.invalidMove(ex.getMessage()));
            return;
        }

        synchronized (game) {
            ApplyResult result = game.apply(player.color, move, serverReceiveTime);
            if (!result.valid()) {
                player.send(Messages.invalidMove(result.reason(), move, game.turn().wire()));
                return;
            }
            long serverSendTime = System.currentTimeMillis();
            turnStartTime = serverSendTime;
            Map<String, Object> response = Json.obj(
                    MessageTypes.MESSAGE_TYPE, MessageTypes.MOVE_RESULT,
                    "success", true,
                    "valid", true,
                    "move", move.toJsonObject(result.flipResult(), serverReceiveTime, serverSendTime),
                    "turn", game.over() ? null : game.turn().wire(),
                    "turnStartTime", turnStartTime,
                    "serverReceiveTime", serverReceiveTime,
                    "serverSendTime", serverSendTime,
                    "board", game.board().publicCells()
            );
            if (result.flipResult() != null) {
                response.put("flipResult", result.flipResult().wire);
                response.put("type", result.flipResult().code);
            }
            sendMoveResult(player, response, result);
            if (game.over()) {
                broadcastGameOver();
            }
        }
    }

    private void sendMoveResult(PlayerConnection mover, Map<String, Object> response, ApplyResult result) {
        PieceCapture capture = PieceCapture.from(result);
        if (capture == null) {
            broadcast(response);
            return;
        }
        if (capture.visible) {
            response.put("captured", capture.type);
            broadcast(response);
            return;
        }
        Map<String, Object> moverResponse = new LinkedHashMap<>(response);
        moverResponse.put("captured", capture.type);
        mover.send(moverResponse);
        opponentOf(mover).send(response);
    }

    private void handleResign(PlayerConnection player) {
        synchronized (game) {
            if (!game.over()) {
                game.resign(player.color);
                broadcastGameOver();
            }
        }
    }

    private void checkTimeout() {
        synchronized (game) {
            if (game.over()) {
                return;
            }
            long elapsed = System.currentTimeMillis() - turnStartTime;
            if (elapsed <= TURN_LIMIT_MS + NETWORK_GRACE_MS) {
                return;
            }
            Color loser = game.turn();
            game.timeout(loser);
            PlayerConnection loserConn = loser == Color.RED ? red : black;
            PlayerConnection winnerConn = loser == Color.RED ? black : red;
            broadcast(Json.obj(
                    MessageTypes.MESSAGE_TYPE, MessageTypes.TIMEOUT,
                    "loserId", loserConn.userId,
                    "winnerId", winnerConn.userId,
                    "reason", "timeout"
            ));
            broadcastGameOver();
        }
    }

    private void broadcastGameOver() {
        PlayerConnection winnerConn = game.winner() == null ? null : (game.winner() == Color.RED ? red : black);
        broadcast(Json.obj(
                MessageTypes.MESSAGE_TYPE, MessageTypes.GAME_OVER,
                "winner", game.winner() == null ? "draw" : game.winner().wire(),
                "winnerId", winnerConn == null ? null : winnerConn.userId,
                "reason", publicReason(game.resultReason()),
                "record", game.notation()
        ));
        closePlayers();
    }

    private static String publicReason(String reason) {
        if ("kingCaptured".equals(reason)) {
            return "checkmate";
        }
        return reason;
    }

    private void closePlayers() {
        first.close();
        second.close();
    }

    private void broadcast(Map<String, Object> message) {
        red.send(message);
        black.send(message);
    }

    private record PieceCapture(String type, boolean visible) {
        static PieceCapture from(ApplyResult result) {
            if (result.capturedPiece() == null) {
                return null;
            }
            return new PieceCapture(result.capturedPiece().realType.wire, result.capturedPiece().visible);
        }
    }
}
