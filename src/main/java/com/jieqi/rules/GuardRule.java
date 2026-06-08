package com.jieqi.rules;

import com.jieqi.domain.Board;
import com.jieqi.domain.Piece;
import com.jieqi.domain.Pos;

final class GuardRule implements PieceRule {
    @Override
    public boolean legal(Board board, Piece piece, Pos source, Pos destination, Piece target) {
        int dx = Math.abs(destination.x() - source.x());
        int dy = Math.abs(destination.y() - source.y());
        if (dx != 1 || dy != 1) {
            return false;
        }
        return piece.visible || RuleSupport.inPalace(piece.color, destination);
    }
}
