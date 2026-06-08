package com.jieqi.domain;

public enum Color {
    RED, BLACK;

    public Color opposite() {
        return this == RED ? BLACK : RED;
    }

    public String wire() {
        return this == RED ? "red" : "black";
    }

    public static Color fromWire(String value) {
        return "red".equalsIgnoreCase(value) ? RED : BLACK;
    }
}
