package com.jieqi.domain;

import com.jieqi.protocol.Json;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class Move {
    public final Pos source;
    public final Pos destination;
    public final boolean requestedFlip;
    public final Long clientTimestamp;
    public final Integer requestedType;

    public Move(Pos source, Pos destination, boolean requestedFlip, Long clientTimestamp) {
        this(source, destination, requestedFlip, clientTimestamp, null);
    }

    public Move(Pos source, Pos destination, boolean requestedFlip, Long clientTimestamp, Integer requestedType) {
        this.source = source;
        this.destination = destination;
        this.requestedFlip = requestedFlip;
        this.clientTimestamp = clientTimestamp;
        this.requestedType = requestedType;
    }

    public boolean isFlipOnly() {
        return source.equals(destination);
    }

    public String notation(PieceType flipType) {
        return notation(flipType, null);
    }

    public String notation(PieceType flipType, Long serverReceiveTime) {
        String value = source.wire() + destination.wire();
        if (flipType != null) {
            value += ":" + flipType.code;
        }
        List<String> times = new java.util.ArrayList<>();
        if (clientTimestamp != null) {
            times.add("client=" + clientTimestamp);
        }
        if (serverReceiveTime != null) {
            times.add("serverReceive=" + serverReceiveTime);
        }
        if (!times.isEmpty()) {
            value += " [" + String.join(",", times) + "]";
        }
        return value;
    }

    public Map<String, Object> toJsonObject() {
        return toJsonObject(null, null, null);
    }

    public Map<String, Object> toJsonObject(PieceType resolvedType, Long serverReceiveTime, Long serverSendTime) {
        Map<String, Object> move = new LinkedHashMap<>();
        move.put("source", source.wire());
        move.put("destination", destination.wire());
        move.put("fromX", String.valueOf((char) ('a' + source.x())));
        move.put("fromY", source.wireY());
        move.put("toX", String.valueOf((char) ('a' + destination.x())));
        move.put("toY", destination.wireY());
        move.put("isFlip", requestedFlip || isFlipOnly());
        if (resolvedType != null) {
            move.put("type", resolvedType.code);
        } else if (requestedType != null) {
            move.put("type", requestedType);
        }
        if (clientTimestamp != null) {
            move.put("clientTimestamp", clientTimestamp);
        }
        if (serverReceiveTime != null) {
            move.put("serverReceiveTime", serverReceiveTime);
        }
        if (serverSendTime != null) {
            move.put("serverSendTime", serverSendTime);
            move.put("turnStartTime", serverSendTime);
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
        Object type = json.get("type");
        Integer requestedType = type instanceof Number number ? number.intValue() : null;
        return new Move(source, destination, flip, timestamp, requestedType);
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
        int wireY = yValue instanceof Number number ? number.intValue() : Integer.parseInt(String.valueOf(yValue));
        Pos pos = Pos.fromWire(x, wireY);
        return pos.inBoard() ? Optional.of(pos) : Optional.empty();
    }
}
