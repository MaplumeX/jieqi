package com.jieqi.protocol;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 协议 messageType 集合。
 * 大小写严格按 PRD 第 6 章定义：firstUpperCase。
 */
public enum MessageType {
    // client -> server
    LOGIN("Login"),
    REGISTER("register"),
    START_MATCH("startMatch"),
    CANCEL_MATCH("cancelMatch"),
    REQUEST_FIRST_HAND("requestFirstHand"),
    READY("Ready"),
    MOVE("move"),
    PING("ping"),
    RESIGN("Resign"),

    // server -> client
    LOGIN_RESULT("loginResult"),
    MATCH_SUCCESS("matchSuccess"),
    ROOM_INFO("roomInfo"),
    GAME_START("gameStart"),
    MOVE_RESULT("moveResult"),
    TIMEOUT("timeout"),
    GAME_OVER("gameOver"),
    PONG("pong"),
    ERROR("error");

    private final String wire;

    MessageType(String wire) {
        this.wire = wire;
    }

    @JsonValue
    public String wire() {
        return wire;
    }

    public static MessageType fromWire(String wire) {
        if (wire == null) return null;
        for (MessageType t : values()) {
            if (t.wire.equals(wire)) return t;
        }
        return null;
    }
}
