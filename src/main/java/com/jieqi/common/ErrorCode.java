package com.jieqi.common;

/**
 * 揭棋公共错误码（与 PRD 第 6.7 节一致）
 */
public enum ErrorCode {
    LOGIN_FAILED(1001, "登录失败，账号或密码错误"),
    DUPLICATE_LOGIN(1002, "重复登录"),
    ILLEGAL_MOVE(2001, "非法走子"),
    NOT_YOUR_TURN(2002, "未轮到本方走子"),
    MOVE_TIMEOUT(2003, "超时未走子"),
    ROOM_NOT_FOUND(3001, "房间不存在"),
    MATCH_FAILED(3002, "匹配失败或无对手"),
    JSON_FORMAT_ERROR(4001, "JSON 格式错误");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int code() {
        return code;
    }

    public String message() {
        return message;
    }
}
