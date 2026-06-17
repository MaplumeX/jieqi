package com.jieqi.domain;

import com.jieqi.domain.piece.PieceType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 棋盘状态：10 行 × 9 列。坐标 x=0..8 (a..i), y=0..9.
 * 红方在下方 (y=0 是红方底线)，黑方在上方 (y=9 是黑方底线)。
 *
 * 棋子上有暗子/明子状态：
 *  - realType: 由服务器权威，客户端不可见
 *  - revealed: 是否已展示给所有玩家
 *
 * 该类内部完全可见，所有信息差过滤在 Game 层完成。
 */
public final class Board {

    public static final int WIDTH = 9;
    public static final int HEIGHT = 10;

    private final Piece[][] cells = new Piece[HEIGHT][WIDTH];

    public Board() {
        setupInitial();
    }

    private void setupInitial() {
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                Coord coord = new Coord(x, y);
                PieceType virtual = InitialLayout.virtualTypeAt(coord);
                if (virtual == null) continue;
                Color color = InitialLayout.colorAt(coord);
                boolean revealed = (virtual == PieceType.KING);
                cells[y][x] = new Piece(color, virtual, revealed);
            }
        }
    }

    public Board copy() {
        Board b = new Board();
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                b.cells[y][x] = this.cells[y][x];
            }
        }
        return b;
    }

    public Piece pieceAt(Coord c) {
        if (!c.inBoard()) return null;
        return cells[c.y()][c.x()];
    }

    public Piece pieceAt(int x, int y) {
        return cells[y][x];
    }

    public void place(Coord c, Piece p) {
        cells[c.y()][c.x()] = p;
    }

    public Piece remove(Coord c) {
        Piece old = cells[c.y()][c.x()];
        cells[c.y()][c.x()] = null;
        return old;
    }

    public void move(Coord from, Coord to) {
        Piece p = remove(from);
        cells[to.y()][to.x()] = p;
    }

    /** 暗子在 coord 的虚拟身份（用于「按初始身份移动」判定）。null 表示该坐标不在初始位置。 */
    public PieceType virtualTypeAt(Coord c) {
        return InitialLayout.virtualTypeAt(c);
    }

    /**
     * 返回 coord 处棋子当前应当按什么类型走子。
     * 已揭示 -> realType；未揭示 -> 在初始布局上的对应虚拟类型；不在初始位置但仍未揭示 -> null（极少出现，只有将/帅以外的暗子在开局已被移动且未揭示的情况下不会发生）。
     */
    public PieceType effectiveType(Coord c) {
        Piece p = pieceAt(c);
        if (p == null) return null;
        if (p.revealed()) return p.realType();
        return virtualTypeAt(c);
    }

    /** 是否仍存在该阵营的将/帅。 */
    public boolean hasKing(Color color) {
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                Piece p = cells[y][x];
                if (p != null && p.color() == color && p.isKing()) return true;
            }
        }
        return false;
    }

    public Coord findKing(Color color) {
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                Piece p = cells[y][x];
                if (p != null && p.color() == color && p.isKing()) return new Coord(x, y);
            }
        }
        return null;
    }

    /** 是否在己方半场内（含河岸）。 */
    public boolean inOwnHalf(Color color, Coord c) {
        return c.inOwnHalf(color);
    }

    /** 中间无子（不含端点）。 */
    public boolean pathClear(Coord a, Coord b) {
        if (a.x() != b.x() && a.y() != b.y()) {
            throw new IllegalArgumentException("仅支持直线段");
        }
        int dx = Integer.signum(b.x() - a.x());
        int dy = Integer.signum(b.y() - a.y());
        int x = a.x() + dx;
        int y = a.y() + dy;
        while (!(x == b.x() && y == b.y())) {
            if (cells[y][x] != null) return false;
            x += dx;
            y += dy;
        }
        return true;
    }

    /** 计算直线上 a..b（不含端点）中间的棋子数量。 */
    public int countBetween(Coord a, Coord b) {
        if (a.x() != b.x() && a.y() != b.y()) {
            throw new IllegalArgumentException("仅支持直线段");
        }
        int dx = Integer.signum(b.x() - a.x());
        int dy = Integer.signum(b.y() - a.y());
        int x = a.x() + dx;
        int y = a.y() + dy;
        int count = 0;
        while (!(x == b.x() && y == b.y())) {
            if (cells[y][x] != null) count++;
            x += dx;
            y += dy;
        }
        return count;
    }

    /**
     * 公开视角快照：明子保留真实类型；暗子统一以 'null' 字符串占位（客户端不应通过该值推导隐藏信息）。
     * 仅用于 gameStart 或调试。仅返回非空格的棋子。
     */
    public List<Map<String, Object>> publicSnapshot() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                Piece p = cells[y][x];
                if (p == null) continue;
                Map<String, Object> m = new HashMap<>();
                m.put("x", Coord.xToStr(x));
                m.put("y", y);
                m.put("color", p.color().wire());
                if (p.revealed()) {
                    m.put("type", p.realType().wire());
                    m.put("revealed", true);
                } else {
                    m.put("type", "null");
                    m.put("revealed", false);
                }
                list.add(m);
            }
        }
        return list;
    }

    /** 所有棋子坐标（用于规则与测试）。 */
    public List<Map.Entry<Coord, Piece>> allPieces() {
        List<Map.Entry<Coord, Piece>> list = new ArrayList<>();
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                Piece p = cells[y][x];
                if (p != null) list.add(Map.entry(new Coord(x, y), p));
            }
        }
        return list;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Board b)) return false;
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                if (!Objects.equals(cells[y][x], b.cells[y][x])) return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int h = 0;
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                h = 31 * h + (cells[y][x] == null ? 0 : cells[y][x].hashCode());
            }
        }
        return h;
    }

    /**
     * 棋盘的稳定签名。用于重复局面判定。
     * 不包含「未揭示的暗子真实类型」——那不影响局面合法性，只影响以后走子的具体规则。
     * 但揭示状态会影响以后走子方式，所以揭示状态要入签名。
     */
    public String signature(Color sideToMove) {
        StringBuilder sb = new StringBuilder();
        sb.append(sideToMove.wire()).append('|');
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                Piece p = cells[y][x];
                if (p == null) {
                    sb.append('.');
                } else {
                    sb.append(p.color() == Color.RED ? 'R' : 'B');
                    if (p.revealed()) {
                        sb.append(Character.forDigit(p.realType().code(), 10));
                    } else {
                        sb.append('h'); // hidden
                    }
                }
            }
            sb.append('/');
        }
        return sb.toString();
    }

    /**
     * 用于历史判定时，连同「未揭示的真实类型」一起计算的内部签名。
     * 隐藏类型不影响棋盘局面，但事实上的身份已被服务器决定，一旦揭示后可能出现不同的重复局面；
     * 为简化实现，重复局面判定使用对外可见的 signature()。
     */
    public String internalSignature(Color sideToMove) {
        StringBuilder sb = new StringBuilder();
        sb.append(sideToMove.wire()).append('|');
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                Piece p = cells[y][x];
                if (p == null) {
                    sb.append('.');
                } else {
                    sb.append(p.color() == Color.RED ? 'R' : 'B');
                    sb.append(p.realType().code());
                    sb.append(p.revealed() ? 'r' : 'h');
                }
            }
            sb.append('/');
        }
        return sb.toString();
    }

    /** 仅测试用：手动摆位。 */
    public void debugPlace(Coord c, Piece p) {
        cells[c.y()][c.x()] = p;
    }

    /** 仅测试用：手动清空棋盘。 */
    public void debugClear() {
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) cells[y][x] = null;
        }
    }

    public List<Piece> piecesOf(Color color) {
        List<Piece> list = new ArrayList<>();
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                Piece p = cells[y][x];
                if (p != null && p.color() == color) list.add(p);
            }
        }
        return list;
    }

    public List<Coord> coordsOf(Color color) {
        List<Coord> list = new ArrayList<>();
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                Piece p = cells[y][x];
                if (p != null && p.color() == color) list.add(new Coord(x, y));
            }
        }
        return list;
    }
}
