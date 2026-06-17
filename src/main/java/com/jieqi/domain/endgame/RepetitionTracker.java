package com.jieqi.domain.endgame;

import com.jieqi.domain.Board;
import com.jieqi.domain.Color;
import com.jieqi.domain.Coord;
import com.jieqi.domain.Piece;
import com.jieqi.domain.piece.PieceType;
import com.jieqi.domain.rule.MoveValidator;
import com.jieqi.domain.rule.PieceMovement;

import java.util.ArrayList;
import java.util.List;

/**
 * 长将 / 长捉判定。
 *
 * 规则：
 *  - 长将：连续将军对方，达到 6 次判长将方负
 *  - 长捉：非兵卒连续长捉对方任意棋子，达到 6 次判长捉方负
 *  - 兵/卒连续长捉任意其他棋子达到 6 次，判和
 *  - 兵/卒连续长将不判和，应判负
 *  - 中断（吃子、非将军、非捉子）时计数清零
 *
 * 实现思路：每个半步记录本回合是否将军/捉子，以及吃子情况；
 * 在 Game 中维护一个 RepetitionTracker，每次走子完成时更新并产出结论。
 */
public final class RepetitionTracker {

    public enum Outcome { NONE, LONG_CHECK_LOSS, LONG_CHASE_LOSS, LONG_CHASE_DRAW }

    public static final int THRESHOLD = 6;

    private int consecutiveCheckCount = 0;
    private int consecutiveChaseCount = 0;
    private Color chasingColor = null;

    public void reset() {
        consecutiveCheckCount = 0;
        consecutiveChaseCount = 0;
        chasingColor = null;
    }

    /**
     * 在一步走子完成后更新统计。
     *
     * @param board            走子后的棋盘
     * @param mover            走子方
     * @param movedFrom        起点坐标
     * @param movedTo          终点坐标
     * @param wasCapture       是否吃子（吃子会重置所有连续计数）
     * @param capturedKing     是否吃将
     */
    public Outcome update(Board board, Color mover, Coord movedFrom, Coord movedTo, boolean wasCapture, boolean capturedKing) {
        if (capturedKing) {
            reset();
            return Outcome.NONE;
        }
        if (wasCapture) {
            // 吃子（含将军后被吃将以外）重置所有连续计数
            reset();
            return Outcome.NONE;
        }

        boolean inCheck = MoveValidator.isInCheck(board, mover.opponent());
        boolean isChasing = detectChase(board, mover, movedFrom, movedTo);

        if (inCheck) {
            // 长将计数：连续将军，必须连续由同一方造成
            if (chasingColor == null || chasingColor != mover) {
                // 切换为长将；兵卒长将判负，非兵卒长将判负
                chasingColor = mover;
            }
            consecutiveCheckCount++;
            // 捉子计数：长将也算一种长捉；这里我们仅追踪将军
            consecutiveChaseCount = 0;
        } else if (isChasing) {
            consecutiveCheckCount = 0;
            if (chasingColor == null || chasingColor != mover) {
                chasingColor = mover;
                consecutiveChaseCount = 1;
            } else {
                consecutiveChaseCount++;
            }
        } else {
            reset();
            return Outcome.NONE;
        }

        // 6 次判定
        if (consecutiveCheckCount >= THRESHOLD) {
            // 兵卒长将：判负
            // 非兵卒长将：判负
            return Outcome.LONG_CHECK_LOSS;
        }
        if (consecutiveChaseCount >= THRESHOLD) {
            // 判断本步走子是否为兵卒
            Piece moverPiece = board.pieceAt(movedTo);
            boolean isPawn = moverPiece != null && moverPiece.revealed() && moverPiece.realType() == com.jieqi.domain.piece.PieceType.PAWN;
            // 兵卒按虚拟身份：若未揭示，按初始位置 Pawn 判断
            if (!isPawn && moverPiece != null && !moverPiece.revealed()) {
                PieceType vt = board.virtualTypeAt(movedTo);
                isPawn = vt == com.jieqi.domain.piece.PieceType.PAWN;
            }
            if (isPawn) {
                return Outcome.LONG_CHASE_DRAW;
            } else {
                return Outcome.LONG_CHASE_LOSS;
            }
        }
        return Outcome.NONE;
    }

    /**
     * 「捉子」最简判定：走子后，本方有任意棋子下一步能吃掉对方任一棋子。
     * 注意：将/帅也算棋子，但连续吃将被视为将军，已被 check 分支处理。
     * 这种判定是 PRD 给的口径的一种保守实现：只要走子后紧接一步能吃子即视为「捉子」。
     */
    private boolean detectChase(Board board, Color mover, Coord movedFrom, Coord movedTo) {
        Color opp = mover.opponent();
        // 走子已经发生在 board 上，模拟「对方下一手无法逃避被吃」过于复杂；
        // 这里采用 PRD 允许的简化：只要走子后本方存在能吃对方棋子的步即视为「捉」。
        for (Coord oppFrom : board.coordsOf(opp)) {
            Piece oppPiece = board.pieceAt(oppFrom);
            if (oppPiece == null || oppPiece.isKing()) continue;
            if (anyAttackerCanReach(board, mover, oppFrom)) return true;
        }
        return false;
    }

    private boolean anyAttackerCanReach(Board board, Color attacker, Coord target) {
        for (Coord from : board.coordsOf(attacker)) {
            if (PieceMovement.canMove(board, from, target)) return true;
        }
        return false;
    }

    public int consecutiveCheckCount() { return consecutiveCheckCount; }
    public int consecutiveChaseCount() { return consecutiveChaseCount; }
    public Color chasingColor() { return chasingColor; }
}
