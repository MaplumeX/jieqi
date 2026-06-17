package com.jieqi.protocol.messages;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Optional;

/**
 * 客户端发来的走子请求解析结果。
 *
 * @param fromX 起点列 a-i
 * @param fromY 起点行 0-9
 * @param toX   终点列 a-i
 * @param toY   终点行 0-9
 * @param isFlip 是否触发揭示
 */
public record MoveMessage(String fromX, int fromY, String toX, int toY, boolean isFlip) {

    public static Optional<MoveMessage> parse(JsonNode node) {
        if (node == null) return Optional.empty();
        Optional<String> fromX = optStr(node, "fromX");
        Optional<Integer> fromY = optInt(node, "fromY");
        Optional<String> toX = optStr(node, "toX");
        Optional<Integer> toY = optInt(node, "toY");
        Optional<Boolean> isFlip = optBool(node, "isFlip");
        if (fromX.isEmpty() || fromY.isEmpty() || toX.isEmpty() || toY.isEmpty()) return Optional.empty();
        return Optional.of(new MoveMessage(fromX.get(), fromY.get(), toX.get(), toY.get(), isFlip.orElse(false)));
    }

    private static Optional<String> optStr(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) return Optional.empty();
        if (v.isTextual()) return Optional.of(v.asText());
        return Optional.empty();
    }

    private static Optional<Integer> optInt(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull() || !v.canConvertToInt()) return Optional.empty();
        return Optional.of(v.asInt());
    }

    private static Optional<Boolean> optBool(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) return Optional.empty();
        if (v.isBoolean()) return Optional.of(v.asBoolean());
        return Optional.empty();
    }
}
