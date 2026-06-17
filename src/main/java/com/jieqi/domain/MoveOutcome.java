package com.jieqi.domain;

import com.jieqi.domain.piece.PieceType;

/**
 * 走子处理结果。提供服务器对外广播所需的全部信息。
 *
 * @param moverColor      走子方
 * @param from             起点
 * @param to               终点
 * @param movedPieceColor 移动方阵营（用于显示）
 * @param isCapture        是否吃子
 * @param captureCoord     被吃位置（== to）
 * @param capturedPieceColor 被吃方阵营
 * @param capturedType     被吃棋子真实类型。若为暗子，对被吃方应是 NULL（由 Game 广播层处理）。
 * @param wasHiddenBefore 源棋子移动前是否为暗子
 * @param revealedType     若 wasHiddenBefore，移动后翻明出的真实类型；否则为 null
 * @param kingCaptured     是否吃掉对方将/帅
 */
public record MoveOutcome(
        Color moverColor,
        Coord from,
        Coord to,
        Color movedPieceColor,
        boolean isCapture,
        Coord captureCoord,
        Color capturedPieceColor,
        PieceType capturedType,
        boolean wasHiddenBefore,
        PieceType revealedType,
        boolean kingCaptured
) {
    public boolean revealed() {
        return wasHiddenBefore;
    }
}
