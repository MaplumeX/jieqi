package com.jieqi.client.ui;

import com.jieqi.client.ClientSession;
import com.jieqi.domain.Color;
import com.jieqi.domain.Coord;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Swing 客户端 UI：登录注册 -> 匹配准备 -> 棋盘走子。
 *
 * 棋盘交互：点击己方棋子选中(高亮)，再点击目的地完成走子。
 */
public final class SwingClient extends JFrame {

    private final ClientSession session;
    private final JLabel statusLabel = new JLabel(" ");
    private final JLabel turnLabel = new JLabel(" ");
    private final JButton loginBtn = new JButton("登录/注册");
    private final JButton matchBtn = new JButton("开始匹配");
    private final JButton readyBtn = new JButton("准备");
    private final JButton resignBtn = new JButton("认输");
    private final JButton refreshBtn = new JButton("刷新棋盘");
    private final JButton[][] cells = new JButton[10][9];

    private Coord selectedFrom = null;

    public SwingClient(String host, int port) throws Exception {
        super("揭棋对弈 - " + host + ":" + port);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(720, 760);
        setLayout(new BorderLayout(8, 8));

        this.session = new ClientSession(host, port, new ClientSession.Callback() {
            @Override public void onInfo(String msg) { SwingUtilities.invokeLater(() -> statusLabel.setText(msg)); }
            @Override public void onError(String msg) { SwingUtilities.invokeLater(() -> statusLabel.setText("[ERR] " + msg)); }
            @Override public void onBoard() { SwingUtilities.invokeLater(SwingClient.this::refreshBoard); }
            @Override public void onGameState() { SwingUtilities.invokeLater(SwingClient.this::refreshTurn); }
            @Override public void onGameOver(String winner, String reason) {
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("对局结束: winner=" + winner + " reason=" + reason);
                    JOptionPane.showMessageDialog(SwingClient.this, "对局结束\nwinner=" + winner + "\nreason=" + reason);
                });
            }
        });

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(loginBtn);
        top.add(matchBtn);
        top.add(readyBtn);
        top.add(resignBtn);
        top.add(refreshBtn);
        top.add(turnLabel);
        add(top, BorderLayout.NORTH);

        // 棋盘：行 9 在上 0 在下；用 GridLayout 10 行 9 列
        JPanel boardPanel = new JPanel(new GridLayout(10, 9, 2, 2));
        boardPanel.setBorder(new EmptyBorder(8, 8, 8, 8));
        for (int y = 9; y >= 0; y--) {
            for (int x = 0; x < 9; x++) {
                JButton b = new JButton();
                b.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
                b.setPreferredSize(new Dimension(64, 64));
                final int fx = x, fy = y;
                b.addMouseListener(new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) { onCellClicked(fx, fy, e); }
                });
                cells[fy][fx] = b;
                boardPanel.add(b);
            }
        }
        add(boardPanel, BorderLayout.CENTER);

        add(statusLabel, BorderLayout.SOUTH);

        loginBtn.addActionListener(e -> showLoginDialog());
        matchBtn.addActionListener(e -> session.startMatch());
        readyBtn.addActionListener(e -> session.ready());
        resignBtn.addActionListener(e -> {
            int r = JOptionPane.showConfirmDialog(this, "确认认输?", "认输", JOptionPane.YES_NO_OPTION);
            if (r == JOptionPane.YES_OPTION) session.resign();
        });
        refreshBtn.addActionListener(e -> refreshBoard());

        session.connect();
        statusLabel.setText("已连接到服务器，请登录/注册");
    }

    private void showLoginDialog() {
        JPanel p = new JPanel(new GridLayout(4, 2));
        JTextField userId = new JTextField();
        JPasswordField password = new JPasswordField();
        JTextField nickname = new JTextField();
        Object[] msg = {"userId:", userId, "password:", password, "nickname(注册时使用):", nickname};
        int opt = JOptionPane.showConfirmDialog(this, msg, "登录或注册", JOptionPane.OK_CANCEL_OPTION);
        if (opt != JOptionPane.OK_OPTION) return;
        String uid = userId.getText().trim();
        String pwd = new String(password.getPassword());
        String nick = nickname.getText().trim();
        if (!nick.isEmpty()) {
            session.register(uid, pwd, nick);
            // 注册后稍候再尝试登录
            new Thread(() -> {
                try { Thread.sleep(300); } catch (InterruptedException ignored) {}
                session.login(uid, pwd);
            }).start();
        } else {
            session.login(uid, pwd);
        }
    }

    private void onCellClicked(int x, int y, MouseEvent e) {
        String key = Coord.xToStr(x) + y;
        var piece = session.pieceAt(Coord.xToStr(x), y);
        if (selectedFrom == null) {
            // 尝试选择己方棋子
            if (piece.isPresent() && isMine(piece.get())) {
                selectedFrom = new Coord(x, y);
                statusLabel.setText("选中 " + selectedFrom);
                refreshBoard();
            } else {
                statusLabel.setText("未选中棋子");
            }
        } else {
            // 尝试走到 (x, y)
            Coord to = new Coord(x, y);
            if (e.isShiftDown() && piece.isPresent() && isMine(piece.get())) {
                // 重新选择己方棋子
                selectedFrom = to;
                statusLabel.setText("选中 " + selectedFrom);
                refreshBoard();
                return;
            }
            session.move(selectedFrom, to);
            statusLabel.setText("走子 " + selectedFrom + " -> " + to);
            selectedFrom = null;
            refreshBoard();
        }
    }

    private boolean isMine(String v) {
        // v 形如 "red:rook" / "black:?"
        if (v == null) return false;
        int idx = v.indexOf(':');
        if (idx < 0) return false;
        String color = v.substring(0, idx);
        Color me = session.myColor();
        if (me == null) return false;
        return color.equalsIgnoreCase(me.wire());
    }

    private void refreshBoard() {
        for (int y = 0; y < 10; y++) {
            for (int x = 0; x < 9; x++) {
                JButton b = cells[y][x];
                if (b == null) continue;
                var piece = session.pieceAt(Coord.xToStr(x), y);
                String text = piece.isEmpty() ? "" : pieceDisplay(piece.get());
                b.setText(text);
                // 颜色提示
                if (piece.isPresent()) {
                    if (isMine(piece.get())) b.setBackground(new java.awt.Color(220, 240, 255));
                    else b.setBackground(new java.awt.Color(255, 235, 230));
                } else {
                    b.setBackground(null);
                }
                if (selectedFrom != null && selectedFrom.x() == x && selectedFrom.y() == y) {
                    b.setBackground(new java.awt.Color(255, 255, 180));
                }
                b.setOpaque(true);
            }
        }
        refreshTurn();
    }

    private String pieceDisplay(String v) {
        int idx = v.indexOf(':');
        if (idx < 0) return "?";
        String color = v.substring(0, idx);
        String type = v.substring(idx + 1);
        return switch (type) {
            case "king" -> color.equals("red") ? "帅" : "将";
            case "rook" -> "车";
            case "knight" -> "马";
            case "cannon" -> "炮";
            case "pawn" -> color.equals("red") ? "兵" : "卒";
            case "guard" -> color.equals("red") ? "仕" : "士";
            case "bishop" -> color.equals("red") ? "相" : "象";
            default -> "?";
        };
    }

    private void refreshTurn() {
        Color me = session.myColor();
        Color turn = session.currentTurn();
        turnLabel.setText("我=" + (me == null ? "-" : me.wire()) +
                " 轮到=" + (turn == null ? "-" : turn.wire()) +
                (session.gameOver() ? " (终局)" : ""));
    }

    public static void main(String[] args) throws Exception {
        String host = "localhost";
        int port = 8887;
        for (String a : args) {
            if (a.startsWith("--host=")) host = a.substring("--host=".length());
            else if (a.startsWith("--port=")) port = Integer.parseInt(a.substring("--port=".length()));
        }
        final String fhost = host;
        final int fport = port;
        SwingUtilities.invokeAndWait(() -> {
            try {
                SwingClient c = new SwingClient(fhost, fport);
                c.setVisible(true);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, "启动失败: " + e.getMessage());
                e.printStackTrace();
                System.exit(1);
            }
        });
    }
}
