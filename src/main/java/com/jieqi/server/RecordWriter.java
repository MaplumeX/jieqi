package com.jieqi.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;

final class RecordWriter {
    void save(String roomId, List<String> notation) {
        try {
            Files.createDirectories(Path.of("target", "records"));
            String stamp = DateTimeFormatter.ISO_INSTANT.format(Instant.now()).replace(':', '-');
            Path path = Path.of("target", "records", roomId + "-" + stamp + ".txt");
            Files.write(path, notation, StandardCharsets.UTF_8);
            System.out.println("棋谱已保存: " + path);
        } catch (IOException ex) {
            System.err.println("保存棋谱失败: " + ex.getMessage());
        }
    }
}
