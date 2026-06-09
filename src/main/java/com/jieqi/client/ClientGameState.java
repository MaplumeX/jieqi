package com.jieqi.client;

import com.jieqi.domain.Board;
import com.jieqi.domain.Color;
import com.jieqi.domain.Move;
import com.jieqi.domain.PieceType;
import com.jieqi.protocol.Json;
import com.jieqi.protocol.MessageTypes;
import java.util.Map;

public final class ClientGameState {
    private volatile Board board;
    private volatile Color myColor;
    private volatile Color turn = Color.RED;

    public void applyServerMessage(Map<String, Object> message) {
        String type = MessageTypes.typeOf(message);
        if (MessageTypes.GAME_START.equals(type)) {
            myColor = Color.fromWire(String.valueOf(message.get("yourColor")));
            turn = message.containsKey("turn") ? Color.fromWire(String.valueOf(message.get("turn"))) : Color.RED;
            board = Board.fromPublicCells(Json.asArray(message.get("initialBoard")));
            return;
        }
        if (MessageTypes.MOVE_RESULT.equals(type) && Boolean.TRUE.equals(message.get("valid"))) {
            if (message.get("board") != null) {
                board = Board.fromPublicCells(Json.asArray(message.get("board")));
            } else if (board != null && message.get("move") != null) {
                Move move = Move.fromMessage(Json.asObject(message.get("move")));
                PieceType flipResult = message.get("flipResult") == null ? null : PieceType.fromWire(message.get("flipResult"));
                board.applyPublicMove(move, flipResult);
            }
            turn = message.containsKey("turn") ? Color.fromWire(String.valueOf(message.get("turn"))) : turn.opposite();
        }
    }

    public void reset() {
        board = null;
        myColor = null;
        turn = Color.RED;
    }

    public Board board() {
        return board;
    }

    public Color myColor() {
        return myColor;
    }

    public Color turn() {
        return turn;
    }

    public boolean started() {
        return board != null && myColor != null;
    }

    public boolean myTurn() {
        return myColor != null && turn == myColor;
    }
}
