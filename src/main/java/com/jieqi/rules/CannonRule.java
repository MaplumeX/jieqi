package com.jieqi.rules;

import com.jieqi.domain.Board;
import com.jieqi.domain.Piece;
import com.jieqi.domain.Pos;

final class CannonRule implements PieceRule {
    @Override
    public boolean legal(Board board, Piece piece, Pos source, Pos destination, Piece target) {
        if (source.x() != destination.x() && source.y() != destination.y()) {
            return false;
        }
        int screens = board.countBetween(source, destination);
        return target == null ? screens == 0 : screens == 1;
    }
}
