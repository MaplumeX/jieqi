package com.jieqi.client.ui;

import com.jieqi.client.ClientSession;
import com.jieqi.domain.Color;
import com.jieqi.domain.Coord;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Swing 客户端 UI：登录注册 -> 匹配准备 -> 棋盘走子。
 *
 * 棋盘交互：点击己方棋子选中(高亮)，再点击目的地完成走子。
 */
public final class SwingClient extends JFrame {

    private static final long TIMER_INTERVAL_MS = 250L;

    private final ClientSession session;
    private final JLabel statusLabel = new JLabel(" ");
    private final JLabel turnLabel = new JLabel(" ");
    private final JLabel timerLabel = new JLabel(" ");
    private final JButton loginBtn = new JButton("登录/注册");
    private final JButton matchBtn = new JButton("开始匹配");
    private final JButton readyBtn = new JButton("准备");
    private final JButton resignBtn = new JButton("认输");
    private final JButton refreshBtn = new JButton("刷新棋盘");
    private final BoardPanel boardPanel;
    private final Timer swingTimer;
    private final PlayerCardPanel redCard;
    private final PlayerCardPanel blackCard;
    private JPanel sidePanel;

    private Coord selectedFrom = null;
    private Coord lastFrom = null;
    private Coord lastTo = null;

