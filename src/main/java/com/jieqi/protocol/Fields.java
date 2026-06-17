package com.jieqi.protocol;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Optional;

/**
 * JSON 字段取值工具。空安全。
 */
public final class Fields {

    private Fields() {}

    public static Optional<String> str(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) return Optional.empty();
        if (v.isTextual()) return Optional.of(v.asText());
        return Optional.of(v.toString());
    }

    public static Optional<Integer> intVal(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull() || !v.canConvertToInt()) return Optional.empty();
        return Optional.of(v.asInt());
    }

    public static Optional<Long> longVal(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull() || !v.canConvertToLong()) return Optional.empty();
        return Optional.of(v.asLong());
    }

    public static Optional<Boolean> bool(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) return Optional.empty();
        if (v.isBoolean()) return Optional.of(v.asBoolean());
        if (v.isTextual()) {
            String s = v.asText();
            if ("true".equalsIgnoreCase(s)) return Optional.of(true);
            if ("false".equalsIgnoreCase(s)) return Optional.of(false);
        }
        return Optional.empty();
    }

    public static Optional<String> messageType(JsonNode node) {
        return str(node, "messageType");
    }
}
