package cn.autoforged.into_dream.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 客户端持有的“哪些玩家正处于入梦状态”表，由服务端同步包更新。 */
public final class DreamClientData {

    private static final Map<UUID, Boolean> DREAMERS = new HashMap<>();

    private DreamClientData() {
    }

    public static void setDreaming(UUID playerId, boolean dreaming) {
        if (dreaming) {
            DREAMERS.put(playerId, Boolean.TRUE);
        } else {
            DREAMERS.remove(playerId);
        }
    }

    public static boolean isDreaming(UUID playerId) {
        return playerId != null && DREAMERS.containsKey(playerId);
    }

    public static void clear() {
        DREAMERS.clear();
    }
}
