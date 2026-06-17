package com.jieqi.client.ui;

import com.fasterxml.jackson.databind.JsonNode;
import com.jieqi.client.ClientSession;
import com.jieqi.domain.Color;
import com.jieqi.domain.Coord;
import com.jieqi.protocol.MessageType;
import com.jieqi.protocol.messages.ServerMessage;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Scanner;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;

/**
 * 控制台客户端入口。
 *
 * 指令：
 *   register userId password nickname
 *   login userId password
 *   startMatch
 *   cancelMatch
 *   ready
 *   move e2e4               (格式 fromCoord -> toCoord，如 e2e4、a0a1)
 *   move a0a1               (列 a-i 行 0-9)
 *   resign
 *   ping
 *   board                    (打印当前棋盘)
 *   quit
 */
public final class ConsoleClient {

    private final ClientSession session;
    private final Scanner in = new Scanner(System.in);
    private volatile boolean running = true;
    private final CountDownLatch gameOverLatch = new CountDownLatch(0);

    public ConsoleClient(String host, int port) throws Exception {
        this.session = new ClientSession(host, port, new ClientSession.Callback() {
            @Override public void onInfo(String msg) { System.out.println("[INFO] " + msg); }
            @Override public void onError(String msg) { System.out.println("[ERR ] " + msg); }
            @Override public void onBoard() { /* 用户主动 board 时再打印 */ }
            @Override public void onGameState() {}
            @Override public void onGameOver(String winner, String reason) {
                System.out.println("[GAMEOVER] winner=" + winner + " reason=" + reason);
            }
        });
    }

    public void start() throws Exception {
        session.connect();
        System.out.println("揭棋控制台客户端已就绪。输入 help 查看指令列表。");
        while (running) {
            System.out.print("> ");
            System.out.flush();
            if (!in.hasNextLine()) break;
            String line = in.nextLine();
            if (line == null) break;
            line = line.trim();
            if (line.isEmpty()) continue;
            try {
                handle(line);
            } catch (Exception e) {
                System.out.println("[ERR ] " + e.getMessage());
            }
        }
        session.close();
    }

    private void handle(String line) {
        String[] parts = line.split("\\s+");
        String cmd = parts[0];
        switch (cmd) {
            case "help" -> printHelp();
            case "register" -> {
                if (parts.length < 4) { System.out.println("用法: register <userId> <password> <nickname>"); return; }
                session.register(parts[1], parts[2], parts[3]);
            }
            case "login" -> {
                if (parts.length < 3) { System.out.println("用法: login <userId> <password>"); return; }
                session.login(parts[1], parts[2]);
            }
            case "startMatch" -> session.startMatch();
            case "cancelMatch" -> session.cancelMatch();
            case "ready" -> session.ready();
            case "move" -> {
                if (parts.length < 2) { System.out.println("用法: move <fromCoord><toCoord>，例如 a0a1"); return; }
                String m = parts[1];
                if (m.length() != 4) { System.out.println("格式错误，例如 a0a1"); return; }
                char fx = m.charAt(0), fy = m.charAt(1), tx = m.charAt(2), ty = m.charAt(3);
                try {
                    Coord from = Coord.of(String.valueOf(fx), Character.getNumericValue(fy));
                    Coord to = Coord.of(String.valueOf(tx), Character.getNumericValue(ty));
                    session.move(from, to);
                } catch (IllegalArgumentException e) {
                    System.out.println("坐标错误: " + e.getMessage());
                }
            }
            case "resign" -> session.resign();
            case "ping" -> session.ping();
            case "board" -> printBoard();
            case "quit", "exit" -> { running = false; session.close(); }
            default -> System.out.println("未知指令: " + cmd + "。输入 help 查看。");
        }
    }

    private void printHelp() {
        System.out.println("""
                指令:
                  register <userId> <password> <nickname>
                  login <userId> <password>
                  startMatch
                  cancelMatch
                  ready
                  move <fromX><fromY><toX><toY>  例如 a0a1
                  resign
                  ping
                  board
                  quit
                """);
    }

    private void printBoard() {
        System.out.println("    a  b  c  d  e  f  g  h  i");
        System.out.println("   ┌──┬──┬──┬──┬──┬──┬──┬──┬──┐");
        for (int y = 9; y >= 0; y--) {
            System.out.printf("%2d│", y);
            for (int x = 0; x < 9; x++) {
                String key = Coord.xToStr(x) + y;
                String v = session.pieceAt(Coord.xToStr(x), y).orElse(".");
                String cell = pieceDisplay(v);
                System.out.print(cell);
                if (x < 8) System.out.print("│");
            }
            System.out.println();
            if (y > 0) {
                System.out.println("   ├──┼──┼──┼──┼──┼──┼──┼──┼──┤");
            }
        }
        System.out.println("   └──┴──┴──┴──┴──┴──┴──┴──┴──┴──┘");
        Color me = session.myColor();
        if (me != null) {
            System.out.println("你的阵营: " + me.wire() + " 当前轮到: " + (session.currentTurn() == null ? "?" : session.currentTurn().wire()));
        }
    }

    private String pieceDisplay(String v) {
        if (v == null || v.equals(".")) return " .  ";
        // format: "color:type"
        int idx = v.indexOf(':');
        if (idx < 0) return " ?  ";
        String color = v.substring(0, idx);
        String type = v.substring(idx + 1);
        String mark = switch (type) {
            case "king" -> color.equals("red") ? " 帅 " : " 将 ";
            case "rook" -> " 车 ";
            case "knight" -> " 马 ";
            case "cannon" -> " 炮 ";
            case "pawn" -> color.equals("red") ? " 兵 " : " 卒 ";
            case "guard" -> color.equals("red") ? " 仕 " : " 士 ";
            case "bishop" -> color.equals("red") ? " 相 " : " 象 ";
            default -> " ? ";
        };
        // 区分红黑双方
        if (color.equals("red")) {
            return "R" + mark;
        } else {
            return "B" + mark;
        }
    }

    public static void main(String[] args) throws Exception {
        String host = "localhost";
        int port = 8887;
        for (String a : args) {
            if (a.startsWith("--host=")) host = a.substring("--host=".length());
            else if (a.startsWith("--port=")) port = Integer.parseInt(a.substring("--port=".length()));
        }
        new ConsoleClient(host, port).start();
    }
}
