package com.jieqi.domain;

import com.jieqi.protocol.Json;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class Move {
    public final Pos source;
    public final Pos destination;
    public final boolean requestedFlip;
    public final Long clientTimestamp;

    public Move(Pos source, Pos destination, boolean requestedFlip, Long clientTimestamp) {
        this.source = source;
        this.destination = destination;
        this.requestedFlip = requestedFlip;
        this.clientTimestamp = clientTimestamp;
    }

    public boolean isFlipOnly() {
        return source.equals(destination);
    }

    public String notation(PieceType flipType) {
        String value = source.wire() + destination.wire();
        if (flipType != null) {
            value += ":" + flipType.code;
        }
        return value;
    }

    public Map<String, Object> toJsonObject() {
        Map<String, Object> move = new LinkedHashMap<>();
        move.put("source", source.wire());
        move.put("destination", destination.wire());
        move.put("fromX", String.valueOf((char) ('a' + source.x())));
        move.put("fromY", source.y());
        move.put("toX", String.valueOf((char) ('a' + destination.x())));
        move.put("toY", destination.y());
        move.put("isFlip", requestedFlip || isFlipOnly());
        if (clientTimestamp != null) {
            move.put("clientTimestamp", clientTimestamp);
        }
        return move;
    }

    public static Move fromMessage(Map<String, Object> json) {
        Pos source = readPos(json, "source", "fromX", "fromY")
                .orElseThrow(() -> new IllegalArgumentException("缺少或非法 source/fromX/fromY"));
        Pos destination = readPos(json, "destination", "toX", "toY")
                .orElseThrow(() -> new IllegalArgumentException("缺少或非法 destination/toX/toY"));
        boolean flip = Boolean.TRUE.equals(json.get("isFlip"));
        Object ts = json.get("timestamp");
        Long timestamp = ts instanceof Number number ? number.longValue() : null;
        return new Move(source, destination, flip, timestamp);
    }

    private static Optional<Pos> readPos(Map<String, Object> json, String coordKey, String xKey, String yKey) {
        Object coord = json.get(coordKey);
        if (coord != null) {
            return Pos.parse(String.valueOf(coord));
        }
        Object xValue = json.get(xKey);
        Object yValue = json.get(yKey);
        if (xValue == null || yValue == null) {
            return Optional.empty();
        }
        String xText = String.valueOf(xValue);
        if (xText.isEmpty()) {
            return Optional.empty();
        }
        int x = Character.toLowerCase(xText.charAt(0)) - 'a';
        int y = yValue instanceof Number number ? number.intValue() : Integer.parseInt(String.valueOf(yValue));
        Pos pos = new Pos(x, y);
        return pos.inBoard() ? Optional.of(pos) : Optional.empty();
    }
}
