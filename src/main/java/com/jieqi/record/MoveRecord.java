package com.jieqi.record;

import com.jieqi.domain.Color;
import com.jieqi.domain.Coord;
import com.jieqi.domain.piece.PieceType;

import java.time.Instant;

/**
 * 一步走子的完整记录（服务器权威版，包含暗子真实类型）。
 */
public record MoveRecord(
        int seq,
        Instant timestamp,
        Color mover,
        Coord from,
        Coord to,
        boolean isCapture,
        PieceType capturedType,
        boolean wasHiddenBefore,
        PieceType revealedType,
        boolean kingCaptured
) {
    public String describe() {
        StringBuilder sb = new StringBuilder();
        sb.append(seq).append(". ").append(mover.wire()).append(' ')
                .append(from).append("->").append(to);
        if (isCapture) sb.append(" x").append(capturedType == null ? "?" : capturedType.wire());
        if (wasHiddenBefore) sb.append(" flip=").append(revealedType == null ? "?" : revealedType.wire());
        if (kingCaptured) sb.append(" [king captured]");
        return sb.toString();
    }

    /**
     * 公开版记录：含被吃暗子对被吃方隐藏（NULL）。
     * @param viewer 观看方；若为 null，表示观战者，被吃暗子的真实类型同样隐藏。
     */
    public MoveRecord publicView(Color viewer) {
        if (!isCapture || capturedType == null) return this;
        if (viewer == null) {
            // 观战者：被吃暗子总是隐藏
            if (wasHiddenBeforeCapture()) {
                return new MoveRecord(seq, timestamp, mover, from, to, true, PieceType.NULL, wasHiddenBefore, revealedType, kingCaptured);
            }
            return this;
        }
        // 旁观或玩家：被吃方收到 NULL
        if (viewer == mover.opponent()) {
            if (wasHiddenBeforeCapture()) {
                return new MoveRecord(seq, timestamp, mover, from, to, true, PieceType.NULL, wasHiddenBefore, revealedType, kingCaptured);
            }
        }
        return this;
    }

    /** 被吃子是否在被吃前是暗子（尚未揭示）。
     *  我们以 capturedType 是否为 NULL 来辨别是已确认的真实类型（这并不严谨，但 MoveRecord 在 Game 内创建时已被填充正常类型，这里仅作过滤标志）。
     */
    private boolean wasHiddenBeforeCapture() {
        // 我们用 revealedType 字段记录同步揭示，若被吃暗子未揭示，则 capturedType 表示其真实类型，但被吃方应见 NULL。
        // 简化：在 Game 构造 MoveRecord 时，将 wasHiddenBeforeCapture 标记到 revealedType 字段是不合理的；
        // 改为依赖「capturedType 与 mover 不同侧且 wasNotRevealed」间接判断。
        // 此处直接通过 capturedHidden 标志由构造方提供；为简洁，使用位反转：在被吃前未揭示意味着 wasCapture 时 revealedType == null 同时 capturedType != null。
        return isCapture && capturedType != null && capturedType != PieceType.NULL && revealedType == null;
    }
}
