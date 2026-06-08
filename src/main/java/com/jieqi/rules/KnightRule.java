package com.jieqi.rules;

import com.jieqi.domain.Board;
import com.jieqi.domain.Piece;
import com.jieqi.domain.Pos;

final class KnightRule implements PieceRule {
    @Override
    public boolean legal(Board board, Piece piece, Pos source, Pos destination, Piece target) {
        int dx = destination.x() - source.x();
        int dy = destination.y() - source.y();
        if (!((Math.abs(dx) == 1 && Math.abs(dy) == 2) || (Math.abs(dx) == 2 && Math.abs(dy) == 1))) {
            return false;
        }
        Pos leg = Math.abs(dx) == 2
                ? new Pos(source.x() + Integer.signum(dx), source.y())
                : new Pos(source.x(), source.y() + Integer.signum(dy));
        return board.empty(leg);
    }
}
