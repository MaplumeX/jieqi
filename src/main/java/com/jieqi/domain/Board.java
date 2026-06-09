package com.jieqi.domain;

import com.jieqi.protocol.Json;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class Board {
    private final Piece[][] grid = new Piece[10][9];

    public static Board initial(Random random) {
        Board board = new Board();
        board.setupSide(Color.BLACK, random);
        board.setupSide(Color.RED, random);
        return board;
    }

    private void setupSide(Color color, Random random) {
        int back = color == Color.BLACK ? 0 : 9;
        int cannon = color == Color.BLACK ? 2 : 7;
        int pawn = color == Color.BLACK ? 3 : 6;

        place(new Pos(4, back), new Piece(color, PieceType.KING, PieceType.KING, false));

        List<PieceType> realTypes = new ArrayList<>();
        add(realTypes, PieceType.ROOK, 2);
        add(realTypes, PieceType.KNIGHT, 2);
        add(realTypes, PieceType.CANNON, 2);
        add(realTypes, PieceType.BISHOP, 2);
        add(realTypes, PieceType.GUARD, 2);
        add(realTypes, PieceType.PAWN, 5);
        Collections.shuffle(realTypes, random);

        List<Pos> positions = List.of(
                new Pos(0, back), new Pos(1, back), new Pos(2, back), new Pos(3, back),
                new Pos(5, back), new Pos(6, back), new Pos(7, back), new Pos(8, back),
                new Pos(1, cannon), new Pos(7, cannon),
                new Pos(0, pawn), new Pos(2, pawn), new Pos(4, pawn), new Pos(6, pawn), new Pos(8, pawn)
        );
        List<PieceType> covers = List.of(
                PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP, PieceType.GUARD,
                PieceType.GUARD, PieceType.BISHOP, PieceType.KNIGHT, PieceType.ROOK,
                PieceType.CANNON, PieceType.CANNON,
                PieceType.PAWN, PieceType.PAWN, PieceType.PAWN, PieceType.PAWN, PieceType.PAWN
        );
        for (int i = 0; i < positions.size(); i++) {
            place(positions.get(i), new Piece(color, covers.get(i), realTypes.get(i), false));
        }
    }

    private static void add(List<PieceType> types, PieceType type, int count) {
        for (int i = 0; i < count; i++) {
            types.add(type);
        }
    }

    public Piece get(Pos pos) {
        return grid[pos.y()][pos.x()];
    }

    public List<Pos> occupiedPositions() {
        List<Pos> positions = new ArrayList<>();
        for (int y = 0; y < 10; y++) {
            for (int x = 0; x < 9; x++) {
                if (grid[y][x] != null) {
                    positions.add(new Pos(x, y));
                }
            }
        }
        return positions;
    }

    public void place(Pos pos, Piece piece) {
        grid[pos.y()][pos.x()] = piece;
    }

    public Piece remove(Pos pos) {
        Piece piece = get(pos);
        place(pos, null);
        return piece;
    }

    public void move(Pos source, Pos destination) {
        Piece piece = remove(source);
        place(destination, piece);
    }

    public int countBetween(Pos source, Pos destination) {
        if (source.x() != destination.x() && source.y() != destination.y()) {
            return -1;
        }
        int dx = Integer.compare(destination.x(), source.x());
        int dy = Integer.compare(destination.y(), source.y());
        int count = 0;
        int x = source.x() + dx;
        int y = source.y() + dy;
        while (x != destination.x() || y != destination.y()) {
            if (grid[y][x] != null) {
                count++;
            }
            x += dx;
            y += dy;
        }
        return count;
    }

    public boolean empty(Pos pos) {
        return get(pos) == null;
    }

    public List<Map<String, Object>> publicCells() {
        List<Map<String, Object>> cells = new ArrayList<>();
        for (int y = 0; y < 10; y++) {
            for (int x = 0; x < 9; x++) {
                Piece piece = grid[y][x];
                if (piece == null) {
                    continue;
                }
                Map<String, Object> cell = new LinkedHashMap<>();
                cell.put("x", String.valueOf((char) ('a' + x)));
                cell.put("y", new Pos(x, y).wireY());
                cell.put("piece", piece.visible ? piece.realType.wire : piece.coverType.wire);
                cell.put("visible", piece.visible);
                cells.add(cell);
            }
        }
        return cells;
    }

    public static Board fromPublicCells(List<Object> cells) {
        Board board = new Board();
        for (Object item : cells) {
            Map<String, Object> cell = Json.asObject(item);
            String xText = String.valueOf(cell.get("x"));
            int x = Character.toLowerCase(xText.charAt(0)) - 'a';
            int wireY = ((Number) cell.get("y")).intValue();
            Pos pos = Pos.fromWire(x, wireY);
            boolean visible = Boolean.TRUE.equals(cell.get("visible"));
            Color color = cell.containsKey("color")
                    ? Color.fromWire(String.valueOf(cell.get("color")))
                    : colorFromInitialSide(pos);
            PieceType type = PieceType.fromWire(cell.get("piece"));
            board.place(pos, new Piece(color, type, visible ? type : null, visible));
        }
        return board;
    }

    public void applyPublicMove(Move move, PieceType flipResult) {
        Piece piece = get(move.source);
        if (piece == null) {
            return;
        }
        if (flipResult != null) {
            piece.realType = flipResult;
            piece.visible = true;
        }
        if (!move.isFlipOnly()) {
            move(move.source, move.destination);
        }
    }

    private static Color colorFromInitialSide(Pos pos) {
        return pos.y() < 5 ? Color.BLACK : Color.RED;
    }

    public String render() {
        StringBuilder out = new StringBuilder("    a  b  c  d  e  f  g  h  i\n");
        for (int y = 0; y < 10; y++) {
            out.append(' ').append(new Pos(0, y).wireY()).append(" ");
            for (int x = 0; x < 9; x++) {
                Piece piece = grid[y][x];
                if (piece == null) {
                    out.append(" . ");
                    continue;
                }
                String prefix = piece.color == Color.RED ? "r" : "b";
                String mark = piece.visible ? piece.realType.mark : piece.coverType.mark.toLowerCase();
                out.append(prefix).append(mark).append(' ');
            }
            out.append('\n');
        }
        out.append("小写棋子代号表示暗子当前按该位置的初始棋种行棋。\n");
        return out.toString();
    }
}
