package com.jieqi.domain;

/**
 * 阵营。RED 红方先手、位于棋盘下方；BLACK 黑方位于上方。
 */
public enum Color {
    RED,
    BLACK;

    public Color opponent() {
        return this == RED ? BLACK : RED;
    }

    public String wire() {
        return this == RED ? "red" : "black";
    }

    public static Color fromWire(String s) {
        if (s == null) return null;
        return switch (s.toLowerCase()) {
            case "red" -> RED;
            case "black" -> BLACK;
            default -> null;
        };
    }
}
