package com.jieqi.domain.rule;

import com.jieqi.domain.Board;
import com.jieqi.domain.Color;
import com.jieqi.domain.Coord;
import com.jieqi.domain.Piece;
import com.jieqi.domain.piece.PieceType;

import java.util.ArrayList;
import java.util.List;

/**
 * 单枚棋子移动规则校验。不考虑将帅照面、将军，那是 MoveValidator 的责任。
 * 该类只判断「这一枚棋子按其当前显示身份能否从 from 走到 to」。
 */
public final class PieceMovement {

    private PieceMovement() {}

    public static boolean canMove(Board board, Coord from, Coord to) {
        Piece p = board.pieceAt(from);
        if (p == null) return false;
        if (from.sameCell(to)) return false;
        Piece dest = board.pieceAt(to);
        if (dest != null && dest.color() == p.color()) return false;

        PieceType type = board.effectiveType(from);
        if (type == null) return false;
        return switch (type) {
            case KING -> moveKing(board, p, from, to);
            case ROOK -> moveRook(board, p, from, to);
            case KNIGHT -> moveKnight(board, p, from, to);
            case CANNON -> moveCannon(board, p, from, to);
            case PAWN -> movePawn(board, p, from, to);
            case GUARD -> moveGuard(board, p, from, to);
            case BISHOP -> moveBishop(board, p, from, to);
            case NULL -> false;
        };
    }

    /** 生成 from 处棋子的全部合法目的地（仅按单子规则，不含将帅照面）。 */
    public static List<Coord> destinations(Board board, Coord from) {
        List<Coord> list = new ArrayList<>();
        for (int y = 0; y < Board.HEIGHT; y++) {
            for (int x = 0; x < Board.WIDTH; x++) {
                Coord to = new Coord(x, y);
                if (from.sameCell(to)) continue;
                if (canMove(board, from, to)) list.add(to);
            }
        }
        return list;
    }

    private static boolean moveKing(Board board, Piece p, Coord from, Coord to) {
        if (!to.inPalace(p.color())) return false;
        int dx = Math.abs(to.x() - from.x());
        int dy = Math.abs(to.y() - from.y());
        if (dx + dy != 1) return false;
        return true;
    }

    private static boolean moveRook(Board board, Piece p, Coord from, Coord to) {
        if (from.x() != to.x() && from.y() != to.y()) return false;
        return board.pathClear(from, to);
    }

    private static boolean moveKnight(Board board, Piece p, Coord from, Coord to) {
        int dx = to.x() - from.x();
        int dy = to.y() - from.y();
        int adx = Math.abs(dx);
        int ady = Math.abs(dy);
        if (!((adx == 1 && ady == 2) || (adx == 2 && ady == 1))) return false;
        // 蹩马腿
        Coord leg;
        if (adx == 2) {
            leg = new Coord(from.x() + (dx > 0 ? 1 : -1), from.y());
        } else {
            leg = new Coord(from.x(), from.y() + (dy > 0 ? 1 : -1));
        }
        if (board.pieceAt(leg) != null) return false;
        return true;
    }

    private static boolean moveCannon(Board board, Piece p, Coord from, Coord to) {
        if (from.x() != to.x() && from.y() != to.y()) return false;
        int between = board.countBetween(from, to);
        Piece dest = board.pieceAt(to);
        if (dest == null) {
            return between == 0;
        } else {
            return between == 1;
        }
    }

    private static boolean movePawn(Board board, Piece p, Coord from, Coord to) {
        int dx = to.x() - from.x();
        int dy = to.y() - from.y();
        int adx = Math.abs(dx);
        int ady = Math.abs(dy);
        if (adx + ady != 1) return false;
        boolean crossed = from.crossedRiver(p.color());
        if (!crossed) {
            // 未过河：只能前进
            int forward = (p.color() == Color.RED) ? 1 : -1;
            return dy == forward && dx == 0;
        } else {
            int forward = (p.color() == Color.RED) ? 1 : -1;
            if (dx == 0 && dy == forward) return true;
            return dy == 0 && adx == 1;
        }
    }

    private static boolean moveGuard(Board board, Piece p, Coord from, Coord to) {
        // 明子后可离宫、可过河（PRD 4.2：guard 离宫后可走全盘）
        // 走法：斜走一格
        int dx = Math.abs(to.x() - from.x());
        int dy = Math.abs(to.y() - from.y());
        if (dx != 1 || dy != 1) return false;
        return true;
    }

    private static boolean moveBishop(Board board, Piece p, Coord from, Coord to) {
        // 走田字
        int dx = to.x() - from.x();
        int dy = to.y() - from.y();
        if (Math.abs(dx) != 2 || Math.abs(dy) != 2) return false;
        // 塞象眼
        Coord eye = new Coord(from.x() + dx / 2, from.y() + dy / 2);
        if (board.pieceAt(eye) != null) return false;
        return true;
    }
}
