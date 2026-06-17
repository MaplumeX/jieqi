package com.jieqi.domain.rule;

import com.jieqi.domain.Board;
import com.jieqi.domain.Color;
import com.jieqi.domain.Coord;
import com.jieqi.domain.Piece;
import com.jieqi.domain.piece.PieceType;

import java.util.ArrayList;
import java.util.List;

/**
 * 棋盘合一的「移动是否合法」校验，包含：
 * - 是否己方棋子
 * - 单子走法是否合法
 * - 将帅照面 / 走入将军后下一回合被吃将
 *
 * 「不应将」最终判定为「下一回合吃将方胜」，因此这里只用于 "走完一步后己方是否被对方将军"
 * 的提示。移动是否合法以走子规则为准，是否将死另由 EndgameJudge 判定。
 *
 * 不允许原地翻子（source == destination 非法）。
 */
public final class MoveValidator {

    public static final int ILLEGAL_FORMAT = 2001;
    public static final int NOT_YOUR_TURN = 2002;

    private MoveValidator() {}

    public record Result(boolean valid, String reason) {
        public static Result ok() { return new Result(true, null); }
        public static Result fail(String r) { return new Result(false, r); }
    }

    /**
     * 判定一着是否合法（不含将帅照面在将军前后的额外限制）。
     * @param board 棋盘
     * @param mover 走子方
     * @param from   起点
     * @param to     终点
     */
    public static Result validate(Board board, Color mover, Coord from, Coord to) {
        if (from == null || to == null) return Result.fail("坐标为空");
        if (!from.inBoard() || !to.inBoard()) return Result.fail("坐标越界");
        if (from.sameCell(to)) return Result.fail("不允许原地翻子");

        Piece src = board.pieceAt(from);
        if (src == null) return Result.fail("起点无棋子");
        if (src.color() != mover) return Result.fail("起点非己方棋子");

        Piece dest = board.pieceAt(to);
        if (dest != null && dest.color() == mover) return Result.fail("终点为己方棋子");

        if (!PieceMovement.canMove(board, from, to)) return Result.fail("该棋子走法不合法");

        if (wouldKingsFace(board, from, to)) return Result.fail("将帅不能照面");

        return Result.ok();
    }

    /**
     * 走子后是否会造成将帅照面。
     * 在不实际改棋盘的前提下模拟：from->to 移除后判断两王是否同列且中间无子。
     */
    public static boolean wouldKingsFace(Board board, Coord from, Coord to) {
        Board sim = board.copy();
        Piece moving = sim.pieceAt(from);
        Piece captured = sim.pieceAt(to);
        sim.place(to, moving);
        sim.remove(from);
        // 若吃掉的不是王，检查两王照面
        if (captured != null && captured.isKing()) {
            return false; // 吃将合法不算照面
        }
        return kingsFace(sim);
    }

    public static boolean kingsFace(Board board) {
        Coord redKing = board.findKing(Color.RED);
        Coord blackKing = board.findKing(Color.BLACK);
        if (redKing == null || blackKing == null) return false;
        if (redKing.x() != blackKing.x()) return false;
        return board.pathClear(redKing, blackKing);
    }

    /**
     * 给定走子方是否在将军（即对方下一步能否吃掉将/帅）。
     * 包含明子和暗子（暗子按虚拟身份进行）。
     */
    public static boolean isInCheck(Board board, Color mover) {
        Coord king = board.findKing(mover);
        if (king == null) return false;
        Color opp = mover.opponent();
        for (Coord oppFrom : board.coordsOf(opp)) {
            if (PieceMovement.canMove(board, oppFrom, king)) return true;
        }
        return false;
    }

    /**
     * 该方是否还有合法着法（用于困毙判定）。
     */
    public static boolean hasAnyLegalMove(Board board, Color mover) {
        for (Coord from : board.coordsOf(mover)) {
            for (Coord to : PieceMovement.destinations(board, from)) {
                Result r = validate(board, mover, from, to);
                if (r.valid()) {
                    // 模拟走一步看是否造成己方将帅照面（已在 validate 中处理）
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 该方合法着法集合（用于将死/困毙判定）。
     */
    public static List<Coord[]> legalMoves(Board board, Color mover) {
        List<Coord[]> list = new ArrayList<>();
        for (Coord from : board.coordsOf(mover)) {
            for (Coord to : PieceMovement.destinations(board, from)) {
                if (validate(board, mover, from, to).valid()) {
                    list.add(new Coord[]{from, to});
                }
            }
        }
        return list;
    }
}
