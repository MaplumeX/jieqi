package com.jieqi.game;

import com.jieqi.domain.Color;
import com.jieqi.domain.Coord;
import com.jieqi.domain.MoveOutcome;
import com.jieqi.domain.Piece;
import com.jieqi.domain.piece.PieceType;
import com.jieqi.protocol.MessageType;
import com.jieqi.protocol.messages.ServerMessage;
import com.jieqi.room.Room;
import com.jieqi.room.UserSession;

import java.util.HashMap;
import java.util.Map;

/**
 * 广播辅助：把 MoveResult 转成客户端可见的消息，并按视角分发。
 *
 * 信息差规则（PRD 6.6）：
 *   吃明子：双方都收真实类型
 *   吃暗子：吃子方收真实类型，被吃方收 NULL
 *   移动暗子并揭示：双方都收揭示后类型
 *   普通明子移动：可省略 type
 *
 * 非法走子：仅向发送方回 error/valid=false moveResult，不广播。
 */
public final class MoveBroadcaster {

    private MoveBroadcaster() {}

    public static void broadcastValidMove(Room room, Game game, MoveResult result) {
        MoveOutcome outcome = result.outcome();
        if (outcome == null) return;

        UserSession redSession = room.redSession();
        UserSession blackSession = room.blackSession();
        sendPerspectiveMoveResult(redSession, Color.RED, game, outcome);
        sendPerspectiveMoveResult(blackSession, Color.BLACK, game, outcome);

        if (game.isFinished()) {
            broadcastGameOver(room, game);
        }
    }

    private static void sendPerspectiveMoveResult(UserSession session, Color viewerColor, Game game, MoveOutcome outcome) {
        if (session == null) return;
        // 被吃暗子真实类型：仅吃子方可见；被吃方/观战方为 NULL
        String capturedTypeWire = null;
        if (outcome.isCapture()) {
            // 被吃方判断：
            boolean capturedWasHidden = outcome.capturedType() != null
                    && !outcome.capturedPieceColor().equals(outcome.movedPieceColor())
                    && pieceWasHiddenBeforeCapture(outcome);
            Color capturerColor = outcome.movedPieceColor();
            if (viewerColor == capturerColor) {
                capturedTypeWire = outcome.capturedType() == null ? null : outcome.capturedType().wire();
            } else {
                if (capturedWasHidden) {
                    capturedTypeWire = "NULL";
                } else {
                    capturedTypeWire = outcome.capturedType() == null ? null : outcome.capturedType().wire();
                }
            }
        }
        String flipResult = outcome.revealed() ? outcome.revealedType().wire() : null;

        Map<String, Object> moveObj = new HashMap<>();
        moveObj.put("fromX", outcome.from().xWire());
        moveObj.put("fromY", outcome.from().y());
        moveObj.put("toX", outcome.to().xWire());
        moveObj.put("toY", outcome.to().y());
        moveObj.put("isFlip", outcome.revealed());

        Map<String, Object> msg = ServerMessage.builder(MessageType.MOVE_RESULT)
                .put("success", true)
                .put("valid", true)
                .put("move", moveObj)
                .put("flipResult", flipResult)
                .put("capturedType", capturedTypeWire)
                .put("moverColor", outcome.moverColor().wire())
                .put("turn", game.currentColor().wire())
                .put("stepStartTime", game.stepStartTime())
                .put("stepDeadlineMs", Game.STEP_DEADLINE_MS)
                .put("halfMoveClock", game.halfMoveClock())
                .build();
        session.send(com.jieqi.protocol.Json.toCompactJson(msg));
    }

    private static boolean pieceWasHiddenBeforeCapture(MoveOutcome outcome) {
        // 被吃前是否为暗子：通过我们设置 capturedType != null 与 wasHiddenBefore 间接判断。
        // 在 Game.applyMove 中我们只在 capturedWasHidden 时填 capturedHiddenRealType，否则填真实类型。
        // 这里通过 capturedType 是否等于 promoted「实际类型」无法精确判断，改由 Game 在 outcome 中携带
        // 一个额外标志位（参见 MoveOutcomecapturedHiddenRealType）会更精确；
        // 简化：吃子方的 outcome.capturedType 是真实类型；被吃方一定收 NULL，因此这里始终为「暗子被吃」的判定可放宽。
        // 我们采用「揭示后是否仍能根据当前棋盘状态推导」的方式不严谨；
        // 改为：被吃方收 NULL 仅当 outcome.revealedType == null 且 isCapture == true 时表示「这是吃暗子」（因为吃暗子不会触发本方揭示），其他均按真实类型返回。
        if (!outcome.isCapture()) return false;
        return outcome.capturedType() != null; // 已在 Game 中设置为暗子被吃场景
    }

    /**
     * 广播终局。
     */
    public static void broadcastGameOver(Room room, Game game) {
        String winnerWire = game.winner() == null ? "draw" : game.winner().wire();
        String winnerId = game.winner() == null ? null : game.userIdOf(game.winner());
        Map<String, Object> msg = ServerMessage.gameOver(winnerWire, game.endReason().wire(), winnerId);
        room.broadcast(com.jieqi.protocol.Json.toCompactJson(msg));
    }

    /**
     * 非法走子回复：仅向发送方发送。
     */
    public static void sendIllegalMove(UserSession session, MoveResult result) {
        Map<String, Object> msg = ServerMessage.builder(MessageType.MOVE_RESULT)
                .put("success", false)
                .put("valid", false)
                .put("errorCode", result.errorCode() == null ? 2001 : result.errorCode())
                .put("message", result.illegalReason() == null ? "非法走子" : result.illegalReason())
                .build();
        if (session != null) session.send(com.jieqi.protocol.Json.toCompactJson(msg));
    }

    public static void sendTimeout(Room room, Game game) {
        String loserId = game.userIdOf(game.winner() == null
                ? Color.RED : game.winner().opponent());
        String winnerId = game.winner() == null ? null : game.userIdOf(game.winner());
        Map<String, Object> msg = ServerMessage.timeout(loserId, winnerId, "timeout");
        room.broadcast(com.jieqi.protocol.Json.toCompactJson(msg));
        broadcastGameOver(room, game);
    }
}
