package com.jieqi.server;

import com.jieqi.domain.ApplyResult;
import com.jieqi.domain.Color;
import com.jieqi.domain.Game;
import com.jieqi.domain.Move;
import com.jieqi.protocol.Json;
import com.jieqi.protocol.MessageTypes;
import com.jieqi.protocol.Messages;
import java.io.IOException;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

final class GameRoom {
    private static final long TURN_LIMIT_MS = 60_000L;
    private static final long NETWORK_GRACE_MS = 5_000L;

    final String roomId = "room-" + UUID.randomUUID().toString().substring(0, 8);
    private final PlayerConnection red;
    private final PlayerConnection black;
    private final Game game = new Game(new Random());
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final RecordWriter recordWriter = new RecordWriter();
    private volatile long turnStartTime = System.currentTimeMillis();

    GameRoom(PlayerConnection red, PlayerConnection black) {
        this.red = red;
        this.black = black;
        red.color = Color.RED;
        black.color = Color.BLACK;
    }

    void start() {
        try {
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
            red.close();
            black.close();
            recordWriter.save(roomId, game.notation());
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
            Object userId = message.get("userId");
            if (userId != null && !String.valueOf(userId).isBlank()) {
                player.userId = String.valueOf(userId);
            }
            player.send(Messages.loginResult(player.userId));
            return;
        }
        if (MessageTypes.PING.equalsIgnoreCase(type)) {
            player.send(Messages.pong(message.getOrDefault("timestamp", System.currentTimeMillis())));
            return;
        }
        if (MessageTypes.RESIGN.equalsIgnoreCase(type) || "resign".equalsIgnoreCase(type)) {
            synchronized (game) {
                if (!game.over()) {
                    game.resign(player.color);
                    broadcastGameOver();
                }
            }
            return;
        }
        if (!MessageTypes.MOVE.equalsIgnoreCase(type)) {
            player.send(Messages.error(404, "不支持的 messageType: " + type));
            return;
        }
        handleMove(player, message);
    }

    private void handleMove(PlayerConnection player, Map<String, Object> message) {
        Move move;
        try {
            move = Move.fromMessage(message);
        } catch (RuntimeException ex) {
            player.send(Messages.invalidMove(ex.getMessage()));
            return;
        }

        synchronized (game) {
            ApplyResult result = game.apply(player.color, move);
            if (!result.valid()) {
                player.send(Messages.invalidMove(result.reason(), move, game.turn().wire()));
                return;
            }
            turnStartTime = System.currentTimeMillis();
            Map<String, Object> response = Json.obj(
                    MessageTypes.MESSAGE_TYPE, MessageTypes.MOVE_RESULT,
                    "success", true,
                    "valid", true,
                    "move", move.toJsonObject(),
                    "turn", game.over() ? null : game.turn().wire(),
                    "turnStartTime", turnStartTime,
                    "board", game.board().publicCells()
            );
            if (result.flipResult() != null) {
                response.put("flipResult", result.flipResult().wire);
                response.put("type", result.flipResult().code);
            }
            if (result.capturedPiece() != null) {
                response.put("captured", result.capturedPiece().realType.wire);
            }
            broadcast(response);
            if (game.over()) {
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
                "reason", game.resultReason(),
                "record", game.notation()
        ));
    }

    private void broadcast(Map<String, Object> message) {
        red.send(message);
        black.send(message);
    }
}
