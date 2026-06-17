package com.jieqi.game;

import com.jieqi.domain.Color;
import com.jieqi.domain.Coord;
import com.jieqi.domain.MoveOutcome;

/**
 * 一次走子的处理结果。
 *
 * - valid: 该走子是否合法并被服务器接收
 * - illegal: 若 valid=false，这是给发送方回复的原因
 * - outcome: 若 valid=true，包含行为信息与暗子揭示/被吃类型（用于按视角广播）
 * - timeout: 表示此步已超时且判当前方负
 */
public record MoveResult(boolean valid, boolean timeout, String illegalReason, Integer errorCode,
                          MoveOutcome outcome, boolean kingCaptured) {

    public static MoveResult ok(MoveOutcome outcome, boolean kingCaptured) {
        return new MoveResult(true, false, null, null, outcome, kingCaptured);
    }

    public static MoveResult illegal(String reason) {
        return new MoveResult(false, false, reason, 2001, null, false);
    }

    public static MoveResult illegal(String reason, int code) {
        return new MoveResult(false, false, reason, code, null, false);
    }

    public static MoveResult timeout(Color moverColor) {
        return new MoveResult(false, true, "超时未走子", 2003, null, false);
    }
}
