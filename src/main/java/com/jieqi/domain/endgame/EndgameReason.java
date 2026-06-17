package com.jieqi.domain.endgame;

/**
 * 终局原因（PRD 第 6.8 节）
 */
public enum EndgameReason {
    CHECKMATE("checkmate"),
    STALEMATE("stalemate"),
    KING_CAPTURED("king_captured"),
    TIMEOUT("timeout"),
    RESIGN("resign"),
    DISCONNECT("disconnect"),
    REPETITION_LOSS("repetition_loss"),
    REPETITION_DRAW("repetition_draw"),
    DRAW_NO_CAPTURE("draw_no_capture"),
    DRAW_AGREED("draw_agreed");

    private final String wire;

    EndgameReason(String wire) { this.wire = wire; }

    public String wire() { return wire; }

    public boolean isDraw() {
        return this == REPETITION_DRAW || this == DRAW_NO_CAPTURE || this == DRAW_AGREED;
    }

    public static EndgameReason fromWire(String wire) {
        if (wire == null) return null;
        for (EndgameReason r : values()) {
            if (r.wire.equals(wire)) return r;
        }
        return null;
    }
}
