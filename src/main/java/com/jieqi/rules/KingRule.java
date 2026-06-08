package com.jieqi.rules;

import com.jieqi.domain.Board;
import com.jieqi.domain.Piece;
import com.jieqi.domain.PieceType;
import com.jieqi.domain.Pos;

final class KingRule implements PieceRule {
    @Override
    public boolean legal(Board board, Piece piece, Pos source, Pos destination, Piece target) {
        if (target != null && target.realType == PieceType.KING && source.x() == destination.x()) {
            return board.countBetween(source, destination) == 0;
        }
        int dx = Math.abs(source.x() - destination.x());
        int dy = Math.abs(source.y() - destination.y());
        if (dx + dy != 1) {
            return false;
        }
        return RuleSupport.inPalace(piece.color, destination);
    }
}
