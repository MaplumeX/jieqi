package com.jieqi.domain;

import static org.junit.Assert.assertEquals;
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
    public void moveJsonUsesWireCoordinatesAndResolvedType() {
        Move move = new Move(Pos.parse("b2").orElseThrow(), Pos.parse("b3").orElseThrow(), false, 123L, 4);

        Map<String, Object> json = move.toJsonObject(PieceType.ROOK, 456L, 789L);

        assertEquals("b2", json.get("source"));
        assertEquals("b3", json.get("destination"));
        assertEquals(2, json.get("fromY"));
        assertEquals(3, json.get("toY"));
        assertEquals(1, json.get("type"));
        assertEquals(123L, json.get("clientTimestamp"));
        assertEquals(456L, json.get("serverReceiveTime"));
        assertEquals(789L, json.get("serverSendTime"));
        assertEquals(789L, json.get("turnStartTime"));
    }

    @Test
    public void parsesMoveTypeFromClientMessage() {
        Move move = Move.fromMessage(Map.of(
                "messageType", "move",
                "source", "b2",
                "destination", "b3",
                "type", 6,
                "timestamp", 99L
        ));

        assertEquals(Pos.parse("b2").orElseThrow(), move.source);
        assertEquals(Pos.parse("b3").orElseThrow(), move.destination);
        assertEquals(Integer.valueOf(6), move.requestedType);
        assertEquals(Long.valueOf(99L), move.clientTimestamp);
        assertTrue(move.toJsonObject().containsKey("type"));
    }
}
