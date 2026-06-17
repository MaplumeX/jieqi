package com.jieqi.record;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 简单内存版棋谱仓库。复盘依赖棋谱而非随机种子。
 */
public final class GameRecordStore {

    private static final GameRecordStore INSTANCE = new GameRecordStore();

    private final Map<String, GameRecord> records = new ConcurrentHashMap<>();

    private GameRecordStore() {}

    public static GameRecordStore getInstance() { return INSTANCE; }

    public void save(GameRecord r) { records.put(r.gameId(), r); }

    public GameRecord get(String gameId) { return records.get(gameId); }

    public Map<String, GameRecord> all() { return Map.copyOf(records); }
}
