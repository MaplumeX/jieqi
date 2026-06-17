package com.jieqi.server;

/**
 * 服务器入口。命令行：
 *
 *   java -jar jieqi.jar server              # 默认端口 8887
 *   java -jar jieqi.jar server --port=9000
 */
public final class JieqiServerMain {

    private JieqiServerMain() {}

    public static void main(String[] args) throws Exception {
        int port = 8887;
        for (String a : args) {
            if (a.startsWith("--port=")) {
                port = Integer.parseInt(a.substring("--port=".length()));
            }
        }
        // 简单日志输出
        System.out.println("[jieqi] 启动 WebSocket 服务器，端口 " + port);
        JieqiWebSocketServer server = new JieqiWebSocketServer(port);
        server.start();
        // 注册关闭钩子
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("[jieqi] 关闭中...");
            server.shutdown();
        }));
        // 主线程阻塞等待
        Thread.currentThread().join();
    }
}
