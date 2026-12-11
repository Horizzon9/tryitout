package com.ufuk.tryitout.testworld.client;

import com.ufuk.tryitout.testworld.TestArea;
import com.ufuk.tryitout.testworld.TestBorderShapes;
import com.ufuk.tryitout.testworld.net.TestSettingsPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * With an unlimited test area you can wander far: the area's centre stays easy to find. A small marker slides
 * along the top of the screen in the centre's direction (at the edge with an arrow when it is behind you) with the
 * distance, and an up / down arrow with how far above or below the platform you are. Not a world waypoint:
 * nothing is saved or placed.
 */
final class TestCenterMarker {
    /** The marker shows from this far; closer, you are home. */
    /** Height differences smaller than this are not shown (standing on the platform). */
    private static final double SHOW_HEIGHT_FROM = 2.0;

    private TestCenterMarker() {
    }

    private static boolean active() {
        return TestClient.inTest() && TestClient.settings().has(TestSettingsPayload.UNLIMITED)
                && TestBorderShapes.clientCentre() != null;
    }

    /**
     * True while the player is still within the box a limited area of the chosen size would have (floor + the
     * usual margin, up to the pillar tops): there the centre is easy to see, so nothing is shown.
     */
    static boolean insideChosenArea(int size, double dx, double dz, double y) {
        double half = size / 2.0 + 1 + TestArea.LEAVE_MARGIN + 1;
        double bottom = TestArea.FLOOR_Y - TestArea.LEAVE_MARGIN;
        double top = TestArea.FLOOR_Y + size + 2 + TestArea.LEAVE_MARGIN;
        return Math.abs(dx) <= half && Math.abs(dz) <= half && y >= bottom && y <= top;
    }

    /** "Centre 230 m" (and the platform's height) on top of the screen, placed in the centre's direction. */
    static void renderHud(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (!active() || player == null || mc.options.hideGui) {
            return;
        }
        double[] c = TestBorderShapes.clientCentre();
        double dx = c[0] - player.getX();
        double dz = c[1] - player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        // Platform surface relative to the feet: positive = the platform is above you.
        double dy = TestArea.FLOOR_Y + 1 - player.getY();
        boolean showHeight = Math.abs(dy) >= SHOW_HEIGHT_FROM;
        if (insideChosenArea(TestClient.settings().size(), dx, dz, player.getY())) {
            return;
        }
        // Angle of the centre relative to where the player looks: 0 ahead, + to the right.
        float target = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float relative = Mth.wrapDegrees(target - player.getYRot());
        float halfFov = mc.options.fov().get() / 2.0F;
        int width = graphics.guiWidth();
        Component text = Component.translatable("tryitout.test.centre_marker", Math.round(distance));
        String height = showHeight ? Math.round(Math.abs(dy)) + " m" : "";
        int heightW = showHeight ? 12 + mc.font.width(height) : 0;
        int textW = mc.font.width(text) + 22 + heightW;
        int x;
        String arrow;
        if (Math.abs(relative) <= halfFov) {
            x = width / 2 + Math.round(relative / halfFov * (width / 2.0F - textW));
            arrow = "arrow_down";
        } else {
            x = relative > 0 ? width - textW / 2 - 14 : textW / 2 + 14;
            arrow = relative > 0 ? "arrow_right" : "arrow_left";
        }
        int left = x - textW / 2;
        int y = 6;
        com.ufuk.tryitout.screen.ui.UiTheme.frame(graphics, "card", left, y, textW, 14);
        com.ufuk.tryitout.screen.ui.UiTheme.icon(graphics, "home", left + 4, y + 3, 8);
        graphics.drawString(mc.font, text, left + 15, y + 3, 0xFFF4F4F4, true);
        if (showHeight) {
            int hx = left + 15 + mc.font.width(text) + 6;
            com.ufuk.tryitout.screen.ui.UiTheme.icon(graphics, dy > 0 ? "arrow_up" : "arrow_down", hx, y + 3, 8);
            graphics.drawString(mc.font, height, hx + 10, y + 3, 0xFFF2B33D, true);
        }
        int arrowX = arrow.equals("arrow_down") ? x - 4 : arrow.equals("arrow_right") ? left + textW + 2 : left - 10;
        int arrowY = arrow.equals("arrow_down") ? y + 15 : y + 3;
        com.ufuk.tryitout.screen.ui.UiTheme.icon(graphics, arrow, arrowX, arrowY, 8);
    }
}
