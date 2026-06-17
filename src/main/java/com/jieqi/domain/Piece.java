package com.jieqi.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.jieqi.domain.piece.PieceType;

import java.util.Objects;

/**
 * 棋盘上的一枚棋子。
 *
 * @param color     阵营
 * @param realType  真实类型（服务器权威）。暗子游戏中存在 NULL 仅在协议层使用（被吃方收到）。
 * @param revealed  是否已揭示
 */
public record Piece(Color color, PieceType realType, boolean revealed) {

    public Piece {
        Objects.requireNonNull(color);
        Objects.requireNonNull(realType);
    }

    /**
     * 暗子（未揭示）当前应按虚拟身份移动；虚拟身份来自该棋子所在的中国象棋初始位置。
     * 此方法返回当前棋子移动时适用的「显示类型」，由 Board 提供（因为它依赖坐标）。
     */
    @JsonIgnore
    public PieceType displayType() {
        if (revealed) return realType;
        throw new IllegalStateException("暗子的显示类型依赖坐标，请通过 Board.displayType(coord) 获取");
    }

    public static Piece king(Color color) {
        return new Piece(color, PieceType.KING, true);
    }

    public boolean isKing() {
        return revealed && realType == PieceType.KING;
    }

    public Piece reveal(PieceType actual) {
        return new Piece(color, actual, true);
    }
}
