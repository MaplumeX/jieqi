package com.jieqi.server;

import com.jieqi.domain.Color;
import com.jieqi.protocol.Json;
import com.jieqi.protocol.MessageTypes;
import com.jieqi.protocol.Messages;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

final class PlayerConnection {
    final Socket socket;
    final BufferedReader in;
    private final BufferedWriter out;
    String userId = "guest-" + UUID.randomUUID().toString().substring(0, 8);
    Color color;

    PlayerConnection(Socket socket) throws IOException {
        this.socket = socket;
        this.in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        this.out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
    }

    void readInitialIdentity() {
        try {
            socket.setSoTimeout(2_000);
            String line = in.readLine();
            if (line == null) {
                return;
            }
            Map<String, Object> message = Json.asObject(Json.parse(line));
            String type = MessageTypes.typeOf(message);
            if (MessageTypes.LOGIN.equalsIgnoreCase(type) || MessageTypes.REGISTER.equalsIgnoreCase(type)) {
                Object id = message.get("userId");
                if (id != null && !String.valueOf(id).isBlank()) {
                    userId = String.valueOf(id);
                }
                send(Messages.loginResult(userId));
            }
        } catch (SocketTimeoutException ignored) {
            // 兼容不先登录、直接等待匹配的简易客户端。
        } catch (RuntimeException | IOException ex) {
            send(Messages.error(400, "首条消息解析失败: " + ex.getMessage()));
        } finally {
            try {
                socket.setSoTimeout(0);
            } catch (IOException ignored) {
            }
        }
    }

    synchronized void send(Map<String, Object> message) {
        try {
            out.write(Json.stringify(message));
            out.write('\n');
            out.flush();
        } catch (IOException ex) {
            System.err.println("发送失败: " + ex.getMessage());
        }
    }

    void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }
}
