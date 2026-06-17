package com.jieqi;

import com.fasterxml.jackson.databind.JsonNode;
import com.jieqi.client.JieqiClient;
import com.jieqi.protocol.Json;
import com.jieqi.protocol.MessageType;
import com.jieqi.protocol.messages.ServerMessage;
import org.java_websocket.handshake.ServerHandshake;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * 单线程冒烟测试：启动服务器，模拟两个客户端走完整流程。
 *   register -> login -> startMatch -> ready -> 走子 -> 终局
 */
public class SmokeTest {

    private static final int PORT = 18887;

    @Test
    public void runSmoke() throws Exception {
        // 启动服务器
        com.jieqi.server.JieqiWebSocketServer server = new com.jieqi.server.JieqiWebSocketServer(PORT);
        server.start();
        Thread.sleep(500);

        try {
            Client cli1 = new Client(" tester1", "tester1", "pw1", "Alice");
            Client cli2 = new Client(" tester2", "tester2", "pw2", "Bob");
            cli1.connect();
            cli2.connect();

            // 注册
            cli1.register();
            cli2.register();
            // 登录
            cli1.login();
            cli2.login();

            // 匹配
            cli1.send(ServerMessage.of(MessageType.START_MATCH));
            cli2.send(ServerMessage.of(MessageType.START_MATCH));
            // 两边都应该收到 matchSuccess
            assertReceived(cli1.recv(MessageType.MATCH_SUCCESS), "cli1 收到 matchSuccess");
            assertReceived(cli2.recv(MessageType.MATCH_SUCCESS), "cli2 收到 matchSuccess");

            // 准备
            cli1.send(ServerMessage.of(MessageType.READY));
            cli2.send(ServerMessage.of(MessageType.READY));
            // 双方收到 gameStart
            JsonNode gs1 = cli1.recv(MessageType.GAME_START);
            JsonNode gs2 = cli2.recv(MessageType.GAME_START);
            assertReceived(gs1, "cli1 收到 gameStart");
            assertReceived(gs2, "cli2 收到 gameStart");
            System.out.println("gameStart yourColor cli1=" + gs1.path("yourColor").asText() + " cli2=" + gs2.path("yourColor").asText());

            // 红方先走 e2e4 ? 揭棋红方暗子 e0 处是帅（明子），所以走个炮：b2e2
            // b2 是红方炮位（暗子），按虚拟身份（炮）移动 e2 -> 验证合法、翻明
            // cli1 先确认自己的颜色
            String color1 = gs1.path("yourColor").asText();
            Client red = color1.equals("red") ? cli1 : cli2;
            Client black = color1.equals("red") ? cli2 : cli1;

            sendMove(red, "b", 2, "e", 2); // 红方走炮
            expectValid(red);
            expectValid(black);

            // 黑方将位置 e9 是明子，不会动。
            // 让黑方走 i9i7（暗车按虚拟身份移动，应合法翻明）
            sendMove(black, "i", 9, "i", 7);
            expectValid(red);
            expectValid(black);

            // 红方认输
            red.send(ServerMessage.of(MessageType.RESIGN));
            JsonNode go1 = red.recv(MessageType.GAME_OVER);
            JsonNode go2 = black.recv(MessageType.GAME_OVER);
            assertReceived(go1, "red 收到 gameOver");
            assertReceived(go2, "black 收到 gameOver");
            System.out.println("gameOver winner=" + go1.path("winner").asText() + " reason=" + go1.path("reason").asText());

            cli1.close();
            cli2.close();
            System.out.println("SMOKE TEST PASSED");
        } finally {
            server.shutdown();
        }
    }

    static void sendMove(Client c, String fx, int fy, String tx, int ty) {
        Map<String, Object> m = ServerMessage.of(MessageType.MOVE);
        m.put("fromX", fx);
        m.put("fromY", fy);
        m.put("toX", tx);
        m.put("toY", ty);
        m.put("isFlip", false);
        c.sendRaw(Json.toCompactJson(m));
    }

    static void expectValid(Client c) throws InterruptedException {
        JsonNode mr = c.recv(MessageType.MOVE_RESULT);
        if (!mr.path("valid").asBoolean(false)) {
            throw new AssertionError(c.name + " 期望 valid=true 但收到: " + mr);
        }
    }

    static void assertReceived(JsonNode n, String desc) {
        if (n == null) throw new AssertionError("超时或缺失: " + desc);
    }

    static class Client {
        final String name;
        final String userId;
        final String password;
        final String nickname;
        final JieqiClient client;
        final BlockingQueue<JsonNode> queue = new LinkedBlockingQueue<>();

        Client(String name, String userId, String password, String nickname) throws Exception {
            this.name = name;
            this.userId = userId;
            this.password = password;
            this.nickname = nickname;
            this.client = new JieqiClient(new URI("ws://localhost:" + PORT));
            client.addListener(new JieqiClient.Listener() {
                @Override public void onOpen() {}
                @Override public void onClose(int code, String reason) {}
                @Override public void onError(Exception ex) { ex.printStackTrace(); }
                @Override public void onMessage(JsonNode msg) { queue.add(msg); }
            });
        }

        void connect() throws Exception {
            if (!client.connectBlocking()) throw new RuntimeException("connectBlocking failed");
        }

        void close() { client.close(); }

        void send(Map<String, Object> m) { sendRaw(Json.toCompactJson(m)); }
        void sendRaw(String json) { client.send(json); }

        void register() {
            Map<String, Object> m = ServerMessage.of(MessageType.REGISTER);
            m.put("userId", userId);
            m.put("password", password);
            m.put("nickname", nickname);
            send(m);
            // 等待 loginResult 回执（任意一条即可）
            try { recv(MessageType.LOGIN_RESULT); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }

        void login() {
            Map<String, Object> m = ServerMessage.of(MessageType.LOGIN);
            m.put("userId", userId);
            m.put("password", password);
            send(m);
            JsonNode r;
            try { r = recv(MessageType.LOGIN_RESULT); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return; }
            if (!r.path("success").asBoolean(false)) {
                throw new AssertionError(name + " 登录失败: " + r);
            }
        }

        JsonNode recv(MessageType type) throws InterruptedException {
            long deadline = System.currentTimeMillis() + 5000;
            while (System.currentTimeMillis() < deadline) {
                JsonNode n = queue.poll(100, TimeUnit.MILLISECONDS);
                if (n == null) continue;
                if (type.wire().equalsIgnoreCase(n.path("messageType").asText())) return n;
                // 其他消息先放回（简化：丢弃）
                System.out.println(name + " skip " + n.path("messageType").asText());
            }
            return null;
        }
    }
}
