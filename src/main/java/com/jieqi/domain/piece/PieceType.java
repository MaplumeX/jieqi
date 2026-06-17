package com.jieqi.domain.piece;

import com.fasterxml.jackson.annotation.JsonValue;
import com.jieqi.domain.Color;

/**
 * 棋子类型枚举。编码与 PRD 第 4.2 节一致。
 *
 * king    帅/将
 * rook    车
 * knight  马
 * cannon  炮
 * pawn    兵/卒
 * guard   仕/士
 * bishop  相/象
 * NULL    被吃暗子对被吃方隐藏时使用的占位符
 */
public enum PieceType {
    KING("king", 0),
    ROOK("rook", 1),
    KNIGHT("knight", 2),
    CANNON("cannon", 3),
    PAWN("pawn", 4),
    GUARD("guard", 5),
    BISHOP("bishop", 6),
    NULL("NULL", -1);

    private final String wire;
    private final int code;

    PieceType(String wire, int code) {
        this.wire = wire;
        this.code = code;
    }

    @JsonValue
    public String wire() {
        return wire;
    }

    public int code() {
        return code;
    }

    public boolean isUnknown() {
        return this == NULL;
    }

    public static PieceType fromWire(String s) {
        if (s == null) return null;
        for (PieceType t : values()) {
            if (t.wire.equals(s)) return t;
        }
        return null;
    }

    public static PieceType fromCode(int code) {
        for (PieceType t : values()) {
            if (t.code == code) return t;
        }
        return null;
    }

    public String chinese(Color color) {
        return switch (this) {
            case KING -> color == Color.RED ? "帅" : "将";
            case ROOK -> "车";
            case KNIGHT -> "马";
            case CANNON -> "炮";
            case PAWN -> color == Color.RED ? "兵" : "卒";
            case GUARD -> color == Color.RED ? "仕" : "士";
            case BISHOP -> color == Color.RED ? "相" : "象";
            case NULL -> "?";
        };
    }
}
