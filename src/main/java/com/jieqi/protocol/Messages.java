package com.jieqi.protocol;

import com.jieqi.domain.Move;
import java.util.Map;

public final class Messages {
    private Messages() {
    }

    public static Map<String, Object> login(String userId) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.LOGIN, "userId", userId, "password", "");
    }

    public static Map<String, Object> login(String userId, String password) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.LOGIN, "userId", userId, "password", password);
    }

    public static Map<String, Object> register(String userId, String password, String nickname) {
        return Json.obj(
                MessageTypes.MESSAGE_TYPE, MessageTypes.REGISTER,
                "userId", userId,
                "password", password,
                "nickname", nickname
        );
    }

    public static Map<String, Object> startMatch() {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.START_MATCH);
    }

    public static Map<String, Object> cancelMatch() {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.CANCEL_MATCH);
    }

    public static Map<String, Object> requestFirstHand(boolean wannaFirst) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.REQUEST_FIRST_HAND, "wannaFirst", wannaFirst);
    }

    public static Map<String, Object> ready() {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.READY);
    }

    public static Map<String, Object> loginResult(String userId) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.LOGIN_RESULT, "success", true, "message", "ok", "userId", userId);
    }

    public static Map<String, Object> loginResult(boolean success, String message, String userId) {
        Map<String, Object> result = Json.obj(
                MessageTypes.MESSAGE_TYPE, MessageTypes.LOGIN_RESULT,
                "success", success,
                "message", message
        );
        if (success) {
            result.put("userId", userId);
        }
        return result;
    }

    public static Map<String, Object> matchSuccess(String roomId, String opponentId, String opponentNickname) {
        return Json.obj(
                MessageTypes.MESSAGE_TYPE, MessageTypes.MATCH_SUCCESS,
                "roomId", roomId,
                "opponentId", opponentId,
                "opponentNickname", opponentNickname
        );
    }

    public static Map<String, Object> roomInfo(String message) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.ROOM_INFO, "message", message);
    }

    public static Map<String, Object> roomInfo(boolean opponentReady) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.ROOM_INFO, "opponentReady", opponentReady);
    }

    public static Map<String, Object> error(int code, String message) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.ERROR, "code", code, "message", message);
    }

    public static Map<String, Object> pong(Object timestamp) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.PONG, "timestamp", timestamp);
    }

    public static Map<String, Object> ping(Object timestamp) {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.PING, "timestamp", timestamp);
    }

    public static Map<String, Object> resign() {
        return Json.obj(MessageTypes.MESSAGE_TYPE, MessageTypes.RESIGN);
    }

    public static Map<String, Object> move(Move move, boolean flip) {
        return Json.obj(
                MessageTypes.MESSAGE_TYPE, MessageTypes.MOVE,
                "fromX", String.valueOf((char) ('a' + move.source.x())),
                "fromY", move.source.wireY(),
                "toX", String.valueOf((char) ('a' + move.destination.x())),
                "toY", move.destination.wireY(),
                "isFlip", flip
        );
    }

    public static Map<String, Object> invalidMove(String message) {
        return Json.obj(
                MessageTypes.MESSAGE_TYPE, MessageTypes.MOVE_RESULT,
                "success", false,
                "valid", false,
                "code", 2001,
                "message", message
        );
    }

    public static Map<String, Object> invalidMove(String message, Move move, int code) {
        return Json.obj(
                MessageTypes.MESSAGE_TYPE, MessageTypes.MOVE_RESULT,
                "success", false,
                "valid", false,
                "code", code,
                "message", message,
                "move", move.toJsonObject()
        );
    }
}
