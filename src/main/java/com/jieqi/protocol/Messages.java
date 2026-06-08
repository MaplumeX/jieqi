package com.jieqi.protocol;

import com.jieqi.domain.Move;
import java.util.Map;

public final class Messages {
    private Messages() {
    }

    public static Map<String, Object> login(String userId) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.LOGIN, "userId", userId, "password", "");
    }

    public static Map<String, Object> loginResult(String userId) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.LOGIN_RESULT, "success", true, "message", "ok", "userId", userId);
    }

    public static Map<String, Object> roomInfo(String message) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.ROOM_INFO, "message", message);
    }

    public static Map<String, Object> error(int code, String message) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.ERROR, "code", code, "message", message);
    }

    public static Map<String, Object> pong(Object timestamp) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.PONG, "timestamp", timestamp);
    }

    public static Map<String, Object> resign() {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.RESIGN);
    }

    public static Map<String, Object> move(Move move, boolean flip) {
        return Json.obj(
                MessageTypes.MESSAGE_TYPE, MessageTypes.MOVE,
                "source", move.source.wire(),
                "destination", move.destination.wire(),
                "isFlip", flip,
                "timestamp", System.currentTimeMillis()
        );
    }

    public static Map<String, Object> invalidMove(String message) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.MOVE_RESULT, "success", false, "valid", false, "message", message);
    }

    public static Map<String, Object> invalidMove(String message, Move move, String turn) {
        return Json.obj(
                MessageTypes.MESSAGE_TYPE, MessageTypes.MOVE_RESULT,
                "success", false,
                "valid", false,
                "message", message,
                "move", move.toJsonObject(),
                "turn", turn
        );
    }
}
