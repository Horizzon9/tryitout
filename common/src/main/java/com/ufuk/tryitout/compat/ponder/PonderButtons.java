package com.ufuk.tryitout.compat.ponder;

import com.ufuk.tryitout.client.SandboxKeys;
import com.ufuk.tryitout.screen.SandboxScreen;
import com.ufuk.tryitout.screen.SuspendedScenes;
import com.ufuk.tryitout.testworld.client.TestClient;
import dev.architectury.event.EventResult;
import dev.architectury.event.events.client.ClientGuiEvent;
import dev.architectury.event.events.client.ClientScreenInputEvent;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Two buttons in the bottom-left corner of Ponder's screen (the corner Ponder leaves empty), each with its key
 * shown under it like Ponder's own: "Test world" (T) enters the server-side test world with the scene exactly as
 * it is on screen right now (only when the server has TryItOut, not from inside a test world), "Pocket
 * scene" (G) opens it in the client-only pocket scene to change it.
 */
public final class PonderButtons {
    private static final int SIZE = 20;

    private PonderButtons() {
    }

    public static void init() {
        ClientGuiEvent.INIT_POST.register((screen, access) -> {
            if (!PonderCompat.isPonderScreen(screen) || Minecraft.getInstance().level == null
                    || SuspendedScenes.any()) {
                return;
            }
            int y = screen.height - 20 - 31;
            int x = 31;
            if (testWorldAllowed()) {
                access.addRenderableWidget(new IconButton(x, y, "test_world", SandboxKeys.PONDER_TEST,
                        Component.translatable("tryitout.ponder.test"), () -> openTestWorld(screen)));
                x += SIZE + 8;
            }
            access.addRenderableWidget(new IconButton(x, y, "block", SandboxKeys.PONDER_SCENE,
                    Component.translatable("tryitout.ponder.scene"), () -> openScene(screen)));
        });
        ClientScreenInputEvent.KEY_PRESSED_PRE.register((mc, screen, keyCode, scanCode, modifiers) -> {
            if (!PonderCompat.isPonderScreen(screen) || mc.level == null || SuspendedScenes.any()) {
                return EventResult.pass();
            }
            if (SandboxKeys.PONDER_TEST.matches(keyCode, scanCode) && testWorldAllowed()) {
                openTestWorld(screen);
                return EventResult.interruptTrue();
            }
            if (SandboxKeys.PONDER_SCENE.matches(keyCode, scanCode)) {
                openScene(screen);
                return EventResult.interruptTrue();
            }
            return EventResult.pass();
        });
    }

    private static boolean testWorldAllowed() {
        return TestClient.available() && !TestClient.inTest();
    }

    private static void openTestWorld(Screen ponder) {
        Optional<PonderCompat.Capture> capture = PonderCompat.capture(ponder);
        if (capture.isEmpty()) {
            failed();
            return;
        }
        TestClient.enter(capture.get().stack(), capture.get().room());
        Minecraft.getInstance().setScreen(null);
    }

    private static void openScene(Screen ponder) {
        Optional<PonderCompat.Capture> capture = PonderCompat.capture(ponder);
        if (capture.isEmpty()) {
            failed();
            return;
        }
        Minecraft.getInstance().setScreen(new SandboxScreen(ponder, capture.get().stack(), capture.get().room()));
    }

    private static void failed() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.translatable("tryitout.ponder.failed"), false);
        }
    }

    /** Square TryItOut button (frame sprite + pixel icon); the key's name underneath when one is bound. */
    private static final class IconButton extends AbstractButton {
        private final String icon;
        private final net.minecraft.client.KeyMapping key;
        private final Runnable action;

        IconButton(int x, int y, String icon, net.minecraft.client.KeyMapping key, Component label, Runnable action) {
            super(x, y, SIZE, SIZE, label);
            this.icon = icon;
            this.key = key;
            this.action = action;
            setTooltip(Tooltip.create(key.isUnbound() ? label
                    : label.copy().append(" (").append(key.getTranslatedKeyMessage()).append(")")));
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 400);
            com.ufuk.tryitout.screen.ui.UiTheme.frame(graphics, isHoveredOrFocused() ? "button_hover" : "button", x, y,
                    SIZE, SIZE);
            com.ufuk.tryitout.screen.ui.UiTheme.icon(graphics, icon, x + (SIZE - 16) / 2, y + (SIZE - 16) / 2);
            if (!key.isUnbound()) {
                Component name = key.getTranslatedKeyMessage();
                var font = Minecraft.getInstance().font;
                graphics.drawString(font, name, x + SIZE / 2 - font.width(name) / 2, y + SIZE + 4, 0xFFF4F4F4, true);
            }
            graphics.pose().popPose();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
