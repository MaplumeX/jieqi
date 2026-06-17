package com.jieqi.domain;

import com.jieqi.domain.piece.PieceType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 一方的暗子池：在「暗子揭示」时按剩余未揭示数量加权随机抽一个真实类型。
 *
 * 池内容（每方）：车 ×2、马 ×2、炮 ×2、兵/卒 ×5、士/仕 ×2、象/相 ×2
 * 共 15 枚。开局 15 枚暗子中，每揭示一次就从剩余池里随机除去一枚。
 *
 * 将/帅开局即明，不进池。
 */
public final class ConcealPool {

    public static final List<PieceType> FULL_POOL = List.of(
            PieceType.ROOK, PieceType.ROOK,
            PieceType.KNIGHT, PieceType.KNIGHT,
            PieceType.CANNON, PieceType.CANNON,
            PieceType.PAWN, PieceType.PAWN, PieceType.PAWN, PieceType.PAWN, PieceType.PAWN,
            PieceType.GUARD, PieceType.GUARD,
            PieceType.BISHOP, PieceType.BISHOP
    );

    private final Color color;
    private final Deque<PieceType> pool;

    public ConcealPool(Color color) {
        this(color, new ArrayList<>(FULL_POOL));
    }

    /** 测试构造：指定池内容与顺序。 */
    public ConcealPool(Color color, List<PieceType> initial) {
        this.color = Objects.requireNonNull(color);
        this.pool = new ArrayDeque<>(initial);
    }

    public Color color() {
        return color;
    }

    public int size() {
        return pool.size();
    }

    public boolean isEmpty() {
        return pool.isEmpty();
    }

    public List<PieceType> remaining() {
        return List.copyOf(pool);
    }

    /**
     * 随机从剩余池中抽取一枚类型并移除。空池时抛异常。
     */
    public PieceType drawRandom() {
        if (pool.isEmpty()) throw new IllegalStateException("暗子池已空");
        int idx = ThreadLocalRandom.current().nextInt(pool.size());
        int i = 0;
        PieceType picked = null;
        for (PieceType t : pool) {
            if (i == idx) {
                picked = t;
                break;
            }
            i++;
        }
        pool.remove(picked);
        return picked;
    }

    /**
     * 用于「暗子被吃」时强制确定其真实类型：直接随机抽取（不再通过移动揭示）。
     * 与 drawRandom 等价，但语义上表示「被吃时服务器必须给出一个真实类型」。
     */
    public PieceType revealOnCapture() {
        return drawRandom();
    }

    /** 测试用：确定性抽取指定类型（必须存在）。 */
    public PieceType drawSpecific(PieceType type) {
        boolean removed = pool.remove(type);
        if (!removed) throw new IllegalStateException("池中不存在该类型: " + type);
        return type;
    }
}
