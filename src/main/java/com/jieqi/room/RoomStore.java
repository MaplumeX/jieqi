package com.jieqi.room;

import com.jieqi.domain.Color;
import com.jieqi.protocol.MessageType;
import com.jieqi.protocol.messages.ServerMessage;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 房间仓库 + 匹配队列。线程安全。
 */
public final class RoomStore {

    private static final RoomStore INSTANCE = new RoomStore();

    private final Map<String, Room> rooms = new ConcurrentHashMap<>();
    private final AtomicInteger roomIdSeq = new AtomicInteger(1);

    private RoomStore() {}

    public static RoomStore getInstance() { return INSTANCE; }

    /**
     * 将玩家加入匹配队列，尽量复用等待中的房间。
     * 返回已加入的房间。
     */
    public synchronized Room matchOrJoin(UserSession session) {
        // 先找一个等待中的房间
        for (Room room : rooms.values()) {
            if (room.state() == Room.State.WAITING && !room.isFull()) {
                if (room.join(session)) {
                    // 发送匹配成功给双方（含自己）
                    notifyMatchSuccess(room);
                    return room;
                }
            }
        }
        // 新建房间
        String id = "r" + roomIdSeq.getAndIncrement();
        Room room = new Room(id);
        rooms.put(id, room);
        room.join(session);
        // 仅自己收到 matchSuccess（对手还未到）
        UserSession red = room.redSession();
        UserSession black = room.blackSession();
        UserSession self = (red == session) ? red : black;
        UserSession opp = (red == session) ? black : red;
        String oppId = opp == null ? null : opp.userId();
        String oppNick = opp == null ? "" : opp.nickname();
        Map<String, Object> msg = ServerMessage.matchSuccess(
                room.roomId(),
                oppId,
                oppNick
        );
        self.send(com.jieqi.protocol.Json.toCompactJson(msg));
        return room;
    }

    private void notifyMatchSuccess(Room room) {
        UserSession red = room.redSession();
        UserSession black = room.blackSession();
        if (red != null) {
            Map<String, Object> msg = ServerMessage.matchSuccess(
                    room.roomId(),
                    black == null ? null : black.userId(),
                    black == null ? null : black.nickname());
            red.send(com.jieqi.protocol.Json.toCompactJson(msg));
        }
        if (black != null) {
            Map<String, Object> msg = ServerMessage.matchSuccess(
                    room.roomId(),
                    red == null ? null : red.userId(),
                    red == null ? null : red.nickname());
            black.send(com.jieqi.protocol.Json.toCompactJson(msg));
        }
    }

    public synchronized void cancelMatch(UserSession session) {
        for (Room room : rooms.values()) {
            if (room.state() == Room.State.WAITING) {
                room.leave(session);
                if (room.isEmpty()) {
                    rooms.remove(room.roomId());
                }
                return;
            }
        }
    }

    public Room get(String roomId) { return rooms.get(roomId); }

    public void remove(String roomId) { rooms.remove(roomId); }

    /** 测试用：清空。 */
    public void clear() { rooms.clear(); roomIdSeq.set(1); }

    public java.util.Collection<Room> allRooms() { return rooms.values(); }
}
