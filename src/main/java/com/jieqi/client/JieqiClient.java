package com.jieqi.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.jieqi.protocol.Json;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 客户端 WebSocket 连接封装。负责连接、收发原始 JSON。
 */
public final class JieqiClient extends WebSocketClient {

    private static final Logger log = LoggerFactory.getLogger(JieqiClient.class);

    public interface Listener {
        void onMessage(JsonNode msg);
        void onOpen();
        void onClose(int code, String reason);
        void onError(Exception ex);
    }

    private final ConcurrentLinkedQueue<Listener> listeners = new ConcurrentLinkedQueue<>();

    public JieqiClient(URI uri) {
        super(uri);
        setReuseAddr(true);
    }

    public void addListener(Listener l) { listeners.add(l); }
    public void removeListener(Listener l) { listeners.remove(l); }

    @Override
    public void onOpen(ServerHandshake handshakedata) {
        log.info("已连接到服务器 {}", getURI());
        for (Listener l : listeners) {
            try { l.onOpen(); } catch (Exception e) { log.error("Listener.onOpen", e); }
        }
    }

    @Override
    public void onMessage(String message) {
        try {
            JsonNode node = Json.parse(message);
            for (Listener l : listeners) {
                try { l.onMessage(node); } catch (Exception e) { log.error("Listener.onMessage", e); }
            }
        } catch (Exception e) {
            log.warn("无法解析服务器消息: {}", message, e);
        }
    }

    @Override
    public void onMessage(java.nio.ByteBuffer bytes) {
        onMessage(new String(bytes.array(), StandardCharsets.UTF_8));
    }

    @Override
    public void onClose(int code, String reason, boolean remote) {
        log.info("连接关闭 code={} reason={} remote={}", code, reason, remote);
        for (Listener l : listeners) {
            try { l.onClose(code, reason); } catch (Exception e) { log.error("Listener.onClose", e); }
        }
    }

    @Override
    public void onError(Exception ex) {
        log.error("连接错误", ex);
        for (Listener l : listeners) {
            try { l.onError(ex); } catch (Exception e) { log.error("Listener.onError", e); }
        }
    }

    public void sendJson(Object obj) {
        send(Json.toCompactJson(obj));
    }
}
