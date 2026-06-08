package com.jieqi.rules;

import com.jieqi.domain.Board;
import com.jieqi.domain.Piece;
import com.jieqi.domain.Pos;

interface PieceRule {
    boolean legal(Board board, Piece piece, Pos source, Pos destination, Piece target);
}
