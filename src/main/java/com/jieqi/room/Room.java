package com.jieqi.room;

import com.jieqi.account.Account;
import com.jieqi.domain.Color;
import com.jieqi.game.Game;
import com.jieqi.protocol.MessageType;
import com.jieqi.protocol.messages.ServerMessage;

import java.util.Map;
import java.util.Objects;

/**
 * 房间：两名玩家 + 对局状态。
 *
 * - 状态机：WAITING(有一人在等) -> READY_PENDING(两人到齐并准备中) -> IN_GAME(已开局) -> FINISHED
 */
public final class Room {

    public enum State { WAITING, READY_PENDING, IN_GAME, FINISHED }

    private final String roomId;
    private UserSession redSession;
    private UserSession blackSession;
    private Game game;
    private State state = State.WAITING;
    private long createdAt = System.currentTimeMillis();

    public Room(String roomId) {
        this.roomId = Objects.requireNonNull(roomId);
    }

    public String roomId() { return roomId; }
    public State state() { return state; }
    public UserSession redSession() { return redSession; }
    public UserSession blackSession() { return blackSession; }
    public Game game() { return game; }
    public long createdAt() { return createdAt; }

    /**
     * 尝试加入一个等待者。满则返回 false。
     */
    public synchronized boolean join(UserSession session) {
        if (redSession == null) {
            redSession = session;
            session.setCurrentRoomId(roomId);
            if (blackSession != null) {
                state = State.READY_PENDING;
            }
            return true;
        } else if (blackSession == null) {
            blackSession = session;
            session.setCurrentRoomId(roomId);
            state = State.READY_PENDING;
            return true;
        }
        return false;
    }

    public synchronized boolean isEmpty() {
        return redSession == null && blackSession == null;
    }

    public synchronized boolean isFull() {
        return redSession != null && blackSession != null;
    }

    public synchronized boolean hasWaiting() {
        return (redSession == null) ^ (blackSession == null);
    }

    public synchronized void leave(UserSession session) {
        if (redSession == session) {
            redSession = null;
            session.setCurrentRoomId(null);
            session.setReady(false);
            if (state == State.IN_GAME) {
                // 中段断线 -> 自然进入断线判定（在 Server 层处理）
            }
            if (state == State.READY_PENDING || state == State.WAITING) {
                state = State.WAITING;
            }
        } else if (blackSession == session) {
            blackSession = null;
            session.setCurrentRoomId(null);
            session.setReady(false);
            if (state == State.READY_PENDING || state == State.WAITING) {
                state = State.WAITING;
            }
        }
    }

    public synchronized void markReady(UserSession session) {
        session.setReady(true);
        if (redSession != null && blackSession != null
                && redSession.isReady() && blackSession.isReady()) {
            startGame();
        }
    }

    public synchronized void startGame() {
        if (redSession == null || blackSession == null) return;
        if (state == State.IN_GAME) return;
        String gameId = roomId + "-g1";
        game = new Game(gameId, roomId,
                redSession.userId(), blackSession.userId(),
                redSession.nickname(), blackSession.nickname());
        state = State.IN_GAME;

        // 广播 gameStart
        broadcastGameStart(redSession, Color.RED);
        broadcastGameStart(blackSession, Color.BLACK);
    }

    private void broadcastGameStart(UserSession target, Color selfColor) {
        Map<String, Object> msg = ServerMessage.builder(MessageType.GAME_START)
                .put("redPlayerId", redSession.userId())
                .put("blackPlayerId", blackSession.userId())
                .put("redNickname", redSession.nickname())
                .put("blackNickname", blackSession.nickname())
                .put("yourColor", selfColor.wire())
                .put("firstHand", Color.RED.wire())
                .put("initialBoard", game.publicBoard())
                .put("stepStartTime", game.stepStartTime())
                .put("stepDeadlineMs", Game.STEP_DEADLINE_MS)
                .put("turn", game.currentColor().wire())
                .put("halfMoveClock", game.halfMoveClock())
                .build();
        target.send(com.jieqi.protocol.Json.toCompactJson(msg));
    }

    public synchronized void broadcast(String json) {
        if (redSession != null) redSession.send(json);
        if (blackSession != null) blackSession.send(json);
    }

    public synchronized void sendTo(UserSession s, String json) {
        s.send(json);
    }

    public synchronized void finishGame() {
        state = State.FINISHED;
    }

    public synchronized Color colorOf(UserSession s) {
        if (s == redSession) return Color.RED;
        if (s == blackSession) return Color.BLACK;
        return null;
    }

    public synchronized UserSession sessionOf(Color color) {
        if (color == Color.RED) return redSession;
        if (color == Color.BLACK) return blackSession;
        return null;
    }

    public Account accountOf(UserSession session) {
        return session != null ? session.account() : null;
    }
}
