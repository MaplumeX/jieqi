package com.jieqi.gui;

import com.jieqi.client.ClientSession;
import com.jieqi.client.ClientGameState;
import com.jieqi.domain.Board;
import com.jieqi.domain.Color;
import com.jieqi.domain.Move;
import com.jieqi.domain.Piece;
import com.jieqi.domain.PieceType;
import com.jieqi.domain.Pos;
import com.jieqi.domain.ValidationResult;
import com.jieqi.protocol.Json;
import com.jieqi.protocol.MessageTypes;
import com.jieqi.rules.MoveValidator;
import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

public final class JieqiGuiClient implements ClientSession.Listener {
    private final JFrame frame = new JFrame("揭棋图形客户端");
    private final JTextField hostField;
    private final JTextField portField;
    private final JTextField userField;
    private final JPasswordField passwordField = new JPasswordField("", 10);
    private final JTextField nicknameField = new JTextField("", 10);
    private final JButton connectButton = new JButton("登录");
    private final JButton registerButton = new JButton("注册");
    private final JButton disconnectButton = new JButton("断开");
    private final JButton matchButton = new JButton("匹配");
    private final JButton cancelButton = new JButton("取消");
    private final JButton firstButton = new JButton("先手");
    private final JButton secondButton = new JButton("后手");
    private final JButton readyButton = new JButton("准备");
    private final JButton pingButton = new JButton("心跳");
    private final JButton resignButton = new JButton("认输");
    private final JLabel statusLabel = new JLabel("未连接");
    private final JTextArea logArea = new JTextArea(10, 32);
    private final ClientGameState gameState = new ClientGameState();
    private Pos selected;
    private final BoardPanel boardPanel = new BoardPanel(
            gameState::board,
            gameState::myColor,
            () -> selected,
            this::handleBoardClick
    );

    private volatile ClientSession session;
    private boolean authenticated;
    private boolean matched;
    private boolean started;

    public JieqiGuiClient(String host, int port, String userId) {
        this.hostField = new JTextField(host, 12);
        this.portField = new JTextField(String.valueOf(port), 5);
        this.userField = new JTextField(userId, 12);
        buildLayout();
    }

