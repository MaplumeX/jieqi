package com.jieqi.protocol.messages;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.jieqi.protocol.MessageType;

import java.util.HashMap;
import java.util.Map;

/**
 * 服务器对外发送的消息包装。
 * 每条消息顶层是一个 Map，含 messageType 字段，便于直接序列化为 JSON。
 */
public final class ServerMessage {

    private ServerMessage() {}

    public static Map<String, Object> of(MessageType type) {
        Map<String, Object> m = new HashMap<>();
        m.put("messageType", type.wire());
        return m;
    }

    public static Map<String, Object> error(int code, String message) {
        Map<String, Object> m = of(MessageType.ERROR);
        m.put("code", code);
        m.put("message", message == null ? "" : message);
        return m;
    }

    public static Map<String, Object> pong(long timestamp) {
        Map<String, Object> m = of(MessageType.PONG);
        m.put("timestamp", timestamp);
        return m;
    }

    public static Map<String, Object> loginResult(boolean success, String message, String userId) {
        Map<String, Object> m = of(MessageType.LOGIN_RESULT);
        m.put("success", success);
        m.put("message", message == null ? "" : message);
        if (userId != null) m.put("userId", userId);
        return m;
    }

    public static Map<String, Object> matchSuccess(String roomId, String opponentId, String opponentNickname) {
        Map<String, Object> m = of(MessageType.MATCH_SUCCESS);
        m.put("roomId", roomId);
        m.put("opponentId", opponentId);
        m.put("opponentNickname", opponentNickname);
        return m;
    }

    public static Map<String, Object> roomInfo(boolean opponentReady) {
        Map<String, Object> m = of(MessageType.ROOM_INFO);
        m.put("opponentReady", opponentReady);
        return m;
    }

    public static Map<String, Object> gameOver(String winner, String reason, String winnerId) {
        Map<String, Object> m = of(MessageType.GAME_OVER);
        m.put("winner", winner);
        m.put("reason", reason);
        if (winnerId != null) m.put("winnerId", winnerId);
        return m;
    }

    public static Map<String, Object> timeout(String loserId, String winnerId, String reason) {
        Map<String, Object> m = of(MessageType.TIMEOUT);
        m.put("loserId", loserId);
        m.put("winnerId", winnerId);
        m.put("reason", reason);
        return m;
    }

    public static Builder builder(MessageType type) {
        return new Builder(type);
    }

    public static final class Builder {
        private final Map<String, Object> map;
        public Builder(MessageType type) {
            this.map = of(type);
        }
        public Builder put(String key, Object value) {
            if (value != null) map.put(key, value);
            return this;
        }
        @JsonInclude(JsonInclude.Include.NON_NULL)
        public Map<String, Object> build() {
            return map;
        }
    }
}
