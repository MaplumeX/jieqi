package com.jieqi.record;

import com.jieqi.domain.Color;
import com.jieqi.domain.endgame.EndgameReason;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 一局对战的完整记录（含服务器内部信息，用于复盘）。
 */
public class GameRecord {

    private final String gameId;
    private final String roomId;
    private final String redUserId;
    private final String blackUserId;
    private final String redNickname;
    private final String blackNickname;
    private final Instant startTime;
    private Instant endTime;
    private EndgameReason reason;
    private Color winner;
    private final List<MoveRecord> moves = new ArrayList<>();

    public GameRecord(String gameId, String roomId,
                      String redUserId, String blackUserId,
                      String redNickname, String blackNickname,
                      Instant startTime) {
        this.gameId = gameId;
        this.roomId = roomId;
        this.redUserId = redUserId;
        this.blackUserId = blackUserId;
        this.redNickname = redNickname;
        this.blackNickname = blackNickname;
        this.startTime = startTime;
    }

    public void addMove(MoveRecord m) { moves.add(m); }

    public void finish(EndgameReason reason, Color winner, Instant endTime) {
        this.reason = reason;
        this.winner = winner;
        this.endTime = endTime;
    }

    public String gameId() { return gameId; }
    public String roomId() { return roomId; }
    public String redUserId() { return redUserId; }
    public String blackUserId() { return blackUserId; }
    public String redNickname() { return redNickname; }
    public String blackNickname() { return blackNickname; }
    public Instant startTime() { return startTime; }
    public Instant endTime() { return endTime; }
    public EndgameReason reason() { return reason; }
    public Color winner() { return winner; }
    public List<MoveRecord> moves() { return List.copyOf(moves); }

    /**
     * 公开复盘版本：被吃暗子对原被吃方隐藏 NULL。
     */
    public List<MoveRecord> publicMoves(Color viewer) {
        List<MoveRecord> list = new ArrayList<>();
        for (MoveRecord m : moves) list.add(m.publicView(viewer));
        return list;
    }
}
