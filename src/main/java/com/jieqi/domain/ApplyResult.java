package com.jieqi.domain;

public record ApplyResult(boolean valid, String reason, PieceType flipResult, Piece capturedPiece) {
    public static ApplyResult valid(PieceType flipResult, Piece capturedPiece) {
        return new ApplyResult(true, "", flipResult, capturedPiece);
    }

    public static ApplyResult invalid(String reason) {
        return new ApplyResult(false, reason, null, null);
    }
}
