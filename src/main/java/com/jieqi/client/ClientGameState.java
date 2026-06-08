package com.jieqi.client;

import com.jieqi.domain.Board;
import com.jieqi.domain.Color;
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
            turn = Color.fromWire(String.valueOf(message.get("turn")));
            board = Board.fromPublicCells(Json.asArray(message.get("initialBoard")));
            return;
        }
        if (MessageTypes.MOVE_RESULT.equals(type) && Boolean.TRUE.equals(message.get("valid"))) {
            Object boardData = message.get("board");
            if (boardData != null) {
                board = Board.fromPublicCells(Json.asArray(boardData));
            }
            Object nextTurn = message.get("turn");
            if (nextTurn != null) {
                turn = Color.fromWire(String.valueOf(nextTurn));
            }
        }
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
