package com.jieqi.rules;

import com.jieqi.domain.Board;
import com.jieqi.domain.Color;
import com.jieqi.domain.Move;
import com.jieqi.domain.Piece;
import com.jieqi.domain.PieceType;
import com.jieqi.domain.ValidationResult;
import java.util.EnumMap;
import java.util.Map;

public final class MoveValidator {
    private static final Map<PieceType, PieceRule> RULES = new EnumMap<>(PieceType.class);

    static {
        RULES.put(PieceType.KING, new KingRule());
        RULES.put(PieceType.ROOK, new RookRule());
        RULES.put(PieceType.KNIGHT, new KnightRule());
        RULES.put(PieceType.CANNON, new CannonRule());
        RULES.put(PieceType.PAWN, new PawnRule());
        RULES.put(PieceType.GUARD, new GuardRule());
        RULES.put(PieceType.BISHOP, new BishopRule());
    }

    private MoveValidator() {
    }

    public static ValidationResult validate(Board board, Color turn, Move move) {
        if (!move.source.inBoard() || !move.destination.inBoard()) {
            return ValidationResult.invalid("坐标越界");
        }
        Piece piece = board.get(move.source);
        if (piece == null) {
            return ValidationResult.invalid("起点没有棋子");
        }
        if (piece.color != turn) {
            return ValidationResult.invalid("不能移动对方棋子");
        }
        if (move.isFlipOnly()) {
            if (piece.visible) {
                return ValidationResult.invalid("只能原地翻开暗子");
            }
            return ValidationResult.ok();
        }
        Piece target = board.get(move.destination);
        if (target != null && target.color == piece.color) {
            return ValidationResult.invalid("不能吃己方棋子");
        }
        PieceType type = piece.movingType();
        boolean ok = RULES.get(type).legal(board, piece, move.source, move.destination, target);
        return ok ? ValidationResult.ok() : ValidationResult.invalid(type.cn + "的走法不合法");
    }
}
