package com.ufuk.tryitout.testworld;

import com.ufuk.tryitout.TryItOut;
import com.ufuk.tryitout.testworld.net.TestStatusPayload;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.networking.NetworkManager;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * TryItOut is required on both sides. A player whose client cannot receive our channel is disconnected a moment
 * after joining (channel lists can arrive a little after the join itself). The message is plain English text:
 * a client without the mod has none of our translations.
 */
public final class ModPresence {
    /** Ticks to wait after joining before the channel check. */
    static final int GRACE_TICKS = 40;
    private static final Map<UUID, Integer> pending = new HashMap<>();

    private ModPresence() {
    }

    public static void init() {
        PlayerEvent.PLAYER_JOIN.register(player -> pending.put(player.getUUID(), GRACE_TICKS));
        PlayerEvent.PLAYER_QUIT.register(player -> pending.remove(player.getUUID()));
        TickEvent.SERVER_POST.register(server -> {
            if (pending.isEmpty()) {
                return;
            }
            Iterator<Map.Entry<UUID, Integer>> it = pending.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Integer> entry = it.next();
                int left = entry.getValue() - 1;
                if (left > 0) {
                    entry.setValue(left);
                    continue;
                }
                it.remove();
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                if (player != null && !NetworkManager.canPlayerReceive(player, TestStatusPayload.TYPE)) {
                    TryItOut.LOGGER.info("TryItOut: disconnecting {} (TryItOut is not installed on the client)",
                            player.getGameProfile().getName());
                    player.connection.disconnect(Component.literal(
                            "This server requires the TryItOut mod. Install it to join.\n"
                                    + "Bu sunucuya girmek için TryItOut modu gerekli."));
                }
            }
        });
    }
}
