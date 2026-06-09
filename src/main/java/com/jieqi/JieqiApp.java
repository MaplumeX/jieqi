package com.jieqi;

import com.jieqi.client.JieqiClient;
import com.jieqi.gui.JieqiGuiClient;
import com.jieqi.server.JieqiServer;
import java.util.UUID;
import javax.swing.SwingUtilities;

public class JieqiApp {
    public static void main(String[] args) throws Exception {
        if (args.length == 0 || "help".equalsIgnoreCase(args[0])) {
            printUsage();
            return;
        }
        if ("server".equalsIgnoreCase(args[0])) {
            int port = args.length >= 2 ? Integer.parseInt(args[1]) : 8888;
            new JieqiServer(port).start();
            return;
        }
        if ("client".equalsIgnoreCase(args[0])) {
            String host = args.length >= 2 ? args[1] : "localhost";
            int port = args.length >= 3 ? Integer.parseInt(args[2]) : 8888;
            String userId = args.length >= 4 ? args[3] : "user-" + UUID.randomUUID().toString().substring(0, 8);
            String password = args.length >= 5 ? args[4] : "";
            new JieqiClient(host, port, userId, password).start();
            return;
        }
        if ("gui".equalsIgnoreCase(args[0])) {
            String host = args.length >= 2 ? args[1] : "localhost";
            int port = args.length >= 3 ? Integer.parseInt(args[2]) : 8888;
            String userId = args.length >= 4 ? args[3] : "user-" + UUID.randomUUID().toString().substring(0, 8);
            SwingUtilities.invokeLater(() -> new JieqiGuiClient(host, port, userId).show());
            return;
        }
        printUsage();
    }

    private static void printUsage() {
        System.out.println("用法:");
        System.out.println("  java -jar target/jieqi-1.0-SNAPSHOT.jar server [port]");
        System.out.println("  java -jar target/jieqi-1.0-SNAPSHOT.jar client [host] [port] [userId] [password]");
        System.out.println("  java -jar target/jieqi-1.0-SNAPSHOT.jar gui [host] [port] [userId]");
    }
}
