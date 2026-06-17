package com.jieqi.game;

import com.jieqi.domain.Board;
import com.jieqi.domain.Color;
import com.jieqi.domain.ConcealPool;
import com.jieqi.domain.Coord;
import com.jieqi.domain.MoveOutcome;
import com.jieqi.domain.Piece;
import com.jieqi.domain.endgame.EndgameJudge;
import com.jieqi.domain.endgame.EndgameReason;
import com.jieqi.domain.endgame.RepetitionTracker;
import com.jieqi.domain.piece.PieceType;
import com.jieqi.domain.rule.MoveValidator;
import com.jieqi.record.GameRecord;
import com.jieqi.record.MoveRecord;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 单局游戏状态机。
 *
 * 维护：
 *  - 棋盘 Board
 *  - 双方暗子池 ConcealPool
 *  - 当前走子方
 *  - 计时（每步 65 秒超时，服务器本地时间）
 *  - 无吃子半步计数（80 半步判和）
 *  - 长将/长捉计数
 *  - 已结束状态与原因
 *
 * 重要：客户端提交的 type 不可信，揭示完全由服务器生成。
 */
public final class Game {

    public static final long STEP_TIME_LIMIT_MS = 60_000L;
    public static final long NETWORK_GRACE_MS = 5_000L;
    public static final long STEP_DEADLINE_MS = STEP_TIME_LIMIT_MS + NETWORK_GRACE_MS;
    public static final int NO_CAPTURE_HALF_MOVE_LIMIT = 80; // 双方各 40 步

    private final String gameId;
    private final String roomId;
    private final String redUserId;
    private final String blackUserId;
    private final String redNickname;
    private final String blackNickname;
    private final Instant startTime;

    private final Board board = new Board();
    private final ConcealPool redPool = new ConcealPool(Color.RED);
    private final ConcealPool blackPool = new ConcealPool(Color.BLACK);
    private final GameRecord record;

    private Color currentColor = Color.RED;
    private long stepStartTime;
    private int halfMoveClock = 0; // 无吃子半步计数

    private boolean finished = false;
    private EndgameReason endReason;
    private Color winner;

    private final RepetitionTracker repetitionTracker = new RepetitionTracker();

    public Game(String gameId, String roomId,
                String redUserId, String blackUserId,
                String redNickname, String blackNickname) {
        this.gameId = gameId;
        this.roomId = roomId;
        this.redUserId = redUserId;
        this.blackUserId = blackUserId;
        this.redNickname = redNickname;
        this.blackNickname = blackNickname;
        this.startTime = Instant.now();
        this.stepStartTime = System.currentTimeMillis();
        this.record = new GameRecord(gameId, roomId, redUserId, blackUserId,
                redNickname, blackNickname, startTime);
    }

    // ---------- accessors ----------

    public String gameId() { return gameId; }
    public String roomId() { return roomId; }
    public String redUserId() { return redUserId; }
    public String blackUserId() { return blackUserId; }
    public String redNickname() { return redNickname; }
    public String blackNickname() { return blackNickname; }
    public Color currentColor() { return currentColor; }
    public Color colorOf(String userId) {
        if (userId == null) return null;
        if (userId.equals(redUserId)) return Color.RED;
        if (userId.equals(blackUserId)) return Color.BLACK;
        return null;
    }
    public String userIdOf(Color c) {
        return c == Color.RED ? redUserId : blackUserId;
    }
    public String nicknameOf(Color c) {
        return c == Color.RED ? redNickname : blackNickname;
    }
    public Board board() { return board; }
    public GameRecord record() { return record; }
    public boolean isFinished() { return finished; }
    public EndgameReason endReason() { return endReason; }
    public Color winner() { return winner; }

    public long stepDeadline() { return stepStartTime + STEP_DEADLINE_MS; }
    public long stepStartTime() { return stepStartTime; }

    public ConcealPool poolOf(Color c) { return c == Color.RED ? redPool : blackPool; }

    // ---------- handling ----------

    public Optional<String> userId(String moverColor) {
        return Optional.ofNullable(userIdOf(Color.fromWire(moverColor)));
    }

