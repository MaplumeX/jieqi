package com.jieqi.client;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.jieqi.domain.Board;
import com.jieqi.domain.Color;
import com.jieqi.domain.Pos;
import com.jieqi.protocol.Json;
import com.jieqi.protocol.MessageTypes;
import java.util.Random;
import org.junit.Test;

public class ClientGameStateTest {
    @Test
    public void appliesServerTurnWhenPresent() {
        ClientGameState state = new ClientGameState();
        Board board = Board.initial(new Random(1));
        state.applyServerMessage(Json.obj(
                MessageTypes.MESSAGE_TYPE, MessageTypes.GAME_START,
                "yourColor", "red",
                "turn", "black",
                "initialBoard", board.publicCells()
        ));

        assertEquals(Color.BLACK, state.turn());
        assertEquals(Color.RED, state.myColor());
    }

    @Test
    public void moveResultUsesServerTurnInsteadOfOnlyLocalToggle() {
        ClientGameState state = new ClientGameState();
        Board board = Board.initial(new Random(1));
        state.applyServerMessage(Json.obj(
                MessageTypes.MESSAGE_TYPE, MessageTypes.GAME_START,
                "yourColor", "red",
                "initialBoard", board.publicCells()
        ));
        state.applyServerMessage(Json.obj(
                MessageTypes.MESSAGE_TYPE, MessageTypes.MOVE_RESULT,
                "valid", true,
                "move", Json.obj(
                        "fromX", "e",
                        "fromY", 0,
                        "toX", "e",
                        "toY", 1,
                        "isFlip", false
                ),
                "turn", "red"
        ));

        assertEquals(Color.RED, state.turn());
        assertNull(state.board().get(Pos.parse("e0").orElseThrow()));
    }
}