    public SwingClient(String host, int port) throws Exception {
        super("揭棋对弈 - " + host + ":" + port);
        applySystemLookAndFeel();
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(960, 820);
        setMinimumSize(new Dimension(840, 760));
        setLayout(new BorderLayout(0, 0));
        getContentPane().setBackground(Theme.BG_APP);

        this.session = new ClientSession(host, port, new ClientSession.Callback() {
            @Override public void onInfo(String msg) { SwingUtilities.invokeLater(() -> setStatus(msg, false)); }
            @Override public void onError(String msg) { SwingUtilities.invokeLater(() -> setStatus(msg, true)); }
            @Override public void onBoard() { SwingUtilities.invokeLater(SwingClient.this::refreshBoard); }
            @Override public void onGameState() {
                SwingUtilities.invokeLater(() -> {
                    // gameStart 后 myColor 才确定，此时调整侧栏顺序
                    reorderSidePanel();
                    refreshTurn();
                });
            }
            @Override public void onGameOver(String winner, String reason) {
                SwingUtilities.invokeLater(() -> {
                    setStatus("对局结束: winner=" + winner + " reason=" + reason, false);
                    tick();
                    JOptionPane.showMessageDialog(SwingClient.this,
                            "<html><div style='font:14px sans-serif'>对局结束<br>winner=<b>" + winner
                                    + "</b><br>reason=" + reason + "</div></html>",
                            "对局结束", JOptionPane.INFORMATION_MESSAGE);
                });
            }
        });

        redCard = new PlayerCardPanel(Color.RED);
        blackCard = new PlayerCardPanel(Color.BLACK);

        boardPanel = new BoardPanel(
                key -> session.pieceAt(key.substring(0, 1), Integer.parseInt(key.substring(1))),
                this::onCellClicked);

        add(buildTopBar(), BorderLayout.NORTH);
        add(buildCenter(), BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        loginBtn.addActionListener(e -> showLoginDialog());
        matchBtn.addActionListener(e -> session.startMatch());
        readyBtn.addActionListener(e -> session.ready());
        resignBtn.addActionListener(e -> {
            int r = JOptionPane.showConfirmDialog(this, "确认认输?", "认输",
                    JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (r == JOptionPane.YES_OPTION) session.resign();
        });
        refreshBtn.addActionListener(e -> refreshBoard());

        ActionListener tick = e -> tick();
        swingTimer = new Timer((int) TIMER_INTERVAL_MS, tick);
        swingTimer.start();

        session.connect();
        setStatus("已连接到服务器，请登录/注册", false);
    }

    private static void applySystemLookAndFeel() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    return;
                }
            }
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
    }

    private JComponent buildTopBar() {
        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(Theme.BG_TOP);
        top.setBorder(new EmptyBorder(10, 12, 10, 12));

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        btnRow.setOpaque(false);
        for (JButton b : new JButton[]{loginBtn, matchBtn, readyBtn, resignBtn, refreshBtn}) {
            styleButton(b);
            btnRow.add(b);
        }

        turnLabel.setFont(Theme.FONT_STATUS);
        turnLabel.setForeground(Theme.BOARD_LINE);
        turnLabel.setBorder(new EmptyBorder(0, 12, 0, 12));
        turnLabel.setOpaque(false);

        top.add(btnRow, BorderLayout.WEST);
        top.add(turnLabel, BorderLayout.EAST);
        return top;
    }

    private void styleButton(JButton b) {
        b.setFont(Theme.FONT_BTN);
        b.setBackground(Theme.BTN_BG);
        b.setForeground(Theme.BTN_FG);
        b.setFocusPainted(false);
        b.setBorderPainted(true);
        b.setOpaque(true);
        b.setBorder(new LineBorder(Theme.BOARD_LINE, 1));
        b.setPreferredSize(new Dimension(96, 32));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { b.setBackground(Theme.BTN_BG_ROLLOVER); }
            @Override public void mouseExited(MouseEvent e)  { b.setBackground(Theme.BTN_BG); }
        });
    }

    private JComponent buildCenter() {
        JPanel center = new JPanel(new BorderLayout(8, 0));
        center.setOpaque(false);
        center.setBorder(new EmptyBorder(16, 16, 8, 16));

        JPanel boardWrap = new JPanel(new GridBagLayout());
        boardWrap.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0; gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.fill = GridBagConstraints.NONE;
        boardWrap.add(boardPanel, gbc);

        // 侧边面板：上方是对手卡片，下方是自己卡片，中间是计时/对局信息
        sidePanel = new JPanel();
        sidePanel.setLayout(new BoxLayout(sidePanel, BoxLayout.Y_AXIS));
        sidePanel.setOpaque(false);
        sidePanel.setPreferredSize(new Dimension(220, 0));

        redCard.setAlignmentX(LEFT_ALIGNMENT);
        blackCard.setAlignmentX(LEFT_ALIGNMENT);
        timerLabel.setAlignmentX(LEFT_ALIGNMENT);
        timerLabel.setFont(Theme.FONT_TITLE);
        timerLabel.setForeground(Theme.BOARD_LINE);
        timerLabel.setBackground(Theme.BG_TOP);
        timerLabel.setOpaque(true);
        timerLabel.setBorder(new EmptyBorder(14, 14, 14, 14));

        reorderSidePanel();

        center.add(boardWrap, BorderLayout.CENTER);
        center.add(sidePanel, BorderLayout.EAST);
        return center;
    }

    /** 依据 session.myColor() 调整侧栏卡片上下顺序：自己永远在底部。 */
    private void reorderSidePanel() {
        sidePanel.removeAll();
        boolean flipped = (session.myColor() == Color.BLACK);
        JComponent topCard = flipped ? redCard : blackCard;
        JComponent bottomCard = flipped ? blackCard : redCard;
        sidePanel.add(topCard);
        sidePanel.add(Box.createVerticalStrut(8));
        sidePanel.add(timerLabel);
        sidePanel.add(Box.createVerticalStrut(8));
        sidePanel.add(bottomCard);
        sidePanel.revalidate();
        sidePanel.repaint();
    }

    private JComponent buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Theme.BG_STATUS);
        bar.setBorder(new EmptyBorder(8, 12, 8, 12));
        statusLabel.setFont(Theme.FONT_STATUS);
        statusLabel.setForeground(Theme.FG_STATUS);
        statusLabel.setOpaque(false);
        bar.add(statusLabel, BorderLayout.WEST);
        return bar;
    }

    private void setStatus(String msg, boolean error) {
        statusLabel.setText(msg == null || msg.isEmpty() ? " " : msg);
        statusLabel.setForeground(error ? Theme.FG_STATUS_ERROR : Theme.FG_STATUS);
    }

    private void showLoginDialog() {
        JDialog dlg = new JDialog(this, "登录或注册", true);
        dlg.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dlg.getContentPane().setBackground(Theme.BG_APP);

        JPanel content = new JPanel(new GridBagLayout());
        content.setBackground(Theme.BG_APP);
        content.setBorder(new EmptyBorder(16, 18, 8, 18));

        JTextField userId = new JTextField(14);
        JPasswordField password = new JPasswordField(14);
        JTextField nickname = new JTextField(14);

        userId.setFont(Theme.FONT_INPUT);
        password.setFont(Theme.FONT_INPUT);
        nickname.setFont(Theme.FONT_INPUT);
        userId.setPreferredSize(new Dimension(220, 28));
        password.setPreferredSize(new Dimension(220, 28));
        nickname.setPreferredSize(new Dimension(220, 28));

        String[] labels = {"userId:", "password:", "nickname(可选):"};
        JComponent[] inputs = {userId, password, nickname};

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        for (int i = 0; i < labels.length; i++) {
            JLabel l = new JLabel(labels[i], SwingConstants.RIGHT);
            l.setFont(Theme.FONT_LABEL);
            l.setForeground(Theme.BOARD_LINE);
            gbc.gridx = 0; gbc.gridy = i;
            gbc.weightx = 0.0;
            content.add(l, gbc);

            gbc.gridx = 1; gbc.gridy = i;
            gbc.weightx = 1.0;
            content.add(inputs[i], gbc);
        }

        JLabel hint = new JLabel("若填写 nickname 则先注册再登录");
        hint.setFont(Theme.FONT_LABEL);
        hint.setForeground(Theme.BOARD_LINE.darker());
        hint.setBorder(new EmptyBorder(6, 0, 0, 0));
        gbc.gridx = 0; gbc.gridy = labels.length; gbc.gridwidth = 2;
        gbc.weightx = 1.0;
        content.add(hint, gbc);

        JButton ok = new JButton("确定");
        JButton cancel = new JButton("取消");
        styleButton(ok);
        styleButton(cancel);
        ok.setPreferredSize(new Dimension(96, 32));
        cancel.setPreferredSize(new Dimension(96, 32));

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnRow.setOpaque(false);
        btnRow.setBorder(new EmptyBorder(0, 18, 14, 18));
        btnRow.add(cancel);
        btnRow.add(ok);

        dlg.setLayout(new BorderLayout());
        dlg.add(content, BorderLayout.CENTER);
        dlg.add(btnRow, BorderLayout.SOUTH);
        dlg.pack();
        dlg.setResizable(false);
        dlg.setLocationRelativeTo(this);

        cancel.addActionListener(e -> dlg.dispose());
        ok.addActionListener(e -> {
            String uid = userId.getText().trim();
            String pwd = new String(password.getPassword());
            String nick = nickname.getText().trim();
            if (uid.isEmpty() || pwd.isEmpty()) {
                JOptionPane.showMessageDialog(dlg, "userId 与 password 不能为空", "提示", JOptionPane.WARNING_MESSAGE);
                return;
            }
            dlg.dispose();
            if (!nick.isEmpty()) {
                session.register(uid, pwd, nick);
                new Thread(() -> {
                    try { Thread.sleep(300); } catch (InterruptedException ignored) {}
                    session.login(uid, pwd);
                }).start();
            } else {
                session.login(uid, pwd);
            }
        });
        dlg.getRootPane().setDefaultButton(ok);
        dlg.setVisible(true);
    }

    private void onCellClicked(Coord target, MouseEvent e) {
        var piece = session.pieceAt(target.xWire(), target.y());
        if (selectedFrom == null) {
            if (piece.isPresent() && isMine(piece.get())) {
                selectedFrom = target;
                setStatus("选中 " + selectedFrom + "，点击目的地走子", false);
                refreshBoard();
            } else {
                setStatus("未选中棋子", true);
            }
            return;
        }
        if (e.isShiftDown() && piece.isPresent() && isMine(piece.get())) {
            selectedFrom = target;
            setStatus("切换选中 " + selectedFrom, false);
            refreshBoard();
            return;
        }
        session.move(selectedFrom, target);
        lastFrom = selectedFrom;
        lastTo = target;
        setStatus("走子 " + selectedFrom + " -> " + target, false);
        selectedFrom = null;
        refreshBoard();
    }

    private boolean isMine(String v) {
        if (v == null) return false;
        int idx = v.indexOf(':');
        if (idx < 0) return false;
        String color = v.substring(0, idx);
        Color me = session.myColor();
        if (me == null) return false;
        return color.equalsIgnoreCase(me.wire());
    }

    private void refreshBoard() {
        boardPanel.updateState(selectedFrom, lastFrom, lastTo, session.myColor());
        refreshSideInfo();
    }

    private void refreshTurn() {
        Color me = session.myColor();
        Color turn = session.currentTurn();
        boolean over = session.gameOver();
        boolean myTurn = !over && me != null && me == turn;
        String meName = me == null ? "未入场" : (me == Color.RED ? "红方" : "黑方");
        String turnName = turn == null ? "-" : (turn == Color.RED ? "红方" : "黑方");
        String text = "<html><b style='color:#3a2a18'>我=" + meName + "</b>"
                + "&nbsp;&nbsp;轮到=<b style='color:" + (myTurn ? "#1a7f3a" : "#7a1a1a") + "'>"
                + turnName + "</b>"
                + (over ? "&nbsp;<span style='color:#7a1a1a'>(终局)</span>"
                        : (myTurn ? "&nbsp;<span style='color:#1a7f3a'>▸ 该你走子</span>" : ""))
                + "</html>";
        turnLabel.setText(text);
        refreshSideInfo();
    }

    private void refreshSideInfo() {
        redCard.updateFor(session);
        blackCard.updateFor(session);
    }

    private void tick() {
        if (!session.gameStarted()) {
            timerLabel.setText(" ");
            timerLabel.setBackground(Theme.BG_TOP);
            timerLabel.setForeground(Theme.BOARD_LINE);
            return;
        }
        if (session.gameOver()) {
            timerLabel.setText("<html><b>对局已结束</b></html>");
            timerLabel.setBackground(Theme.BG_TOP);
            timerLabel.setForeground(Theme.BOARD_LINE);
            return;
        }
        long remaining = session.stepRemainingMs();
        long total = session.stepDeadlineMs();
        long clamped = Math.max(0, remaining);
        long secs = clamped / 1000;
        long mm = secs / 60;
        long ss = secs % 60;
        String timeText = String.format("%02d:%02d", mm, ss);

        Color turn = session.currentTurn();
        Color me = session.myColor();
        boolean myTurn = turn != null && turn == me;
        String who = turn == null ? "-" : (turn == Color.RED ? "红方" : "黑方");

        double ratio = total > 0 ? (double) clamped / (double) total : 0.0;
        java.awt.Color bg;
        java.awt.Color fg;
        if (myTurn) {
            if (ratio > 0.5)        { bg = new java.awt.Color(0xE3, 0xF1, 0xE6); fg = new java.awt.Color(0x1A, 0x6B, 0x36); }
            else if (ratio > 0.25)  { bg = new java.awt.Color(0xFF, 0xF1, 0xCC); fg = new java.awt.Color(0x8A, 0x5A, 0x00); }
            else                    { bg = new java.awt.Color(0xFD, 0xD9, 0xD4); fg = new java.awt.Color(0x7A, 0x16, 0x10); }
        } else {
            bg = Theme.BG_TOP;
            fg = Theme.BOARD_LINE;
        }

        String prefix = myTurn ? "⏱ 你的回合" : ("⏱ " + who + " 思考中");
        timerLabel.setText("<html>" + prefix + "<br><span style='font-size:22px'><b>" + timeText + "</b></span>"
                + "&nbsp;<span style='color:#7a5a2a'>无吃子 " + session.halfMoveClock() + "/80</span></html>");
        timerLabel.setBackground(bg);
        timerLabel.setForeground(fg);
        timerLabel.setOpaque(true);

        redCard.refreshTimer(session);
        blackCard.refreshTimer(session);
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
