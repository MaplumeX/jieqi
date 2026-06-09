package com.jieqi.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Map;
import org.junit.Test;

public class PosAndMoveTest {
    @Test
    public void parsesPrdCoordinateWithTopRowAsNine() {
        Pos topLeft = Pos.parse("a9").orElseThrow();
        Pos bottomRight = Pos.parse("i0").orElseThrow();

        assertEquals(new Pos(0, 0), topLeft);
        assertEquals(new Pos(8, 9), bottomRight);
        assertEquals("a9", topLeft.wire());
        assertEquals("i0", bottomRight.wire());
    }

    @Test
    public void moveJsonUsesRefCoordinateFieldsOnly() {
        Move move = new Move(Pos.parse("b2").orElseThrow(), Pos.parse("b3").orElseThrow(), false, 123L, 4);

        Map<String, Object> json = move.toJsonObject(PieceType.ROOK, 456L, 789L);

        assertEquals("b", json.get("fromX"));
        assertEquals(2, json.get("fromY"));
        assertEquals("b", json.get("toX"));
        assertEquals(3, json.get("toY"));
        assertEquals(false, json.get("isFlip"));
        assertFalse(json.containsKey("source"));
        assertFalse(json.containsKey("destination"));
        assertFalse(json.containsKey("type"));
        assertFalse(json.containsKey("clientTimestamp"));
        assertFalse(json.containsKey("serverReceiveTime"));
        assertFalse(json.containsKey("serverSendTime"));
        assertFalse(json.containsKey("turnStartTime"));
    }

    @Test
    public void parsesMoveFromRefFieldsAndStillAcceptsLegacyType() {
        Move move = Move.fromMessage(Map.of(
                "messageType", "move",
                "fromX", "b",
                "fromY", 2,
                "toX", "b",
                "toY", 3,
                "type", 6,
                "timestamp", 99L
        ));

        assertEquals(Pos.parse("b2").orElseThrow(), move.source);
        assertEquals(Pos.parse("b3").orElseThrow(), move.destination);
        assertEquals(Integer.valueOf(6), move.requestedType);
        assertEquals(Long.valueOf(99L), move.clientTimestamp);
        assertTrue(move.requestedType != null);
    }
}
