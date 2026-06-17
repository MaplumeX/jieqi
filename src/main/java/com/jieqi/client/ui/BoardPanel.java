package com.jieqi.client.ui;

import com.jieqi.domain.Coord;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * 揭棋棋盘面板：自绘 9×10 棋盘背景、棋子 token，并处理点击。
 *
 * 逻辑坐标：列 a-i (0..8)，行 0..9。红方棋子在 y=0..4，黑方棋子在 y=5..9。
 * 视觉坐标：默认 (myColor == RED 或 null) 从红方视角看，x=a 在视觉左侧、
 * y=0 在视觉底部；当 myColor == BLACK 时整盘翻转 180°，让己方在底部。
 */
final class BoardPanel extends JPanel {
    /** 每个交叉点的像素尺寸。 */
    private static final int CELL = 60;
    /** 棋盘四周边距（用于坐标轴与外框）。 */
    private static final int PADDING = 28;
    /** 棋子半径。 */
    private static final int PIECE_R = 24;

    private final Function<String, Optional<String>> pieceLookup;
    private final BiConsumer<Coord, MouseEvent> onCellClicked;

    private Coord selected = null;
    private Coord lastMoveFrom = null;
    private Coord lastMoveTo = null;
    private boolean viewFlipped = false;

    BoardPanel(Function<String, Optional<String>> pieceLookup,
               BiConsumer<Coord, MouseEvent> onCellClicked) {
        this.pieceLookup = pieceLookup;
        this.onCellClicked = onCellClicked;
        setBackground(Theme.BOARD_WOOD);
        setOpaque(true);
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        MouseAdapter ma = new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { handleClick(e); }
            @Override public void mouseMoved(MouseEvent e) { setCursorAt(e); }
            @Override public void mouseExited(MouseEvent e) { setCursor(Cursor.getDefaultCursor()); }
        };
        addMouseListener(ma);
        addMouseMotionListener(ma);
    }

    void updateState(Coord selected, Coord lastFrom, Coord lastTo,
                     com.jieqi.domain.Color myColor) {
        this.selected = selected;
        this.lastMoveFrom = lastFrom;
        this.lastMoveTo = lastTo;
        this.viewFlipped = (myColor == com.jieqi.domain.Color.BLACK);
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(PADDING * 2 + CELL * 8, PADDING * 2 + CELL * 9);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            paintWood(g);
            paintLines(g);
            paintRiver(g);
            paintCoords(g);
            paintHighlights(g);
            paintPieces(g);
        } finally {
            g.dispose();
        }
    }

    private void paintWood(Graphics2D g) {
        int w = getWidth();
        int h = getHeight();
        GradientPaint gp = new GradientPaint(0, 0, Theme.BOARD_WOOD, 0, h, Theme.BOARD_WOOD_DK);
        g.setPaint(gp);
        g.fillRect(0, 0, w, h);
    }

    private void paintLines(Graphics2D g) {
        g.setColor(Theme.BOARD_LINE);
        g.setStroke(new BasicStroke(1.4f));

        int ox = PADDING;
        int oy = PADDING;
        int w = CELL * 8;
        int h = CELL * 9;

        for (int yi = 0; yi <= 9; yi++) {
            int y = oy + yi * CELL;
            g.drawLine(ox, y, ox + w, y);
        }
        for (int xi = 0; xi <= 8; xi++) {
            int x = ox + xi * CELL;
            if (xi == 0 || xi == 8) {
                g.drawLine(x, oy, x, oy + h);
            } else {
                g.drawLine(x, oy, x, oy + 4 * CELL);
                g.drawLine(x, oy + 5 * CELL, x, oy + 9 * CELL);
            }
        }

        // 九宫斜线 (按视觉行绘制：vY=0 在视觉顶部)
        g.setStroke(new BasicStroke(1.2f));
        int redTop = oy + visualRow(2) * CELL;
        int redBot = oy + visualRow(0) * CELL;
        g.drawLine(ox + 3 * CELL, redBot, ox + 5 * CELL, redTop);
        g.drawLine(ox + 5 * CELL, redBot, ox + 3 * CELL, redTop);
        int blkTop = oy + visualRow(9) * CELL;
        int blkBot = oy + visualRow(7) * CELL;
        g.drawLine(ox + 3 * CELL, blkTop, ox + 5 * CELL, blkBot);
        g.drawLine(ox + 5 * CELL, blkTop, ox + 3 * CELL, blkBot);

        g.setStroke(new BasicStroke(2.2f));
        g.drawRect(ox - 1, oy - 1, w + 2, h + 2);
    }

    private void paintRiver(Graphics2D g) {
        g.setColor(Theme.BOARD_RIVER);
        g.setFont(Theme.FONT_RIVER);
        FontMetrics fm = g.getFontMetrics();
        String river = "楚  河";
        String border = "漢  界";
        // 翻转视角时左右镜像，让两个文字位置仍左右对称
        String left = viewFlipped ? border : river;
        String right = viewFlipped ? river : border;
        int oy = PADDING;
        int yRiverTop = oy + 4 * CELL;
        int yRiverBot = oy + 5 * CELL;
        int ry = (yRiverTop + yRiverBot) / 2 + fm.getAscent() / 2 - 2;
        int bw = fm.stringWidth(right);
        g.drawString(left, PADDING + CELL, ry);
        g.drawString(right, PADDING + CELL * 6 - bw / 2 + 20, ry);
    }

    private void paintCoords(Graphics2D g) {
        g.setColor(Theme.BOARD_LINE);
        g.setFont(Theme.FONT_COORD);
        FontMetrics fm = g.getFontMetrics();
        for (int vCol = 0; vCol < 9; vCol++) {
            int logicX = viewFlipped ? (8 - vCol) : vCol;
            String s = Coord.xToStr(logicX);
            int sw = fm.stringWidth(s);
            int xPix = PADDING + vCol * CELL;
            g.drawString(s, xPix - sw / 2, PADDING - 6);
            g.drawString(s, xPix - sw / 2, PADDING + 9 * CELL + fm.getAscent() + 4);
        }
        for (int vRow = 0; vRow < 10; vRow++) {
            int logicY = viewFlipped ? vRow : (9 - vRow);
            String s = String.valueOf(logicY);
            int sw = fm.stringWidth(s);
            int yPix = PADDING + vRow * CELL;
            g.drawString(s, PADDING - sw - 6, yPix + fm.getAscent() / 2 - 1);
            g.drawString(s, PADDING + 8 * CELL + 8, yPix + fm.getAscent() / 2 - 1);
        }
    }

    private void paintHighlights(Graphics2D g) {
        if (lastMoveFrom != null) markCellFrame(g, lastMoveFrom, Theme.HIGHLIGHT_LAST);
        if (lastMoveTo != null)   markCellFrame(g, lastMoveTo,   Theme.HIGHLIGHT_LAST);
        if (selected == null) return;
        markCell(g, selected, Theme.HIGHLIGHT_SELECT);
        Point p = centerOf(selected);
        g.setColor(new Color(0xE0, 0x7B, 0x00, 0xE0));
        g.setStroke(new BasicStroke(2.0f));
        g.drawOval(p.x - PIECE_R - 3, p.y - PIECE_R - 3, (PIECE_R + 3) * 2, (PIECE_R + 3) * 2);
    }

    private void markCellFrame(Graphics2D g, Coord c, Color color) {
        Point p = centerOf(c);
        g.setColor(color);
        g.setStroke(new BasicStroke(2.0f));
        g.drawRect(p.x - CELL / 2 + 2, p.y - CELL / 2 + 2, CELL - 4, CELL - 4);
    }

    private void markCell(Graphics2D g, Coord c, Color color) {
        Point p = centerOf(c);
        g.setColor(color);
        g.fillRect(p.x - CELL / 2, p.y - CELL / 2, CELL, CELL);
    }

    private void paintPieces(Graphics2D g) {
        for (int y = 0; y < 10; y++) {
            for (int x = 0; x < 9; x++) {
                String key = Coord.xToStr(x) + y;
                var piece = pieceLookup.apply(key);
                if (piece.isEmpty()) continue;
                drawPiece(g, x, y, piece.get());
            }
        }
    }

    private void drawPiece(Graphics2D g, int x, int y, String v) {
        Point p = centerOf(x, y);
        int idx = v.indexOf(':');
        String colorStr = idx < 0 ? "" : v.substring(0, idx);
        String typeStr = idx < 0 ? "?" : v.substring(idx + 1);
        boolean red = "red".equalsIgnoreCase(colorStr);
        boolean hidden = "?".equals(typeStr) || typeStr.isEmpty();

        g.setColor(new Color(0, 0, 0, 60));
        g.fillOval(p.x - PIECE_R + 2, p.y - PIECE_R + 3, PIECE_R * 2, PIECE_R * 2);

        if (hidden) {
            GradientPaint gp = new GradientPaint(p.x - PIECE_R, p.y - PIECE_R, Theme.PIECE_BACK,
                    p.x + PIECE_R, p.y + PIECE_R, Theme.PIECE_BACK_DK);
            g.setPaint(gp);
            g.fillOval(p.x - PIECE_R, p.y - PIECE_R, PIECE_R * 2, PIECE_R * 2);
            g.setColor(Theme.PIECE_BACK_DK.darker());
            g.setStroke(new BasicStroke(1.6f));
            g.drawOval(p.x - PIECE_R, p.y - PIECE_R, PIECE_R * 2, PIECE_R * 2);
            g.setColor(new Color(0x4B, 0x32, 0x1B));
            g.setFont(Theme.FONT_PIECE_BACK);
            FontMetrics fm = g.getFontMetrics();
            String label = "揭";
            int sw = fm.stringWidth(label);
            g.drawString(label, p.x - sw / 2, p.y + fm.getAscent() / 2 - 2);
        } else {
            GradientPaint gp = new GradientPaint(p.x - PIECE_R, p.y - PIECE_R, Theme.PIECE_FACE,
                    p.x + PIECE_R, p.y + PIECE_R, Theme.PIECE_FACE_DK);
            g.setPaint(gp);
            g.fillOval(p.x - PIECE_R, p.y - PIECE_R, PIECE_R * 2, PIECE_R * 2);
            g.setColor(Theme.BOARD_LINE);
            g.setStroke(new BasicStroke(1.4f));
            g.drawOval(p.x - PIECE_R, p.y - PIECE_R, PIECE_R * 2, PIECE_R * 2);
            g.setColor(Theme.PIECE_FACE_DK);
            g.setStroke(new BasicStroke(0.6f));
            g.drawOval(p.x - PIECE_R + 3, p.y - PIECE_R + 3, (PIECE_R - 3) * 2, (PIECE_R - 3) * 2);

            g.setColor(red ? Theme.PIECE_RED : Theme.PIECE_BLACK);
            g.setFont(Theme.FONT_PIECE);
            FontMetrics fm = g.getFontMetrics();
            String label = chineseLabel(colorStr, typeStr);
            int sw = fm.stringWidth(label);
            g.drawString(label, p.x - sw / 2, p.y + fm.getAscent() / 2 - 2);
        }
    }

    private static String chineseLabel(String colorStr, String typeStr) {
        boolean red = "red".equalsIgnoreCase(colorStr);
        return switch (typeStr) {
            case "king"   -> red ? "帅" : "将";
            case "rook"   -> "车";
            case "knight" -> "马";
            case "cannon" -> "炮";
            case "pawn"   -> red ? "兵" : "卒";
            case "guard"  -> red ? "仕" : "士";
            case "bishop" -> red ? "相" : "象";
            default       -> "?";
        };
    }

    /** 逻辑 y (0..9) → 视觉行 (0=顶部，9=底部)。 */
    private int visualRow(int logicY) {
        return viewFlipped ? logicY : (9 - logicY);
    }

    private Point centerOf(Coord c) {
        return centerOf(c.x(), c.y());
    }

    private Point centerOf(int x, int y) {
        int dx = viewFlipped ? (8 - x) : x;
        int dy = visualRow(y);
        int px = PADDING + dx * CELL;
        int py = PADDING + dy * CELL;
        return new Point(px, py);
    }

    private void handleClick(MouseEvent e) {
        Coord c = cellAt(e.getPoint());
        if (c == null) return;
        onCellClicked.accept(c, e);
    }

    private void setCursorAt(MouseEvent e) {
        Coord c = cellAt(e.getPoint());
        setCursor(c == null ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private Coord cellAt(Point p) {
        int dx = Math.round((p.x - PADDING) / (float) CELL);
        int dy = Math.round((p.y - PADDING) / (float) CELL);
        if (dx < 0 || dx > 8 || dy < 0 || dy > 9) return null;
        int x = viewFlipped ? (8 - dx) : dx;
        int y = viewFlipped ? dy : (9 - dy);
        try {
            return new Coord(x, y);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
