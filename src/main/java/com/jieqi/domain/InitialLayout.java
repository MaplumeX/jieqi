package com.jieqi.domain;

import com.jieqi.domain.piece.PieceType;

/**
 * 揭棋初始布局：与中国象棋一致。
 *
 * 列 (x=0..8): a b c d e f g h i
 * 行 (y=0)     红方底线: 车 马 相 仕 帅 仕 相 马 车
 * 红方 y=2:    炮   (x=1, x=7)
 * 红方 y=3:    兵   (x=0,2,4,6,8)
 * 黑方 y=6:    卒   (x=0,2,4,6,8)
 * 黑方 y=7:    炮   (x=1, x=7)
 * 黑方 y=9:    将 ... (镜像)
 *
 * 除将/帅开局即明外，其他均为暗子。虚拟身份由这个布局决定，由 Board 给出。
 */
public final class InitialLayout {

    private InitialLayout() {}

    /**
     * 返回该坐标在中国象棋初始布局中的棋子类型。
     * 用于「暗子首次按原位置身份行动」的虚拟身份判定。
     */
    public static PieceType virtualTypeAt(Coord c) {
        int x = c.x();
        int y = c.y();
        Color color = c.y() <= 4 ? Color.RED : Color.BLACK;

        if (y == 0 || y == 9) {
            int mirrorX = (color == Color.RED) ? x : (8 - x);
            return switch (mirrorX) {
                case 0, 8 -> PieceType.ROOK;
                case 1, 7 -> PieceType.KNIGHT;
                case 2, 6 -> PieceType.BISHOP;
                case 3, 5 -> PieceType.GUARD;
                case 4 -> PieceType.KING;
                default -> throw new IllegalStateException("unreachable");
            };
        }
        if (y == 2 || y == 7) {
            if (x == 1 || x == 7) return PieceType.CANNON;
            return null;
        }
        if (y == 3 || y == 6) {
            if (x == 0 || x == 2 || x == 4 || x == 6 || x == 8) return PieceType.PAWN;
            return null;
        }
        return null;
    }

    /**
     * 返回该坐标是否在初始布局上有棋子（用于开局摆棋）。
     */
    public static boolean hasInitialPiece(Coord c) {
        return virtualTypeAt(c) != null;
    }

    /**
     * 给定坐标对应的阵营（基于 y 轴判断）。
     */
    public static Color colorAt(Coord c) {
        return c.y() <= 4 ? Color.RED : Color.BLACK;
    }
}
