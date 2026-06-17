package com.jieqi.room;

import com.jieqi.account.Account;

import java.util.Objects;

/**
 * 玩家会话。绑定 WebSocket 连接、账号与当前房间。
 * 该类是线程安全的最低需要：在 server 的事件循环线程内操作即可。
 */
public final class UserSession {

    private final String sessionId;
    private final WebSocketChannel channel;
    private volatile Account account;
    private volatile String currentRoomId;
    private volatile boolean ready;

    public UserSession(String sessionId, WebSocketChannel channel) {
        this.sessionId = Objects.requireNonNull(sessionId);
        this.channel = Objects.requireNonNull(channel);
    }

    public String sessionId() { return sessionId; }

    public WebSocketChannel channel() { return channel; }

    public Account account() { return account; }
    public void setAccount(Account account) { this.account = account; }

    public boolean isLoggedIn() { return account != null; }

    public String currentRoomId() { return currentRoomId; }
    public void setCurrentRoomId(String roomId) { this.currentRoomId = roomId; }

    public boolean isReady() { return ready; }
    public void setReady(boolean r) { this.ready = r; }

    public void send(String json) {
        channel.send(json);
    }

    public void close() {
        channel.close();
    }

    public String userId() {
        return account == null ? null : account.userId();
    }

    public String nickname() {
        return account == null ? null : account.nickname();
    }
}
