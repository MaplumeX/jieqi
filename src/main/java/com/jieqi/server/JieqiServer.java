package com.jieqi.server;

import com.jieqi.protocol.Messages;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

public final class JieqiServer {
    private final int port;
    private final List<PlayerConnection> waiting = new ArrayList<>();

    public JieqiServer(int port) {
        this.port = port;
    }

    public void start() throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("揭棋服务器启动: tcp://localhost:" + port);
            while (true) {
                Socket socket = serverSocket.accept();
                PlayerConnection player = new PlayerConnection(socket);
                new Thread(() -> preparePlayer(player, socket), "player-" + socket.getRemoteSocketAddress()).start();
            }
        }
    }

    private void preparePlayer(PlayerConnection player, Socket socket) {
        if (!player.waitForMatchRequest() || !player.matching) {
            return;
        }
        synchronized (waiting) {
            waiting.add(player);
            System.out.println("客户端请求匹配: " + socket.getRemoteSocketAddress());
            if (waiting.size() >= 2) {
                PlayerConnection red = waiting.remove(0);
                PlayerConnection black = waiting.remove(0);
                GameRoom room = new GameRoom(red, black);
                new Thread(room::start, "room-" + room.roomId).start();
            } else {
                player.send(Messages.roomInfo("等待另一位玩家连接"));
            }
        }
    }
}
