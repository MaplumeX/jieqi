package com.jieqi.domain;

public enum PieceType {
    KING(0, "King", "K", "帅"),
    ROOK(1, "Rook", "R", "车"),
    KNIGHT(2, "Knight", "N", "马"),
    CANNON(3, "Cannon", "C", "炮"),
    PAWN(4, "Pawn", "P", "兵"),
    GUARD(5, "Guard", "G", "士"),
    BISHOP(6, "Bishop", "B", "相");

    public final int code;
    public final String wire;
    public final String mark;
    public final String cn;

    PieceType(int code, String wire, String mark, String cn) {
        this.code = code;
        this.wire = wire;
        this.mark = mark;
        this.cn = cn;
    }

    public static PieceType fromWire(Object value) {
        if (value instanceof Number number) {
            int code = number.intValue();
            for (PieceType type : values()) {
                if (type.code == code) {
                    return type;
                }
            }
        }
        String text = String.valueOf(value);
        for (PieceType type : values()) {
            if (type.wire.equalsIgnoreCase(text) || type.name().equalsIgnoreCase(text)) {
                return type;
            }
        }
        throw new IllegalArgumentException("未知棋子类型: " + value);
    }
}
