package com.jieqi.domain;

import java.util.Optional;

public record Pos(int x, int y) {
    public static Optional<Pos> parse(String text) {
        if (text == null || text.length() < 2) {
            return Optional.empty();
        }
        char file = Character.toLowerCase(text.charAt(0));
        if (file < 'a' || file > 'i') {
            return Optional.empty();
        }
        try {
            int wireY = Integer.parseInt(text.substring(1));
            Pos pos = fromWire(file - 'a', wireY);
            return pos.inBoard() ? Optional.of(pos) : Optional.empty();
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    public static Pos fromWire(int x, int wireY) {
        return new Pos(x, 9 - wireY);
    }

    public boolean inBoard() {
        return x >= 0 && x < 9 && y >= 0 && y < 10;
    }

    public int wireY() {
        return 9 - y;
    }

    public String wire() {
        return String.valueOf((char) ('a' + x)) + wireY();
    }
}
