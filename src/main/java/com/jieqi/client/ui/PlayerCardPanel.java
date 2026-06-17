package com.jieqi.client.ui;

import com.jieqi.client.ClientSession;
import com.jieqi.domain.Color;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;

/**
 * 玩家侧栏卡片：左侧色块标识阵营，右侧昵称/状态/计时。
 */
final class PlayerCardPanel extends JPanel {

    private final Color color;
    private final JLabel colorTag = new JLabel();
    private final JLabel nicknameLabel = new JLabel(" ");
    private final JLabel readyLabel = new JLabel(" ");
    private final JLabel clockLabel = new JLabel(" ");

    PlayerCardPanel(Color color) {
        this.color = color;
        setLayout(new BorderLayout(8, 4));
        setBackground(Theme.BG_TOP);
        setBorder(new EmptyBorder(10, 10, 10, 10));
        setOpaque(true);

        colorTag.setOpaque(true);
        colorTag.setBorder(new EmptyBorder(8, 8, 8, 8));
        colorTag.setText(color == Color.RED ? "红" : "黑");
        colorTag.setFont(Theme.FONT_PIECE);
        colorTag.setForeground(java.awt.Color.WHITE);
        colorTag.setHorizontalAlignment(SwingConstants.CENTER);
        colorTag.setVerticalAlignment(SwingConstants.CENTER);
        colorTag.setPreferredSize(new Dimension(38, 36));

        JPanel right = new JPanel();
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        right.setOpaque(false);

        nicknameLabel.setFont(Theme.FONT_BTN);
        nicknameLabel.setForeground(Theme.BOARD_LINE);
        nicknameLabel.setAlignmentX(LEFT_ALIGNMENT);

        readyLabel.setFont(Theme.FONT_LABEL);
        readyLabel.setForeground(Theme.BOARD_LINE.darker());
        readyLabel.setAlignmentX(LEFT_ALIGNMENT);

        clockLabel.setFont(Theme.FONT_STATUS);
        clockLabel.setForeground(Theme.BOARD_LINE);
        clockLabel.setAlignmentX(LEFT_ALIGNMENT);

        right.add(nicknameLabel);
        right.add(readyLabel);
        right.add(clockLabel);

        add(colorTag, BorderLayout.WEST);
        add(right, BorderLayout.CENTER);
    }

    void updateFor(ClientSession session) {
        Color me = session.myColor();
        boolean isMe = me == color;
        // 当前回合色
        Color turn = session.currentTurn();
        boolean isTurn = turn == color && !session.gameOver();

        // 卡片底色：区分对手 vs 自己，并标出当前走子方
        if (isTurn) {
            setBackground(new java.awt.Color(0xFF, 0xF4, 0xC2));
            setBorder(new LineBorder(new java.awt.Color(0xE0, 0x7B, 0x00), 2));
        } else {
            setBackground(Theme.BG_TOP);
            setBorder(new EmptyBorder(12, 12, 12, 12));
        }

        colorTag.setBackground(color == Color.RED ? Theme.PIECE_RED : Theme.PIECE_BLACK);
        colorTag.setForeground(java.awt.Color.WHITE);
        String nick = color == Color.RED ? session.redNickname() : session.blackNickname();
        if (nick == null || nick.isEmpty()) {
            nick = color == Color.RED ? "红方(待入场)" : "黑方(待入场)";
        }
        if (isMe) nick += "（你）";
        nicknameLabel.setText(nick);

        String ready;
        if (session.gameOver()) {
            ready = "对局已结束";
        } else if (!session.gameStarted()) {
            if (session.roomId() == null)     ready = "未匹配";
            else                              ready = "等待准备";
        } else {
            ready = "对局中";
        }
        readyLabel.setText(ready);
    }

    void refreshTimer(ClientSession session) {
        if (!session.gameStarted()) {
            clockLabel.setText(" ");
            return;
        }
        Color turn = session.currentTurn();
        if (turn != color || session.gameOver()) {
            clockLabel.setText("—");
            return;
        }
        long remaining = Math.max(0, session.stepRemainingMs());
        long secs = remaining / 1000;
        String text = String.format("剩 %02d:%02d", secs / 60, secs % 60);
        clockLabel.setText(text);
        clockLabel.setForeground(turn == session.myColor() ? Theme.PIECE_RED : Theme.PIECE_BLACK);
    }
}
