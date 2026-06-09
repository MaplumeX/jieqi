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
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

final class PlayerConnection {
    private static final ConcurrentMap<String, Account> ACCOUNTS = new ConcurrentHashMap<>();
    private static final ConcurrentMap<String, Boolean> ONLINE_USERS = new ConcurrentHashMap<>();

    final Socket socket;
    final BufferedReader in;
    private final BufferedWriter out;
    String userId = "guest-" + UUID.randomUUID().toString().substring(0, 8);
    String nickname = userId;
    boolean matching = true;
    boolean ready;
    Boolean wannaFirst;
    Color color;
    private String authenticatedUserId;

    PlayerConnection(Socket socket) throws IOException {
        this.socket = socket;
        this.in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        this.out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
    }

    boolean waitForMatchRequest() {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                Map<String, Object> message = Json.asObject(Json.parse(line));
                String type = MessageTypes.typeOf(message);
                if (MessageTypes.LOGIN.equalsIgnoreCase(type) || MessageTypes.REGISTER.equalsIgnoreCase(type)) {
                    if (!authenticate(message)) {
                        matching = false;
                        close();
                        return false;
                    }
                    continue;
                }
                if (MessageTypes.START_MATCH.equalsIgnoreCase(type)) {
                    send(Messages.roomInfo("等待另一位玩家连接"));
                    return true;
                }
                if (MessageTypes.CANCEL_MATCH.equalsIgnoreCase(type)) {
                    matching = false;
                    close();
                    return false;
                }
                if (MessageTypes.REQUEST_FIRST_HAND.equalsIgnoreCase(type)) {
                    wannaFirst = Boolean.TRUE.equals(message.get("wannaFirst"));
                    continue;
                }
                if (MessageTypes.READY.equalsIgnoreCase(type)) {
                    ready = true;
                    continue;
                }
                if (MessageTypes.PING.equalsIgnoreCase(type)) {
                    send(Messages.pong(message.getOrDefault("timestamp", System.currentTimeMillis())));
                    continue;
                }
                send(Messages.error(4001, "匹配前不支持的 messageType: " + type));
            }
        } catch (RuntimeException | IOException ex) {
            send(Messages.error(4001, "匹配前消息解析失败: " + ex.getMessage()));
        }
        matching = false;
        close();
        return false;
    }

    boolean authenticate(Map<String, Object> message) {
        AuthResult result = MessageTypes.REGISTER.equalsIgnoreCase(MessageTypes.typeOf(message))
                ? register(message)
                : login(message);
        send(Messages.loginResult(result.success, result.message, result.userId));
        return result.success;
    }

    private AuthResult register(Map<String, Object> message) {
        String requestedUserId = text(message.get("userId"));
        String password = text(message.get("password"));
        String requestedNickname = text(message.get("nickname"));
        if (requestedUserId.isBlank() || password.isBlank()) {
            return AuthResult.failure("注册失败: userId 和 password 不能为空", requestedUserId);
        }
        Account account = new Account(password, requestedNickname.isBlank() ? requestedUserId : requestedNickname);
        if (ACCOUNTS.putIfAbsent(requestedUserId, account) != null) {
            return AuthResult.failure("注册失败: 账号已存在", requestedUserId);
        }
        return markOnline(requestedUserId, account);
    }

    private AuthResult login(Map<String, Object> message) {
        String requestedUserId = text(message.get("userId"));
        String password = text(message.get("password"));
        if (requestedUserId.isBlank()) {
            return AuthResult.failure("登录失败: userId 不能为空", requestedUserId);
        }
        Account account = ACCOUNTS.computeIfAbsent(requestedUserId, ignored -> new Account(password, requestedUserId));
        if (!account.password.equals(password)) {
            return AuthResult.failure("登录失败: 账号或密码错误", requestedUserId);
        }
        return markOnline(requestedUserId, account);
    }

    private AuthResult markOnline(String requestedUserId, Account account) {
        if (requestedUserId.equals(authenticatedUserId)) {
            applyIdentity(requestedUserId, account.nickname);
            return AuthResult.success(requestedUserId);
        }
        if (ONLINE_USERS.putIfAbsent(requestedUserId, Boolean.TRUE) != null) {
            return AuthResult.failure("登录失败: 重复登录", requestedUserId);
        }
        if (authenticatedUserId != null) {
            ONLINE_USERS.remove(authenticatedUserId);
        }
        authenticatedUserId = requestedUserId;
        applyIdentity(requestedUserId, account.nickname);
        return AuthResult.success(requestedUserId);
    }

    private void applyIdentity(String requestedUserId, String requestedNickname) {
        userId = requestedUserId;
        nickname = requestedNickname == null || requestedNickname.isBlank() ? requestedUserId : requestedNickname;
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
        if (authenticatedUserId != null) {
            ONLINE_USERS.remove(authenticatedUserId);
            authenticatedUserId = null;
        }
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private record Account(String password, String nickname) {
    }

    private record AuthResult(boolean success, String message, String userId) {
        static AuthResult success(String userId) {
            return new AuthResult(true, "ok", userId);
        }

        static AuthResult failure(String message, String userId) {
            return new AuthResult(false, message, userId);
        }
    }
}
