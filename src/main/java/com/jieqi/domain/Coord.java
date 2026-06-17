package com.jieqi.domain;

/**
 * 棋盘坐标。列 a-i (0-8)，行 0-9。
 * 红方底线为 y=0；黑方底线为 y=9。
 *
 * @param x 列索引 0..8
 * @param y 行索引 0..9
 */
public record Coord(int x, int y) {

    public Coord {
        if (x < 0 || x > 8) throw new IllegalArgumentException("x 越界: " + x);
        if (y < 0 || y > 9) throw new IllegalArgumentException("y 越界: " + y);
    }

    /** 列字符 a-i 转 x 索引。 */
    public static int xFromChar(char c) {
        int x = c - 'a';
        if (x < 0 || x > 8) throw new IllegalArgumentException("非法列名: " + c);
        return x;
    }

    public static int xFromStr(String s) {
        if (s == null || s.length() != 1) throw new IllegalArgumentException("非法列名: " + s);
        return xFromChar(s.charAt(0));
    }

    public static char xToChar(int x) {
        if (x < 0 || x > 8) throw new IllegalArgumentException("x 越界: " + x);
        return (char) ('a' + x);
    }

    public static String xToStr(int x) {
        return String.valueOf(xToChar(x));
    }

    public static Coord of(String xStr, int y) {
        return new Coord(xFromStr(xStr), y);
    }

    public String xWire() {
        return xToStr(x);
    }

    public boolean sameCell(Coord o) {
        return this.x == o.x && this.y == o.y;
    }

    public boolean inBoard() {
        return x >= 0 && x <= 8 && y >= 0 && y <= 9;
    }

    public boolean inRedPalace() {
        return x >= 3 && x <= 5 && y >= 0 && y <= 2;
    }

    public boolean inBlackPalace() {
        return x >= 3 && x <= 5 && y >= 7 && y <= 9;
    }

    public boolean inPalace(Color color) {
        return color == Color.RED ? inRedPalace() : inBlackPalace();
    }

    public boolean inOwnHalf(Color color) {
        return color == Color.RED ? (y >= 0 && y <= 4) : (y >= 5 && y <= 9);
    }

    /** 兵是否已过河。 */
    public boolean crossedRiver(Color color) {
        return color == Color.RED ? (y >= 5) : (y <= 4);
    }

    public Coord plus(int dx, int dy) {
        return new Coord(x + dx, y + dy);
    }

    @Override
    public String toString() {
        return xWire() + y;
    }
}
