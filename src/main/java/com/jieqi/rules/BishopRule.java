package com.jieqi.rules;

import com.jieqi.domain.Board;
import com.jieqi.domain.Color;
import com.jieqi.domain.Piece;
import com.jieqi.domain.Pos;

final class BishopRule implements PieceRule {
    @Override
    public boolean legal(Board board, Piece piece, Pos source, Pos destination, Piece target) {
        int dx = destination.x() - source.x();
        int dy = destination.y() - source.y();
        if (Math.abs(dx) != 2 || Math.abs(dy) != 2) {
            return false;
        }
        Pos eye = new Pos(source.x() + dx / 2, source.y() + dy / 2);
        if (!board.empty(eye)) {
            return false;
        }
        if (piece.visible) {
            return true;
        }
        return piece.color == Color.RED ? destination.y() >= 5 : destination.y() <= 4;
    }
}
