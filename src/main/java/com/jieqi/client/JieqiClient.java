package com.jieqi.client;

import com.jieqi.domain.Move;
import com.jieqi.domain.Pos;
import com.jieqi.domain.ValidationResult;
import com.jieqi.protocol.Json;
import com.jieqi.protocol.MessageTypes;
import com.jieqi.protocol.Messages;
import com.jieqi.rules.MoveValidator;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.Scanner;

public final class JieqiClient implements ClientSession.Listener {
    private final String host;
    private final int port;
    private final String userId;
    private final String password;
    private final ClientGameState gameState = new ClientGameState();
    private volatile boolean running = true;
    private volatile ClientSession session;

    public JieqiClient(String host, int port, String userId, String password) {
        this.host = host;
        this.port = port;
        this.userId = userId;
        this.password = password;
    }

    public void start() throws IOException {
        ClientSession clientSession = new ClientSession(host, port, this);
        session = clientSession;
        try (clientSession; Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
            clientSession.connect();
            clientSession.login(userId, password);
            printClientHelp();
            while (running && scanner.hasNextLine()) {
                String line = scanner.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }
                if ("quit".equalsIgnoreCase(line)) {
                    running = false;
                    clientSession.close();
                    break;
                }
                Map<String, Object> message = commandToMessage(line);
                if (message == null) {
                    continue;
                }
                clientSession.send(message);
            }
        }
    }

    @Override
    public void onConnected(ClientSession session) {
        System.out.println("已连接服务器，等待匹配。");
    }

    @Override
    public void onMessage(Map<String, Object> message) {
        handleServerMessage(message);
    }

    @Override
    public void onDisconnected(Exception error) {
        if (running && error != null) {
            System.out.println("连接关闭: " + error.getMessage());
        }
        running = false;
    }

    private void handleServerMessage(Map<String, Object> message) {
        String type = MessageTypes.typeOf(message);
        String captureText = captureText(message);
        gameState.applyServerMessage(message);
        if (MessageTypes.GAME_START.equals(type)) {
            System.out.println("游戏开始，你执 " + ("red".equals(String.valueOf(message.get("yourColor"))) ? "红" : "黑")
                    + "，当前轮到 " + gameState.turn().wire());
            System.out.println("红方: " + message.get("redPlayerId") + "，黑方: " + message.get("blackPlayerId"));
            System.out.println(gameState.board().render());
            return;
        }
        if (MessageTypes.MATCH_SUCCESS.equals(type)) {
            System.out.println("匹配成功，房间 " + message.get("roomId")
                    + "，对手 " + message.get("opponentId")
                    + "（" + message.getOrDefault("opponentNickname", "") + "）");
            System.out.println("可输入 first/second 选择先后手，ready 准备。");
            return;
        }
        if (MessageTypes.LOGIN_RESULT.equals(type)) {
            if (Boolean.TRUE.equals(message.get("success"))) {
                System.out.println("登录成功: " + message.get("userId") + "。输入 match 开始匹配。");
            } else {
                System.out.println("登录失败: " + message.getOrDefault("message", "未知原因"));
            }
            return;
        }
        if (MessageTypes.PONG.equals(type)) {
            System.out.println("心跳回复: " + message.get("timestamp"));
            return;
        }
        if (MessageTypes.ROOM_INFO.equals(type)) {
            if (message.containsKey("opponentReady")) {
                System.out.println(Boolean.TRUE.equals(message.get("opponentReady")) ? "对手已准备" : "对手未准备");
            } else {
                System.out.println(message.getOrDefault("message", Json.stringify(message)));
            }
            return;
        }
        if (MessageTypes.MOVE_RESULT.equals(type)) {
            if (Boolean.TRUE.equals(message.get("valid"))) {
                System.out.println("走子成功: " + Json.stringify(message.get("move"))
                        + (message.get("flipResult") == null ? "" : " 翻出 " + message.get("flipResult"))
                        + captureText);
                if (gameState.board() != null) {
                    System.out.println(gameState.board().render());
                }
            } else {
                System.out.println("非法着法: " + message.getOrDefault("message", "未知原因"));
            }
            return;
        }
        if (MessageTypes.GAME_OVER.equals(type) || MessageTypes.TIMEOUT.equals(type)) {
            System.out.println(Json.stringify(message));
            running = false;
            return;
        }
        System.out.println(Json.stringify(message));
    }

    private String captureText(Map<String, Object> message) {
        if (!MessageTypes.MOVE_RESULT.equals(MessageTypes.typeOf(message))
                || !Boolean.TRUE.equals(message.get("valid"))) {
            return "";
        }
        if (message.get("captured") != null) {
            return " 吃掉 " + message.get("captured");
        }
        if (gameState.board() == null || message.get("move") == null) {
            return "";
        }
        Move move;
        try {
            move = Move.fromMessage(Json.asObject(message.get("move")));
        } catch (RuntimeException ex) {
            return "";
        }
        if (!move.isFlipOnly() && gameState.board().get(move.destination) != null) {
            return " 吃掉暗子（未知）";
        }
        return "";
    }

    private Map<String, Object> commandToMessage(String line) {
        String[] parts = line.split("\\s+");
        if ("resign".equalsIgnoreCase(parts[0])) {
            return Messages.resign();
        }
        if ("login".equalsIgnoreCase(parts[0]) && parts.length >= 2) {
            return Messages.login(parts[1], parts.length >= 3 ? parts[2] : "");
        }
        if ("register".equalsIgnoreCase(parts[0]) && parts.length >= 3) {
            return Messages.register(parts[1], parts[2], parts.length >= 4 ? parts[3] : parts[1]);
        }
        if ("match".equalsIgnoreCase(parts[0])) {
            return Messages.startMatch();
        }
        if ("ready".equalsIgnoreCase(parts[0])) {
            return Messages.ready();
        }
        if ("cancel".equalsIgnoreCase(parts[0])) {
            return Messages.cancelMatch();
        }
        if ("first".equalsIgnoreCase(parts[0])) {
            return Messages.requestFirstHand(true);
        }
        if ("second".equalsIgnoreCase(parts[0])) {
            return Messages.requestFirstHand(false);
        }
        if ("ping".equalsIgnoreCase(parts[0])) {
            return Messages.ping(System.currentTimeMillis());
        }
        if ("raw".equalsIgnoreCase(parts[0]) && line.length() > 4) {
            return Json.asObject(Json.parse(line.substring(4).trim()));
        }
        if ("move".equalsIgnoreCase(parts[0]) && parts.length == 3) {
            return buildMove(parts[1], parts[2], false);
        }
        if ("flip".equalsIgnoreCase(parts[0]) && parts.length == 2) {
            return buildMove(parts[1], parts[1], true);
        }
        if ("board".equalsIgnoreCase(parts[0])) {
            System.out.println(gameState.board() == null ? "棋局尚未开始" : gameState.board().render());
            return null;
        }
        System.out.println("未知命令。可用: login user [pass] / register user pass [nick] / match / first / second / ready / cancel / move b2 b3 / flip b2 / ping / resign / board / quit / raw {json}");
        return null;
    }

    private Map<String, Object> buildMove(String sourceText, String destinationText, boolean flip) {
        Optional<Pos> source = Pos.parse(sourceText);
        Optional<Pos> destination = Pos.parse(destinationText);
        if (source.isEmpty() || destination.isEmpty()) {
            System.out.println("坐标格式错误，例如 b2");
            return null;
        }
        if (gameState.started()) {
            Move move = new Move(source.get(), destination.get(), flip, System.currentTimeMillis());
            ValidationResult result = MoveValidator.validate(gameState.board(), gameState.myColor(), move);
            if (!gameState.myTurn()) {
                System.out.println("还没轮到你走棋");
                return null;
            }
            if (!result.valid()) {
                System.out.println("本地校验失败: " + result.reason());
                return null;
            }
        }
        return Messages.move(new Move(source.get(), destination.get(), flip, System.currentTimeMillis()), flip);
    }

    private static void printClientHelp() {
        System.out.println("命令: match | first | second | ready | cancel | move b2 b3 | flip b2 | ping | resign | board | quit");
    }
}
