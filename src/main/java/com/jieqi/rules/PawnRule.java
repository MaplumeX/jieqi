package com.jieqi.rules;

import com.jieqi.domain.Board;
import com.jieqi.domain.Color;
import com.jieqi.domain.Piece;
import com.jieqi.domain.Pos;

final class PawnRule implements PieceRule {
    @Override
    public boolean legal(Board board, Piece piece, Pos source, Pos destination, Piece target) {
        int dx = Math.abs(destination.x() - source.x());
        int dy = destination.y() - source.y();
        int forward = piece.color == Color.RED ? -1 : 1;
        if (dy == forward && dx == 0) {
            return true;
        }
        boolean crossedRiver = piece.color == Color.RED ? source.y() <= 4 : source.y() >= 5;
        return crossedRiver && dy == 0 && dx == 1;
    }
}
