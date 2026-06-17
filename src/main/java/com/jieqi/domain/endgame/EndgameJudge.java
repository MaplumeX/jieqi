package com.jieqi.domain.endgame;

import com.jieqi.domain.Board;
import com.jieqi.domain.Color;
import com.jieqi.domain.rule.MoveValidator;

/**
 * 终局判定器。
 *
 * - 将死：对方在将军且无可解除将军的合法着法 -> 对方胜
 * - 困毙：对方未被将军但无可走 -> 对方胜
 */
public final class EndgameJudge {

    private EndgameJudge() {}

    public enum Outcome { NONE, CHECKMATE, STALEMATE }

    public static class Verdict {
        public final Outcome outcome;
        public final Color winner; // 检查对方的反方
        public Verdict(Outcome outcome, Color winner) {
            this.outcome = outcome;
            this.winner = winner;
        }
        public static Verdict none() { return new Verdict(Outcome.NONE, null); }
        public static Verdict checkmate(Color winnerSide) { return new Verdict(Outcome.CHECKMATE, winnerSide); }
        public static Verdict stalemate(Color winnerSide) { return new Verdict(Outcome.STALEMATE, winnerSide); }
    }

    /**
     * 判定 sideToMove 在当前 board 下是否陷入终局（仅需检查 move 是否合法）。
     */
    public static Verdict evaluate(Board board, Color sideToMove) {
        boolean inCheck = MoveValidator.isInCheck(board, sideToMove);
        boolean hasMove = MoveValidator.hasAnyLegalMove(board, sideToMove);
        if (!hasMove) {
            if (inCheck) {
                return Verdict.checkmate(sideToMove.opponent());
            } else {
                return Verdict.stalemate(sideToMove.opponent());
            }
        }
        return Verdict.none();
    }
}
