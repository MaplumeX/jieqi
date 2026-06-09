package com.jieqi.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Map;
import java.util.Random;
import org.junit.Test;

public class GameRuleTest {
    @Test
    public void initialPublicBoardUsesRefCellShapeAndVisibleKings() {
        Board board = Board.initial(new Random(1));

        for (Map<String, Object> cell : board.publicCells()) {
            assertTrue(cell.containsKey("x"));
            assertTrue(cell.containsKey("y"));
            assertTrue(cell.containsKey("piece"));
            assertTrue(cell.containsKey("visible"));
            assertFalse(cell.containsKey("color"));
            if (PieceType.KING.wire.equals(cell.get("piece"))) {
                assertEquals(true, cell.get("visible"));
            } else {
                assertEquals(false, cell.get("visible"));
            }
        }
    }

    @Test
    public void drawsAfterFortyConsecutiveNonCaptureMoves() {
        Game game = baseGame(true);

        for (int i = 0; i < 20 && !game.over(); i++) {
            applyOk(game, Color.RED, i % 2 == 0 ? "h0" : "i1", i % 2 == 0 ? "i1" : "h0");
            if (!game.over()) {
                applyOk(game, Color.BLACK, i % 2 == 0 ? "h9" : "i8", i % 2 == 0 ? "i8" : "h9");
            }
        }

        assertTrue(game.over());
        assertNull(game.winner());
        assertEquals("draw40NoCapture", game.resultReason());
    }

    @Test
    public void repeatedCheckLosesAfterSixOccurrences() {
        Game game = baseGame(false);
        place(game, "e1", new Piece(Color.RED, PieceType.ROOK, PieceType.ROOK, true));

        repeatRedAndBlackQuietMoves(game);

        assertTrue(game.over());
        assertEquals(Color.BLACK, game.winner());
        assertEquals("longCheck", game.resultReason());
    }

    @Test
    public void repeatedNonPawnChaseLosesAfterSixOccurrences() {
        Game game = baseGame(true);
        place(game, "a1", new Piece(Color.RED, PieceType.ROOK, PieceType.ROOK, true));
        place(game, "a5", new Piece(Color.BLACK, PieceType.KNIGHT, PieceType.KNIGHT, true));

        repeatRedAndBlackQuietMoves(game);

        assertTrue(game.over());
        assertEquals(Color.BLACK, game.winner());
        assertEquals("longChase", game.resultReason());
    }

    @Test
    public void repeatedPawnChaseDrawsAfterSixOccurrences() {
        Game game = baseGame(true);
        place(game, "b1", new Piece(Color.RED, PieceType.PAWN, PieceType.PAWN, true));
        place(game, "b2", new Piece(Color.BLACK, PieceType.ROOK, PieceType.ROOK, true));

        repeatRedAndBlackQuietMoves(game);

        assertTrue(game.over());
        assertNull(game.winner());
        assertEquals("pawnLongChaseDraw", game.resultReason());
    }

    @Test
    public void capturedKingStillWinsImmediately() {
        Game game = emptyGame();
        place(game, "e0", new Piece(Color.RED, PieceType.KING, PieceType.KING, true));
        place(game, "e9", new Piece(Color.BLACK, PieceType.KING, PieceType.KING, true));
        place(game, "e1", new Piece(Color.RED, PieceType.ROOK, PieceType.ROOK, true));

        applyOk(game, Color.RED, "e1", "e9");

        assertTrue(game.over());
        assertEquals(Color.RED, game.winner());
        assertEquals("kingCaptured", game.resultReason());
    }

    private static void repeatRedAndBlackQuietMoves(Game game) {
        for (int i = 0; i < 6 && !game.over(); i++) {
            applyOk(game, Color.RED, i % 2 == 0 ? "h0" : "i1", i % 2 == 0 ? "i1" : "h0");
            if (!game.over()) {
                applyOk(game, Color.BLACK, i % 2 == 0 ? "h9" : "i8", i % 2 == 0 ? "i8" : "h9");
            }
        }
    }

    private static Game baseGame(boolean blockFlyingKings) {
        Game game = emptyGame();
        place(game, "e0", new Piece(Color.RED, PieceType.KING, PieceType.KING, true));
        place(game, "e9", new Piece(Color.BLACK, PieceType.KING, PieceType.KING, true));
        place(game, "h0", new Piece(Color.RED, PieceType.GUARD, PieceType.GUARD, true));
        place(game, "h9", new Piece(Color.BLACK, PieceType.GUARD, PieceType.GUARD, true));
        if (blockFlyingKings) {
            place(game, "e4", new Piece(Color.RED, PieceType.PAWN, PieceType.PAWN, true));
        }
        return game;
    }

    private static Game emptyGame() {
        Game game = new Game(new Random(1));
        for (int y = 0; y < 10; y++) {
            for (int x = 0; x < 9; x++) {
                game.board().remove(new Pos(x, y));
            }
        }
        return game;
    }

    private static void place(Game game, String wire, Piece piece) {
        game.board().place(Pos.parse(wire).orElseThrow(), piece);
    }

    private static void applyOk(Game game, Color color, String source, String destination) {
        ApplyResult result = game.apply(color, new Move(
                Pos.parse(source).orElseThrow(),
                Pos.parse(destination).orElseThrow(),
                false,
                null
        ));
        assertTrue(result.reason(), result.valid());
        assertFalse("unexpected over before assertion setup", game.resultReason() == null && game.over());
    }
}
