package com.jieqi.domain;

import com.jieqi.rules.MoveValidator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class Game {
    private static final int NO_CAPTURE_DRAW_PLY = 40;
    private static final int REPETITIVE_ATTACK_LIMIT = 6;

    private final Board board;
    private Color turn = Color.RED;
    private int noCapturePly;
    private boolean over;
    private Color winner;
    private String resultReason;
    private final List<String> notation = new ArrayList<>();
    private final Map<Color, AttackCounter> checkCounters = new EnumMap<>(Color.class);
    private final Map<Color, AttackCounter> chaseCounters = new EnumMap<>(Color.class);

    public Game(Random random) {
        this.board = Board.initial(random);
        for (Color color : Color.values()) {
            checkCounters.put(color, new AttackCounter());
            chaseCounters.put(color, new AttackCounter());
        }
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
        return apply(player, move, null);
    }

    public ApplyResult apply(Color player, Move move, Long serverReceiveTime) {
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

        notation.add((player == Color.RED ? "R " : "B ") + move.notation(flipResult, serverReceiveTime));
        noCapturePly = captured ? 0 : noCapturePly + 1;
        RepetitionResult repetition = updateRepetition(player);
        if (capturedPiece != null && capturedPiece.realType == PieceType.KING) {
            finish(player, "kingCaptured");
        } else if (repetition == RepetitionResult.LONG_CHECK) {
            finish(player.opposite(), "longCheck");
        } else if (repetition == RepetitionResult.LONG_CHASE) {
            finish(player.opposite(), "longChase");
        } else if (repetition == RepetitionResult.PAWN_LONG_CHASE_DRAW) {
            finish(null, "pawnLongChaseDraw");
        } else if (noCapturePly >= NO_CAPTURE_DRAW_PLY) {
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

    private RepetitionResult updateRepetition(Color player) {
        AttackState attack = currentAttackState(player);
        if (attack.checking()) {
            chaseCounters.get(player).reset();
            int count = checkCounters.get(player).mark(attack.checkSignature());
            return count >= REPETITIVE_ATTACK_LIMIT ? RepetitionResult.LONG_CHECK : RepetitionResult.NONE;
        }
        checkCounters.get(player).reset();
        if (attack.chasing()) {
            int count = chaseCounters.get(player).mark(attack.chaseSignature());
            if (count >= REPETITIVE_ATTACK_LIMIT) {
                return attack.pawnOnlyChase()
                        ? RepetitionResult.PAWN_LONG_CHASE_DRAW
                        : RepetitionResult.LONG_CHASE;
            }
            return RepetitionResult.NONE;
        }
        chaseCounters.get(player).reset();
        return RepetitionResult.NONE;
    }

    private AttackState currentAttackState(Color attackerColor) {
        Pos king = findKing(attackerColor.opposite());
        List<String> checks = new ArrayList<>();
        List<String> chases = new ArrayList<>();
        boolean pawnOnlyChase = true;
        for (Pos source : board.occupiedPositions()) {
            Piece attacker = board.get(source);
            if (attacker == null || attacker.color != attackerColor) {
                continue;
            }
            PieceType movingType = attacker.movingType();
            if (king != null && canAttack(source, king)) {
                checks.add(king.wire());
            }
            for (Pos target : board.occupiedPositions()) {
                Piece targetPiece = board.get(target);
                if (targetPiece == null
                        || targetPiece.color == attackerColor
                        || targetPiece.realType == PieceType.KING) {
                    continue;
                }
                if (canAttack(source, target)) {
                    chases.add(target.wire() + ":" + targetPiece.realType.code);
                    pawnOnlyChase = pawnOnlyChase && movingType == PieceType.PAWN;
                }
            }
        }
        Collections.sort(checks);
        Collections.sort(chases);
        return new AttackState(
                !checks.isEmpty(),
                String.join("|", checks),
                !chases.isEmpty(),
                String.join("|", chases),
                !chases.isEmpty() && pawnOnlyChase
        );
    }

    private Pos findKing(Color color) {
        for (Pos pos : board.occupiedPositions()) {
            Piece piece = board.get(pos);
            if (piece != null && piece.color == color && piece.realType == PieceType.KING) {
                return pos;
            }
        }
        return null;
    }

    private boolean canAttack(Pos source, Pos target) {
        return MoveValidator.validate(board, board.get(source).color, new Move(source, target, false, null)).valid();
    }

    private enum RepetitionResult {
        NONE,
        LONG_CHECK,
        LONG_CHASE,
        PAWN_LONG_CHASE_DRAW
    }

    private record AttackState(
            boolean checking,
            String checkSignature,
            boolean chasing,
            String chaseSignature,
            boolean pawnOnlyChase
    ) {
    }

    private static final class AttackCounter {
        private String signature;
        private int count;

        int mark(String nextSignature) {
            if (nextSignature.equals(signature)) {
                count++;
            } else {
                signature = nextSignature;
                count = 1;
            }
            return count;
        }

        void reset() {
            signature = null;
            count = 0;
        }
    }
}
