package com.jieqi.room;

/**
 * WebSocket 通道抽象，便于测试。
 */
public interface WebSocketChannel {
    void send(String json);
    void close();
    boolean isOpen();
    String remote();
}
