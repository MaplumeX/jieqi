package com.jieqi.client;

import com.jieqi.domain.Move;
import com.jieqi.protocol.Json;
import com.jieqi.protocol.Messages;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class ClientSession implements AutoCloseable {
    public interface Listener {
        void onConnected(ClientSession session);

        void onMessage(Map<String, Object> message);

        void onDisconnected(Exception error);
    }

    private final String host;
    private final int port;
    private final String userId;
    private final Listener listener;
    private volatile Socket socket;
    private volatile BufferedWriter out;
    private volatile boolean running;

    public ClientSession(String host, int port, String userId, Listener listener) {
        this.host = host;
        this.port = port;
        this.userId = userId;
        this.listener = listener;
    }

    public void connect() throws IOException {
        Socket opened = new Socket(host, port);
        BufferedReader in = new BufferedReader(new InputStreamReader(opened.getInputStream(), StandardCharsets.UTF_8));
        BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(opened.getOutputStream(), StandardCharsets.UTF_8));
        socket = opened;
        out = writer;
        running = true;
        send(Messages.login(userId));
        send(Messages.startMatch());
        send(Messages.ready());
        listener.onConnected(this);
        new Thread(() -> readLoop(in), "client-session-reader").start();
    }

    public boolean running() {
        return running;
    }

    public void sendMove(Move move, boolean flip) throws IOException {
        send(Messages.move(move, flip));
    }

    public void resign() throws IOException {
        send(Messages.resign());
    }

    public synchronized void send(Map<String, Object> message) throws IOException {
        BufferedWriter writer = out;
        if (writer == null) {
            throw new IOException("尚未连接");
        }
        writer.write(Json.stringify(message));
        writer.write('\n');
        writer.flush();
    }

    @Override
    public void close() {
        running = false;
        Socket current = socket;
        socket = null;
        out = null;
        if (current != null) {
            try {
                current.close();
            } catch (IOException ignored) {
            }
        }
    }

    private void readLoop(BufferedReader in) {
        Exception failure = null;
        try {
            String line;
            while (running && (line = in.readLine()) != null) {
                listener.onMessage(Json.asObject(Json.parse(line)));
            }
        } catch (Exception ex) {
            if (running) {
                failure = ex;
            }
        } finally {
            close();
            listener.onDisconnected(failure);
        }
    }
}
