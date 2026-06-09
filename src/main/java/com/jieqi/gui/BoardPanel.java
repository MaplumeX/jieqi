package com.jieqi.gui;

import com.jieqi.domain.Board;
import com.jieqi.domain.Color;
import com.jieqi.domain.Piece;
import com.jieqi.domain.Pos;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JPanel;

final class BoardPanel extends JPanel {
    private static final int MIN_CELL = 52;
    private static final int PIECE_SIZE = 42;

    private final Supplier<Board> boardSupplier;
    private final Supplier<Color> colorSupplier;
    private final Supplier<Pos> selectedSupplier;
    private final Consumer<Pos> clickHandler;
    private int cell = MIN_CELL;
    private int left = 56;
    private int top = 40;

    BoardPanel(
            Supplier<Board> boardSupplier,
            Supplier<Color> colorSupplier,
            Supplier<Pos> selectedSupplier,
            Consumer<Pos> clickHandler
    ) {
        this.boardSupplier = boardSupplier;
        this.colorSupplier = colorSupplier;
        this.selectedSupplier = selectedSupplier;
        this.clickHandler = clickHandler;
        setPreferredSize(new Dimension(620, 700));
        setMinimumSize(new Dimension(520, 600));
        setBackground(new java.awt.Color(239, 214, 166));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                Pos pos = pointToPos(event.getX(), event.getY());
                if (pos != null) {
                    clickHandler.accept(pos);
                }
            }
        });
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            calculateGeometry();
            drawBoard(g);
            drawPieces(g);
        } finally {
            g.dispose();
        }
    }

    private void calculateGeometry() {
        int usableWidth = Math.max(1, getWidth() - 112);
        int usableHeight = Math.max(1, getHeight() - 88);
        cell = Math.max(38, Math.min(usableWidth / 8, usableHeight / 9));
        left = (getWidth() - cell * 8) / 2;
        top = (getHeight() - cell * 9) / 2;
    }

    private void drawBoard(Graphics2D g) {
        g.setColor(new java.awt.Color(106, 72, 36));
        g.setStroke(new BasicStroke(2f));
        for (int x = 0; x < 9; x++) {
            int px = left + x * cell;
            if (x == 0 || x == 8) {
                g.drawLine(px, top, px, top + 9 * cell);
            } else {
                g.drawLine(px, top, px, top + 4 * cell);
                g.drawLine(px, top + 5 * cell, px, top + 9 * cell);
            }
        }
        for (int y = 0; y < 10; y++) {
            int py = top + y * cell;
            g.drawLine(left, py, left + 8 * cell, py);
        }
        drawPalace(g, 0);
        drawPalace(g, 7);

        g.setFont(new Font("SansSerif", Font.BOLD, Math.max(18, cell / 3)));
        g.setColor(new java.awt.Color(139, 85, 38));
        String river = currentColor() == Color.BLACK ? "漢界        楚河" : "楚河        漢界";
        FontMetrics fm = g.getFontMetrics();
        g.drawString(river, left + (8 * cell - fm.stringWidth(river)) / 2, top + 4 * cell + cell / 2 + fm.getAscent() / 2);

        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        g.setColor(new java.awt.Color(93, 63, 32));
        for (int screenX = 0; screenX < 9; screenX++) {
            Pos pos = screenToBoard(screenX, 9);
            String label = String.valueOf((char) ('a' + pos.x()));
            g.drawString(label, left + screenX * cell - 4, top + 9 * cell + 24);
        }
        for (int screenY = 0; screenY < 10; screenY++) {
            Pos pos = screenToBoard(0, screenY);
            g.drawString(String.valueOf(pos.wireY()), left - 24, top + screenY * cell + 4);
        }
    }

    private void drawPalace(Graphics2D g, int startY) {
        int y0 = top + startY * cell;
        int y2 = top + (startY + 2) * cell;
        int x3 = left + 3 * cell;
        int x5 = left + 5 * cell;
        g.drawLine(x3, y0, x5, y2);
        g.drawLine(x5, y0, x3, y2);
    }

    private void drawPieces(Graphics2D g) {
        Board current = boardSupplier.get();
        if (current == null) {
            drawEmptyHint(g);
            return;
        }
        for (int y = 0; y < 10; y++) {
            for (int x = 0; x < 9; x++) {
                Pos pos = new Pos(x, y);
                Piece piece = current.get(pos);
                if (piece != null) {
                    drawPiece(g, pos, piece);
                }
            }
        }
    }

    private void drawEmptyHint(Graphics2D g) {
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
        g.setColor(new java.awt.Color(88, 65, 40));
        String text = "连接服务器后等待匹配开始";
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, (getWidth() - fm.stringWidth(text)) / 2, getHeight() / 2);
    }

    private void drawPiece(Graphics2D g, Pos pos, Piece piece) {
        int[] point = boardToPoint(pos);
        int size = Math.max(34, Math.min(PIECE_SIZE, cell - 10));
        int x = point[0] - size / 2;
        int y = point[1] - size / 2;
        Pos selected = selectedSupplier.get();
        boolean isSelected = selected != null && selected.equals(pos);

        g.setColor(piece.visible ? new java.awt.Color(255, 246, 221) : new java.awt.Color(204, 189, 160));
        g.fillOval(x, y, size, size);
        g.setStroke(new BasicStroke(isSelected ? 4f : 2f));
        g.setColor(piece.color == Color.RED ? new java.awt.Color(178, 38, 31) : new java.awt.Color(40, 40, 40));
        g.drawOval(x, y, size, size);

        String text = piece.visible ? piece.realType.cn : piece.coverType.cn;
        g.setFont(new Font("Serif", Font.BOLD, Math.max(19, size / 2)));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, point[0] - fm.stringWidth(text) / 2, point[1] + fm.getAscent() / 2 - 4);
        if (!piece.visible) {
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
            g.drawString("暗", point[0] + size / 2 - 14, point[1] + size / 2 - 6);
        }
    }

    private int[] boardToPoint(Pos pos) {
        int screenX = currentColor() == Color.BLACK ? 8 - pos.x() : pos.x();
        int screenY = currentColor() == Color.BLACK ? 9 - pos.y() : pos.y();
        return new int[]{left + screenX * cell, top + screenY * cell};
    }

    private Pos pointToPos(int px, int py) {
        int screenX = Math.round((px - left) / (float) cell);
        int screenY = Math.round((py - top) / (float) cell);
        if (screenX < 0 || screenX > 8 || screenY < 0 || screenY > 9) {
            return null;
        }
        int centerX = left + screenX * cell;
        int centerY = top + screenY * cell;
        int radius = Math.max(20, cell / 2);
        if (Math.abs(px - centerX) > radius || Math.abs(py - centerY) > radius) {
            return null;
        }
        return screenToBoard(screenX, screenY);
    }

    private Pos screenToBoard(int screenX, int screenY) {
        if (currentColor() == Color.BLACK) {
            return new Pos(8 - screenX, 9 - screenY);
        }
        return new Pos(screenX, screenY);
    }

    private Color currentColor() {
        Color color = colorSupplier.get();
        return color == null ? Color.RED : color;
    }
}