    public void show() {
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent event) {
                closeConnection();
            }
        });
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private void buildLayout() {
        JPanel top = new JPanel(new GridBagLayout());
        top.setBorder(BorderFactory.createEmptyBorder(10, 12, 8, 12));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 4, 0, 4);
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridy = 0;
        gbc.gridx = 0;
        top.add(new JLabel("主机"), gbc);
        gbc.gridx = 1;
        top.add(hostField, gbc);
        gbc.gridx = 2;
        top.add(new JLabel("端口"), gbc);
        gbc.gridx = 3;
        top.add(portField, gbc);
        gbc.gridx = 4;
        top.add(new JLabel("用户"), gbc);
        gbc.gridx = 5;
        top.add(userField, gbc);
        gbc.gridx = 6;
        top.add(new JLabel("密码"), gbc);
        gbc.gridx = 7;
        top.add(passwordField, gbc);
        gbc.gridx = 8;
        top.add(new JLabel("昵称"), gbc);
        gbc.gridx = 9;
        top.add(nicknameField, gbc);
        gbc.gridx = 10;
        top.add(connectButton, gbc);
        gbc.gridx = 11;
        top.add(registerButton, gbc);
        gbc.gridx = 12;
        top.add(disconnectButton, gbc);

        gbc.gridy = 1;
        gbc.gridx = 0;
        top.add(matchButton, gbc);
        gbc.gridx = 1;
        top.add(cancelButton, gbc);
        gbc.gridx = 2;
        top.add(firstButton, gbc);
        gbc.gridx = 3;
        top.add(secondButton, gbc);
        gbc.gridx = 4;
        top.add(readyButton, gbc);
        gbc.gridx = 5;
        top.add(pingButton, gbc);
        gbc.gridx = 6;
        top.add(resignButton, gbc);
        gbc.gridx = 7;
        gbc.gridwidth = 6;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        top.add(statusLabel, gbc);
        gbc.gridwidth = 1;

        logArea.setEditable(false);
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(BorderFactory.createTitledBorder("消息"));

        JPanel right = new JPanel(new BorderLayout(0, 8));
        right.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 12));
        right.add(logScroll, BorderLayout.CENTER);

        frame.setLayout(new BorderLayout(8, 0));
        frame.add(top, BorderLayout.NORTH);
        frame.add(boardPanel, BorderLayout.CENTER);
        frame.add(right, BorderLayout.EAST);

        updateControls();
        connectButton.addActionListener(event -> authenticate(false));
        registerButton.addActionListener(event -> authenticate(true));
        disconnectButton.addActionListener(event -> {
            closeConnection();
            appendLog("连接已断开");
        });
        matchButton.addActionListener(event -> sendStartMatch());
        cancelButton.addActionListener(event -> sendCancelMatch());
        firstButton.addActionListener(event -> sendFirstHand(true));
        secondButton.addActionListener(event -> sendFirstHand(false));
        readyButton.addActionListener(event -> sendReady());
        pingButton.addActionListener(event -> sendPing());
        resignButton.addActionListener(event -> sendResign());
    }

    private void authenticate(boolean register) {
        ClientSession current = session;
        if (current != null && current.running()) {
            closeConnection();
        }
        String host = hostField.getText().trim();
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException ex) {
            setStatus("端口格式错误");
            return;
        }
        String userId = userField.getText().trim();
        if (userId.isEmpty()) {
            setStatus("用户不能为空");
            return;
        }
        String password = new String(passwordField.getPassword());
        String nickname = nicknameField.getText().trim();
        if (register && password.isBlank()) {
            setStatus("注册需要密码");
            return;
        }

        connectButton.setEnabled(false);
        registerButton.setEnabled(false);
        setStatus("正在连接 " + host + ":" + port);
        new Thread(() -> openConnection(host, port, userId, password, nickname, register), "gui-connect").start();
    }

    private void openConnection(String host, int port, String userId, String password, String nickname, boolean register) {
        ClientSession newSession = new ClientSession(host, port, this);
        session = newSession;
        try {
            newSession.connect();
            if (register) {
                newSession.register(userId, password, nickname);
            } else {
                newSession.login(userId, password);
            }
        } catch (IOException ex) {
            session = null;
            SwingUtilities.invokeLater(() -> {
                resetSessionState();
                updateControls();
                setStatus("连接失败");
                appendLog("连接失败: " + ex.getMessage());
            });
        }
    }

    @Override
    public void onConnected(ClientSession connectedSession) {
        SwingUtilities.invokeLater(() -> {
            updateControls();
            setStatus("已连接，正在认证");
            appendLog("已连接服务器，正在认证。");
        });
    }

    @Override
    public void onMessage(Map<String, Object> message) {
        SwingUtilities.invokeLater(() -> handleServerMessage(message));
    }

    @Override
    public void onDisconnected(Exception error) {
        SwingUtilities.invokeLater(() -> {
            session = null;
            resetSessionState();
            updateControls();
            if (error != null) {
                appendLog("连接关闭: " + error.getMessage());
            }
        });
    }

    private void handleServerMessage(Map<String, Object> message) {
        String type = MessageTypes.typeOf(message);
        String captureText = captureText(message);
        gameState.applyServerMessage(message);
        if (MessageTypes.LOGIN_RESULT.equals(type)) {
            authenticated = Boolean.TRUE.equals(message.get("success"));
            updateControls();
            if (authenticated) {
                setStatus("登录成功，可开始匹配");
                appendLog("登录成功: " + message.getOrDefault("userId", userField.getText().trim()));
            } else {
                setStatus("登录失败");
                appendLog("登录失败: " + message.getOrDefault("message", "未知原因"));
                closeConnection();
            }
            return;
        }
        if (MessageTypes.MATCH_SUCCESS.equals(type)) {
            matched = true;
            updateControls();
            setStatus("匹配成功，可选择先后手并准备");
            appendLog("匹配成功。房间: " + message.get("roomId")
                    + "，对手: " + message.get("opponentId")
                    + "（" + message.getOrDefault("opponentNickname", "") + "）");
            return;
        }
        if (MessageTypes.ROOM_INFO.equals(type)) {
            if (message.containsKey("opponentReady")) {
                String text = Boolean.TRUE.equals(message.get("opponentReady")) ? "对手已准备" : "对手未准备";
                setStatus(text);
                appendLog(text);
            } else {
                setStatus(String.valueOf(message.getOrDefault("message", "等待匹配")));
                appendLog(String.valueOf(message.getOrDefault("message", "等待匹配")));
            }
            return;
        }
        if (MessageTypes.GAME_START.equals(type)) {
            selected = null;
            started = true;
            updateControls();
            boardPanel.repaint();
            setStatus("游戏开始，你执" + colorName(gameState.myColor()) + "，当前轮到" + colorName(gameState.turn()));
            appendLog("游戏开始。红方: " + message.get("redPlayerId") + "，黑方: " + message.get("blackPlayerId"));
            return;
        }
        if (MessageTypes.MOVE_RESULT.equals(type)) {
            if (Boolean.TRUE.equals(message.get("valid"))) {
                selected = null;
                boardPanel.repaint();
                setStatus("当前轮到" + colorName(gameState.turn()));
                appendLog("走子成功: " + moveText(message)
                        + (message.get("flipResult") == null ? "" : "，翻出 " + pieceName(message.get("flipResult")))
                        + captureText);
            } else {
                appendLog("非法着法: " + message.getOrDefault("message", "未知原因"));
            }
            return;
        }
        if (MessageTypes.TIMEOUT.equals(type)) {
            started = false;
            updateControls();
            setStatus("超时结束");
            appendLog("超时: " + Json.stringify(message));
            closeConnection();
            return;
        }
        if (MessageTypes.GAME_OVER.equals(type)) {
            selected = null;
            started = false;
            boardPanel.repaint();
            setStatus("对局结束: " + gameOverText(message));
            appendLog("对局结束: " + gameOverText(message));
            closeConnection();
            return;
        }
        if (MessageTypes.PONG.equals(type)) {
            appendLog("心跳回复: " + message.get("timestamp"));
            return;
        }
        if (MessageTypes.ERROR.equals(type)) {
            appendLog("服务器错误: " + message.getOrDefault("message", Json.stringify(message)));
            return;
        }
        appendLog(Json.stringify(message));
    }

    private String moveText(Map<String, Object> message) {
        Object value = message.get("move");
        if (!(value instanceof Map<?, ?> map)) {
            return Json.stringify(value);
        }
        Object source = map.get("source");
        Object destination = map.get("destination");
        if (source == null) {
            source = String.valueOf(map.get("fromX")) + map.get("fromY");
        }
        if (destination == null) {
            destination = String.valueOf(map.get("toX")) + map.get("toY");
        }
        return source + " -> " + destination;
    }

    private String gameOverText(Map<String, Object> message) {
        String winner = String.valueOf(message.getOrDefault("winner", ""));
        String reason = String.valueOf(message.getOrDefault("reason", ""));
        if ("draw".equalsIgnoreCase(winner)) {
            return "和棋（" + reason + "）";
        }
        return colorName(Color.fromWire(winner)) + "胜（" + reason + "）";
    }

    private String captureText(Map<String, Object> message) {
        if (!MessageTypes.MOVE_RESULT.equals(MessageTypes.typeOf(message))
                || !Boolean.TRUE.equals(message.get("valid"))) {
            return "";
        }
        if (message.get("captured") != null) {
            return "，吃掉 " + pieceName(message.get("captured"));
        }
        Board current = gameState.board();
        if (current == null || message.get("move") == null) {
            return "";
        }
        Move move;
        try {
            move = Move.fromMessage(Json.asObject(message.get("move")));
        } catch (RuntimeException ex) {
            return "";
        }
        if (!move.isFlipOnly() && current.get(move.destination) != null) {
            return "，吃掉暗子（未知）";
        }
        return "";
    }

    private void handleBoardClick(Pos pos) {
        Board current = gameState.board();
        Color myColor = gameState.myColor();
        if (current == null || myColor == null) {
            appendLog("棋局尚未开始。");
            return;
        }
        if (!gameState.myTurn()) {
            appendLog("还没轮到你走棋。");
            return;
        }
        Piece clicked = current.get(pos);
        if (selected == null) {
            if (clicked == null) {
                return;
            }
            if (clicked.color != myColor) {
                appendLog("不能选择对方棋子。");
                return;
            }
            selected = pos;
            boardPanel.repaint();
            setStatus("已选择 " + pos.wire() + "，再次点击暗子翻开，或点击目标移动");
            return;
        }

        Piece selectedPiece = current.get(selected);
        if (selectedPiece == null || selectedPiece.color != myColor) {
            selected = null;
            boardPanel.repaint();
            return;
        }
        boolean flip = selected.equals(pos);
        Move move = new Move(selected, pos, flip, System.currentTimeMillis());
        ValidationResult result = MoveValidator.validate(current, myColor, move);
        if (!result.valid()) {
            if (clicked != null && clicked.color == myColor) {
                selected = pos;
                setStatus("已选择 " + pos.wire());
            }
            boardPanel.repaint();
            appendLog("本地校验失败: " + result.reason());
            return;
        }
        sendMove(move, flip);
    }

    private void sendMove(Move move, boolean flip) {
        ClientSession current = session;
        if (current == null) {
            appendLog("尚未连接");
            return;
        }
        try {
            current.sendMove(move, flip);
            setStatus("已发送，等待服务器确认");
        } catch (IOException ex) {
            appendLog("发送失败: " + ex.getMessage());
        }
    }

    private void sendStartMatch() {
        ClientSession current = session;
        if (current == null || !authenticated) {
            appendLog("请先登录");
            return;
        }
        try {
            current.startMatch();
            setStatus("已请求匹配");
        } catch (IOException ex) {
            appendLog("请求匹配失败: " + ex.getMessage());
        }
    }

    private void sendCancelMatch() {
        ClientSession current = session;
        if (current == null) {
            appendLog("尚未连接");
            return;
        }
        try {
            current.cancelMatch();
            matched = false;
            updateControls();
            setStatus("已取消匹配");
        } catch (IOException ex) {
            appendLog("取消匹配失败: " + ex.getMessage());
        }
    }

    private void sendFirstHand(boolean wannaFirst) {
        ClientSession current = session;
        if (current == null || !matched || started) {
            appendLog("匹配成功且开局前才能选择先后手");
            return;
        }
        try {
            current.requestFirstHand(wannaFirst);
            setStatus(wannaFirst ? "已请求先手" : "已请求后手");
        } catch (IOException ex) {
            appendLog("发送先后手请求失败: " + ex.getMessage());
        }
    }

    private void sendReady() {
        ClientSession current = session;
        if (current == null || !matched || started) {
            appendLog("匹配成功且开局前才能准备");
            return;
        }
        try {
            current.ready();
            setStatus("已准备");
        } catch (IOException ex) {
            appendLog("发送准备失败: " + ex.getMessage());
        }
    }

    private void sendPing() {
        ClientSession current = session;
        if (current == null) {
            appendLog("尚未连接");
            return;
        }
        try {
            current.ping();
        } catch (IOException ex) {
            appendLog("发送心跳失败: " + ex.getMessage());
        }
    }

    private void sendResign() {
        ClientSession current = session;
        if (current == null) {
            appendLog("尚未连接");
            return;
        }
        try {
            current.resign();
        } catch (IOException ex) {
            appendLog("发送认输失败: " + ex.getMessage());
        }
    }

    private void closeConnection() {
        ClientSession current = session;
        session = null;
        if (current != null) {
            current.close();
        }
        resetSessionState();
        updateControls();
    }

    private void resetSessionState() {
        authenticated = false;
        matched = false;
        started = false;
        selected = null;
        gameState.reset();
        boardPanel.repaint();
    }

    private void updateControls() {
        boolean connected = session != null && session.running();
        connectButton.setEnabled(!connected);
        registerButton.setEnabled(!connected);
        disconnectButton.setEnabled(connected);
        matchButton.setEnabled(connected && authenticated && !matched && !started);
        cancelButton.setEnabled(connected && matched && !started);
        firstButton.setEnabled(connected && matched && !started);
        secondButton.setEnabled(connected && matched && !started);
        readyButton.setEnabled(connected && matched && !started);
        pingButton.setEnabled(connected);
        resignButton.setEnabled(connected && started);
        hostField.setEnabled(!connected);
        portField.setEnabled(!connected);
        userField.setEnabled(!connected);
        passwordField.setEnabled(!connected);
        nicknameField.setEnabled(!connected);
    }

    private void setStatus(String text) {
        statusLabel.setText(text);
    }

    private void appendLog(String text) {
        logArea.append(text + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    private static String colorName(Color color) {
        return color == Color.RED ? "红方" : "黑方";
    }

    private static String pieceName(Object value) {
        try {
            return PieceType.fromWire(value).cn;
        } catch (RuntimeException ex) {
            return String.valueOf(value);
        }
    }
}
