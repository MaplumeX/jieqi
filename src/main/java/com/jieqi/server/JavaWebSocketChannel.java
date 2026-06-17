package com.jieqi.server;

import com.jieqi.room.WebSocketChannel;
import org.java_websocket.WebSocket;
import org.java_websocket.framing.CloseFrame;

import java.nio.charset.StandardCharsets;

/**
 * 适配 Java-WebSocket 库的 WebSocketChannel 实现。
 */
public final class JavaWebSocketChannel implements WebSocketChannel {

    private final WebSocket conn;

    public JavaWebSocketChannel(WebSocket conn) {
        this.conn = conn;
    }

    @Override
    public void send(String json) {
        if (conn == null || !conn.isOpen()) return;
        conn.send(json.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void close() {
        if (conn != null && conn.isOpen()) {
            conn.close(CloseFrame.NORMAL, "close");
        }
    }

    @Override
    public boolean isOpen() {
        return conn != null && conn.isOpen();
    }

    @Override
    public String remote() {
        if (conn == null) return "?";
        if (conn.getRemoteSocketAddress() == null) return "?";
        return conn.getRemoteSocketAddress().toString();
    }

    public WebSocket raw() { return conn; }
}
