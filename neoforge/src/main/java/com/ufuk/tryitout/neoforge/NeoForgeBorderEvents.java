package com.ufuk.tryitout.neoforge;

import com.ufuk.tryitout.testworld.TestBoundary;
import com.ufuk.tryitout.testworld.TestEvents;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Tells {@link TestBoundary} which level ticks. The level tick events wrap {@code ServerLevel#tick} in
 * {@code MinecraftServer#tickChildren}, so the work other mods do in their own level tick listeners (network and
 * grid updates) counts as that level's tick too: first listener in, last listener out.
 */
final class NeoForgeBorderEvents {
    private NeoForgeBorderEvents() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, LevelTickEvent.Pre.class,
                event -> TestBoundary.enter(event.getLevel()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LevelTickEvent.Post.class,
                event -> TestBoundary.leave(event.getLevel()));
        // Before other mods let go of their data: they still hear that the players change dimension.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ServerStoppingEvent.class,
                event -> TestEvents.serverStopping());
    }
}
