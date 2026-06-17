package com.jieqi;

/**
 * 统一启动入口。
 *
 * 用法：
 *   java -jar jieqi.jar server [--port=8887]
 *   java -jar jieqi.jar client [--host=localhost --port=8887]   # Swing UI
 *   java -jar jieqi.jar cli   [--host=localhost --port=8887]    # 控制台 UI
 */
public final class Main {

    private Main() {}

    public static void main(String[] args) throws Exception {
        String mode = args.length == 0 ? "server" : args[0];
        String[] rest = new String[args.length - 1];
        System.arraycopy(args, 1, rest, 0, rest.length);
        switch (mode.toLowerCase()) {
            case "server" -> com.jieqi.server.JieqiServerMain.main(rest);
            case "client", "swing", "ui" -> com.jieqi.client.ui.SwingClient.main(rest);
            case "cli", "console" -> com.jieqi.client.ui.ConsoleClient.main(rest);
            default -> {
                System.err.println("未知模式: " + mode);
                System.err.println("支持: server | client | cli");
                System.exit(1);
            }
        }
    }
}
