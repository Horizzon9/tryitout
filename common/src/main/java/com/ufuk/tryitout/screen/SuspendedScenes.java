package com.ufuk.tryitout.screen;

import dev.architectury.event.CompoundEventResult;
import dev.architectury.event.events.client.ClientGuiEvent;
import dev.architectury.event.events.client.ClientTickEvent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;

/**
 * Pocket scenes that wait behind another screen (a block's GUI, a question, the list of test worlds, JEI's recipes
 * opened from there). A scene waits as long as the player can still go back to it. When they cannot (back in the
 * game, another world, a chest the server opened), it is freed (rule 4).
 */
public final class SuspendedScenes {
    private static final List<SandboxScreen> SCENES = new ArrayList<>();
    @Nullable
    private static ClientLevel level;

    private SuspendedScenes() {
    }

    public static void init() {
        ClientGuiEvent.SET_SCREEN.register(next -> {
            // At once and not on the next tick: a real chest must get its packets through.
            if (!SCENES.isEmpty() && next instanceof AbstractContainerScreen<?> && !SandboxMenus.owns(next)) {
                end();
            }
            return CompoundEventResult.pass();
        });
        ClientTickEvent.CLIENT_POST.register(SuspendedScenes::tick);
    }

    /** True while a scene waits: no second one is opened on top of it. */
    public static boolean any() {
        return !SCENES.isEmpty();
    }

    static void add(SandboxScreen scene) {
        level = Minecraft.getInstance().level;
        if (!SCENES.contains(scene)) {
            SCENES.add(scene);
        }
    }

    static void remove(SandboxScreen scene) {
        SCENES.remove(scene);
        if (SCENES.isEmpty()) {
            level = null; // a world the player has left must not stay in memory
        }
    }

    private static void tick(Minecraft mc) {
        if (SCENES.isEmpty()) {
            return;
        }
        if (mc.screen instanceof SandboxScreen shown && SCENES.contains(shown)) {
            shown.resumeFromChild(); // the other screen never came up
        }
        if (mc.screen == null || mc.level == null || mc.level != level) {
            end();
        }
    }

    private static void end() {
        SandboxMenus.forget();
        for (SandboxScreen scene : List.copyOf(SCENES)) {
            scene.disposeSuspended();
        }
        SCENES.clear();
        level = null;
    }
}
