package com.jieqi;

import com.jieqi.domain.Board;
import com.jieqi.domain.Color;
import com.jieqi.domain.Coord;
import com.jieqi.domain.Piece;
import com.jieqi.domain.piece.PieceType;
import com.jieqi.domain.rule.MoveValidator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 走子规则与暗子身份的基础单元测试。
 */
public class RuleTest {

    @Test
    public void coordWireRoundTrip() {
        assertEquals(0, Coord.xFromStr("a"));
        assertEquals(8, Coord.xFromStr("i"));
        assertEquals("e", Coord.xToStr(4));
        assertThrows(IllegalArgumentException.class, () -> Coord.xFromStr("z"));
        assertThrows(IllegalArgumentException.class, () -> new Coord(9, 0));
        assertThrows(IllegalArgumentException.class, () -> new Coord(0, 10));
    }

    @Test
    public void initialBoardHasKingAsRevealedOnly() {
        Board b = new Board();
        Piece redKing = b.pieceAt(new Coord(4, 0));
        assertNotNull(redKing);
        assertTrue(redKing.revealed());
        assertEquals(PieceType.KING, redKing.realType());

        // 暗子未揭示：左车 a0
        Piece leftRook = b.pieceAt(new Coord(0, 0));
        assertNotNull(leftRook);
        assertFalse(leftRook.revealed());

        // 虚拟身份：车
        assertEquals(PieceType.ROOK, b.virtualTypeAt(new Coord(0, 0)));
        // 红方炮位 b2 -> cannon
        assertEquals(PieceType.CANNON, b.virtualTypeAt(new Coord(1, 2)));
        // 红方兵位 a3 -> pawn
        assertEquals(PieceType.PAWN, b.virtualTypeAt(new Coord(0, 3)));
        // 黑方将位 e9 -> king
        assertEquals(PieceType.KING, b.virtualTypeAt(new Coord(4, 9)));
        // 黑方炮位 h7 -> cannon
        assertEquals(PieceType.CANNON, b.virtualTypeAt(new Coord(7, 7)));
        // 黑方兵位 c6 -> pawn
        assertEquals(PieceType.PAWN, b.virtualTypeAt(new Coord(2, 6)));
    }

    @Test
    public void sourceEqualsDestinationIsIllegal() {
        Board b = new Board();
        // 红 e2e2 应判非法
        Coord from = new Coord(4, 0); // 红帅
        MoveValidator.Result r = MoveValidator.validate(b, Color.RED, from, from);
        assertFalse(r.valid());
        // 原因包含禁止原地翻子
        assertNotNull(r.reason());
    }

    @Test
    public void rookCannotBypassBlockingPiece() {
        Board b = new Board();
        // 红方左车 a0 沿 a 列直上走 a0..a1，但 a1 无子 -> 合法移动仅一格
        // 实际上 a0 是暗车，按车走法 a0a1 应合法
        MoveValidator.Result r = MoveValidator.validate(b, Color.RED, new Coord(0, 0), new Coord(0, 1));
        assertTrue(r.valid(), "红车 a0a1 应合法: " + r.reason());

        // a0 走到 a2：路径 a1 空格，dest a2 空 -> 合法
        r = MoveValidator.validate(b, Color.RED, new Coord(0, 0), new Coord(0, 2));
        assertTrue(r.valid(), "红车 a0a2 应合法（路径与终点均空）");

        // a0 走到 a4：路径穿过 a3 处红兵 -> 应非法
        r = MoveValidator.validate(b, Color.RED, newCoord(0, 0), newCoord(0, 4));
        assertFalse(r.valid());

        // a0 -> a3 终点为己方暗兵 -> 应非法
        r = MoveValidator.validate(b, Color.RED, newCoord(0, 0), newCoord(0, 3));
        assertFalse(r.valid());
    }

    @Test
    public void kingsCannotFace() {
        // 把双方将放在同列且中间格子清空 -> 应判照面非法（不允许走过去）
        Board b = new Board();
        b.debugClear();
        b.debugPlace(new Coord(4, 0), Piece.king(Color.RED));
        b.debugPlace(new Coord(4, 9), Piece.king(Color.BLACK));
        // 黑将走 e9 e8：与红帅仍同列且中间无子 -> 非法
        MoveValidator.Result r = MoveValidator.validate(b, Color.BLACK, new Coord(4, 9), new Coord(4, 8));
        assertFalse(r.valid(), "将帅照面应非法");
    }

    private static Coord newCoord(int x, int y) { return new Coord(x, y); }
}
