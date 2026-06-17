package com.jieqi.domain;

import com.jieqi.domain.piece.PieceType;

/**
 * 一次暗子揭示的结果。
 *
 * @param coord     揭示发生位置
 * @param revealedType 揭示出的真实类型
 * @param captured   是否同时吃子
 * @param capturedCoord 被吃位置（可能等于 coord 所在的位置，仅当本次揭示由「暗子被吃」触发）
 * @param capturedType  被吃暗子的真实类型（吃子方可见）
 */
public record RevealResult(
        Coord coord,
        PieceType revealedType,
        boolean captured,
        Coord capturedCoord,
        PieceType capturedType
) {}