    /**
     * 处理一次走子。
     *
     * @return 走子结果。若无效，返回 MoveResult.valid=false 不改变棋盘。
     */
    public MoveResult applyMove(String userId, Coord from, Coord to, boolean clientIsFlip) {
        if (finished) {
            return MoveResult.illegal("对局已结束");
        }
        Color moverColor = colorOf(userId);
        if (moverColor == null) {
            return MoveResult.illegal("玩家不在此对局中");
        }
        if (moverColor != currentColor) {
            return MoveResult.illegal("未轮到本方走子", 2002);
        }
        long now = System.currentTimeMillis();
        if (now - stepStartTime > STEP_DEADLINE_MS) {
            // 超时：判当前方负
            finish(EndgameReason.TIMEOUT, moverColor.opponent());
            return MoveResult.timeout(moverColor);
        }

        MoveValidator.Result vr = MoveValidator.validate(board, moverColor, from, to);
        if (!vr.valid()) {
            return MoveResult.illegal(vr.reason());
        }

        // 应用走子
        Piece moving = board.pieceAt(from);
        Piece captured = board.pieceAt(to);
        boolean isCapture = captured != null;
        boolean wasHiddenBefore = !moving.revealed();
        PieceType revealedType = null;
        PieceType capturedHiddenRealType = null;

        // 移动落子
        board.remove(from);
        board.place(to, moving);

        // 若暗子被吃，此时须给出真实类型（并不揭示给被吃方）
        boolean capturedWasHidden = isCapture && !captured.revealed();
        if (capturedWasHidden) {
            // 服务器权威：从被吃方暗子池抽取
            capturedHiddenRealType = poolOf(captured.color()).revealOnCapture();
            // 被吃方暗子池已经减少；记录到权威棋谱中
        }

        // 若移动方是暗子，按规则揭示
        if (wasHiddenBefore) {
            revealedType = poolOf(moving.color()).drawRandom();
            Piece newPiece = moving.reveal(revealedType);
            board.place(to, newPiece);
        }

        boolean kingCaptured = isCapture && captured.isKing();

        MoveOutcome outcome = new MoveOutcome(
                moverColor, from, to, moving.color(),
                isCapture, isCapture ? to : null,
                isCapture ? captured.color() : null,
                capturedWasHidden ? capturedHiddenRealType :
                        (isCapture ? captured.realType() : null),
                wasHiddenBefore, revealedType,
                kingCaptured
        );

        // 记录棋谱
        int seq = record.moves().size() + 1;
        record.addMove(new MoveRecord(
                seq, Instant.now(), moverColor,
                from, to,
                isCapture,
                isCapture ?
                        (capturedWasHidden ? capturedHiddenRealType : captured.realType())
                        : null,
                wasHiddenBefore,
                revealedType,
                kingCaptured
        ));

        // 更新无吃子计数
        if (isCapture) {
            halfMoveClock = 0;
        } else {
            halfMoveClock++;
        }

        // 更新计时
        currentColor = currentColor.opponent();
        stepStartTime = System.currentTimeMillis();

        // 检查吃将
        if (kingCaptured) {
            finish(EndgameReason.KING_CAPTURED, moverColor);
            return MoveResult.ok(outcome, kingCaptured);
        }

        // 检查重复局面（长将/长捉）
        RepetitionTracker.Outcome rep = repetitionTracker.update(
                board, moverColor, from, to, isCapture, kingCaptured);
        if (rep == RepetitionTracker.Outcome.LONG_CHECK_LOSS
                || rep == RepetitionTracker.Outcome.LONG_CHASE_LOSS) {
            finish(EndgameReason.REPETITION_LOSS, moverColor);
            return MoveResult.ok(outcome, false);
        }
        if (rep == RepetitionTracker.Outcome.LONG_CHASE_DRAW) {
            finish(EndgameReason.REPETITION_DRAW, null);
            return MoveResult.ok(outcome, false);
        }

        // 检查 40 回合无吃子和
        if (halfMoveClock >= NO_CAPTURE_HALF_MOVE_LIMIT) {
            finish(EndgameReason.DRAW_NO_CAPTURE, null);
            return MoveResult.ok(outcome, false);
        }

        // 检查将死 / 困毙
        EndgameJudge.Verdict verdict = EndgameJudge.evaluate(board, currentColor);
        if (verdict.outcome == EndgameJudge.Outcome.CHECKMATE) {
            finish(EndgameReason.CHECKMATE, verdict.winner);
            return MoveResult.ok(outcome, false);
        } else if (verdict.outcome == EndgameJudge.Outcome.STALEMATE) {
            finish(EndgameReason.STALEMATE, verdict.winner);
            return MoveResult.ok(outcome, false);
        }

        return MoveResult.ok(outcome, false);
    }

    /**
     * 玩家认输。
     */
    public void resign(String userId) {
        Color loser = colorOf(userId);
        if (loser == null) return;
        if (finished) return;
        finish(EndgameReason.RESIGN, loser.opponent());
    }

    /**
     * 断线：判负。
     */
    public void disconnect(String userId) {
        Color loser = colorOf(userId);
        if (loser == null) return;
        if (finished) return;
        finish(EndgameReason.DISCONNECT, loser.opponent());
    }

    /**
     * 协议和棋。
     */
    public void agreeDraw() {
        if (finished) return;
        finish(EndgameReason.DRAW_AGREED, null);
    }

    public void finish(EndgameReason reason, Color winner) {
        this.finished = true;
        this.endReason = reason;
        this.winner = winner;
        record.finish(reason, winner, Instant.now());
    }

    /**
     * 服务器超时检查：由 Game 调度线程定时调用。
     * 若超时则判负并返回 timeout。
     */
    public boolean checkTimeout() {
        if (finished) return false;
        long now = System.currentTimeMillis();
        if (now - stepStartTime > STEP_DEADLINE_MS) {
            Color loser = currentColor;
            finish(EndgameReason.TIMEOUT, loser.opponent());
            return true;
        }
        return false;
    }

    public int halfMoveClock() { return halfMoveClock; }

    /**
     * 用于初始 gameStart 广播的公共棋盘快照。仅明子（含将/帅）显示真实类型，暗子一律 type=null。
     */
    public List<java.util.Map<String, Object>> publicBoard() {
        return board.publicSnapshot();
    }
}
