package com.jieqi.protocol;

public final class MessageTypes {
    public static final String MESSAGE_TYPE = "messageType";

    public static final String LOGIN = "Login";
    public static final String REGISTER = "register";
    public static final String START_MATCH = "startMatch";
    public static final String CANCEL_MATCH = "cancelMatch";
    public static final String REQUEST_FIRST_HAND = "requestFirstHand";
    public static final String READY = "Ready";
    public static final String LOGIN_RESULT = "loginResult";
    public static final String MATCH_SUCCESS = "matchSuccess";
    public static final String ROOM_INFO = "roomInfo";
    public static final String GAME_START = "gameStart";
    public static final String MOVE = "move";
    public static final String MOVE_RESULT = "moveResult";
    public static final String RESIGN = "Resign";
    public static final String PING = "ping";
    public static final String PONG = "pong";
    public static final String TIMEOUT = "timeout";
    public static final String GAME_OVER = "gameOver";
    public static final String ERROR = "error";

    private MessageTypes() {
    }

    public static String typeOf(java.util.Map<String, Object> message) {
        return String.valueOf(message.getOrDefault(MESSAGE_TYPE, ""));
    }
}
