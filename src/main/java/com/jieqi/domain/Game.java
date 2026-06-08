package com.jieqi.domain;

import com.jieqi.rules.MoveValidator;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class Game {
    private final Board board;
    private Color turn = Color.RED;
    private int noCapturePly;
    private boolean over;
    private Color winner;
    private String resultReason;
    private final List<String> notation = new ArrayList<>();

    public Game(Random random) {
        this.board = Board.initial(random);
    }

    public Board board() {
        return board;
    }

    public Color turn() {
        return turn;
    }

    public boolean over() {
        return over;
    }

    public Color winner() {
        return winner;
    }

    public String resultReason() {
        return resultReason;
    }

    public List<String> notation() {
        return notation;
    }

    public ApplyResult apply(Color player, Move move) {
        if (over) {
            return ApplyResult.invalid("对局已经结束");
        }
        if (player != turn) {
            return ApplyResult.invalid("还没有轮到你走棋");
        }
        ValidationResult validation = MoveValidator.validate(board, turn, move);
        if (!validation.valid()) {
            return ApplyResult.invalid(validation.reason());
        }
        Piece piece = board.get(move.source);
        PieceType flipResult = null;
        boolean captured = false;
        Piece capturedPiece = null;

        if (move.isFlipOnly()) {
            piece.visible = true;
            flipResult = piece.realType;
        } else {
            capturedPiece = board.get(move.destination);
            captured = capturedPiece != null;
            board.move(move.source, move.destination);
            if (!piece.visible) {
                piece.visible = true;
                flipResult = piece.realType;
            }
        }

        notation.add((player == Color.RED ? "R " : "B ") + move.notation(flipResult));
        noCapturePly = captured ? 0 : noCapturePly + 1;
        if (capturedPiece != null && capturedPiece.realType == PieceType.KING) {
            finish(player, "kingCaptured");
        } else if (noCapturePly >= 80) {
            finish(null, "draw40NoCapture");
        } else {
            turn = turn.opposite();
        }
        return ApplyResult.valid(flipResult, capturedPiece);
    }

    public void resign(Color loser) {
        finish(loser.opposite(), "resign");
    }

    public void timeout(Color loser) {
        finish(loser.opposite(), "timeout");
    }

    private void finish(Color winnerColor, String reason) {
        this.over = true;
        this.winner = winnerColor;
        this.resultReason = reason;
    }
}
