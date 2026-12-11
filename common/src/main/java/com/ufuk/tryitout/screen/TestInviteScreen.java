package com.ufuk.tryitout.screen;

import com.ufuk.tryitout.screen.ui.FlatButton;
import com.ufuk.tryitout.testworld.client.TestClient;
import com.ufuk.tryitout.testworld.net.TestActionPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * Invite a friend into this test world: pick one of the online players (or type a name); they get a clickable
 * message to accept.
 */
public final class TestInviteScreen extends Screen {
    private static final int W = 200;
    @Nullable
    private final Screen parent;
    private EditBox name;
    private int panelY;
    private int panelH;
    private java.util.List<String> players = java.util.List.of();

    public TestInviteScreen(@Nullable Screen parent) {
        super(Component.translatable("tryitout.test_invite.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = width / 2 - W / 2;
        players = onlinePlayers();
        int shownPlayers = Math.min(players.size(), Math.max(0, (height - 150) / 20));
        panelH = 126 + (shownPlayers == 0 ? 0 : 4 + shownPlayers * 20);
        panelY = Math.max(4, height / 2 - panelH / 2);
        int y = panelY + 30 + 14;
        if (shownPlayers > 0) {
            for (int i = 0; i < shownPlayers; i++) {
                String player = players.get(i);
                addRenderableWidget(FlatButton.flat(Component.literal(player), b -> {
                    TestClient.request(TestActionPayload.Action.INVITE, player);
                    onClose();
                }).bounds(x, y, W, 18).tooltip(Component.translatable("tryitout.test_invite.pick.tip")).build());
                y += 20;
            }
            y += 4;
        }
        name = new EditBox(font, x, y, W, 20, Component.translatable("tryitout.test_invite.name"));
        name.setMaxLength(16);
        addRenderableWidget(name);
        setInitialFocus(name);
        addRenderableWidget(FlatButton.flat(Component.translatable("tryitout.test_invite.send"), b -> {
            if (!name.getValue().isBlank()) {
                TestClient.request(TestActionPayload.Action.INVITE, name.getValue().trim());
                onClose();
            }
        }).bounds(x, y + 28, W, 20).style(com.ufuk.tryitout.screen.ui.FlatButton.Style.ACCENT).build());
        addRenderableWidget(FlatButton.flat(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(x, y + 52, W, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        com.ufuk.tryitout.screen.ui.UiTheme.panel(graphics, width / 2 - W / 2 - 8, panelY, W + 16, panelH);
        graphics.drawCenteredString(font, title, width / 2, panelY + 10, com.ufuk.tryitout.screen.ui.UiTheme.TEXT);
        graphics.drawString(font, Component.translatable(players.isEmpty() ? "tryitout.test_invite.nobody"
                : "tryitout.test_invite.pick"), width / 2 - W / 2, panelY + 28, com.ufuk.tryitout.screen.ui.UiTheme.MUTED, false);
    }

    /** Everyone on the server's player list except this player, sorted by name. */
    private static java.util.List<String> onlinePlayers() {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        java.util.List<String> names = new java.util.ArrayList<>();
        if (mc.getConnection() == null || mc.player == null) {
            return names;
        }
        for (net.minecraft.client.multiplayer.PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            if (!info.getProfile().getId().equals(mc.player.getUUID())) {
                names.add(info.getProfile().getName());
            }
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
