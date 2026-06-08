package com.jieqi.rules;

import com.jieqi.domain.Board;
import com.jieqi.domain.Piece;
import com.jieqi.domain.Pos;

final class RookRule implements PieceRule {
    @Override
    public boolean legal(Board board, Piece piece, Pos source, Pos destination, Piece target) {
        return (source.x() == destination.x() || source.y() == destination.y())
                && board.countBetween(source, destination) == 0;
    }
}
