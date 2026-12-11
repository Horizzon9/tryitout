package com.ufuk.tryitout.screen.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * TryItOut's own pixel style. Frames (panel, card, field, buttons, switch) are nine-slice GUI sprites under
 * {@code assets/tryitout/textures/gui/sprites} (made by tools/make_gui_sprites.py); the colours below match them.
 * One accent: amber, for what is switched on or picked.
 */
public final class UiTheme {
    public static final int PANEL = 0xF02B2D38;
    public static final int PANEL_BORDER = 0xFF0C0D11;
    public static final int CARD = 0xFF23252F;
    public static final int CARD_BORDER = 0xFF15161C;
    public static final int BUTTON = 0xFF2B2D38;
    public static final int BUTTON_HOVER = 0xFF383B4A;
    public static final int BUTTON_BORDER = 0xFF0C0D11;
    public static final int ACCENT = 0xFFF2B33D;
    public static final int ACCENT_DARK = 0xFFB7791F;
    public static final int ON = 0xFFF2B33D;
    public static final int OFF = 0xFF5A5E6E;
    public static final int DANGER = 0xFFD9584A;
    public static final int DANGER_DARK = 0xFF8E2B22;
    public static final int TEXT = 0xFFF4F4F4;
    public static final int MUTED = 0xFF9A9EAD;
    public static final int DISABLED = 0xFF5A5E6E;
    /** Faint highlight drawn under a hovered row. */
    public static final int ROW_HOVER = 0x20FFFFFF;

    private UiTheme() {
    }

    public static ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath("tryitout", name);
    }

    /** A frame sprite stretched (nine-slice) over the rectangle. */
    public static void frame(GuiGraphics graphics, String name, int x, int y, int w, int h) {
        graphics.blitSprite(sprite(name), x, y, w, h);
    }

    /** A 16x16 pixel icon ("light", "room", ...) at its own size. */
    public static void icon(GuiGraphics graphics, String name, int x, int y) {
        icon(graphics, name, x, y, 16);
    }

    /** A pixel icon drawn at {@code size} (8 = half size, stays crisp). */
    public static void icon(GuiGraphics graphics, String name, int x, int y, int size) {
        graphics.blitSprite(sprite("icon/" + name), x, y, size, size);
    }

    /** Filled rectangle with the four corner pixels left out. */
    public static void box(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        if (w < 3 || h < 3) {
            graphics.fill(x, y, x + w, y + h, color);
            return;
        }
        graphics.fill(x + 1, y, x + w - 1, y + h, color);
        graphics.fill(x, y + 1, x + 1, y + h - 1, color);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** One-pixel outline with the corners left out. */
    public static void outline(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x + 1, y, x + w - 1, y + 1, color);
        graphics.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
        graphics.fill(x, y + 1, x + 1, y + h - 1, color);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** The window frame. */
    public static void panel(GuiGraphics graphics, int x, int y, int w, int h) {
        frame(graphics, "panel", x, y, w, h);
    }

    /** A sunken area (the scene view, lists, text fields). */
    public static void field(GuiGraphics graphics, int x, int y, int w, int h) {
        frame(graphics, "field", x, y, w, h);
    }

    /** A group inside a panel, with its title. */
    public static void card(GuiGraphics graphics, Font font, Component title, int x, int y, int w, int h) {
        frame(graphics, "card", x, y, w, h);
        graphics.drawString(font, title, x + 6, y + 5, ACCENT, true);
        graphics.fill(x + 4, y + 15, x + w - 4, y + 16, CARD_BORDER);
    }

    /** An on/off switch (18 x 10). */
    public static void toggle(GuiGraphics graphics, boolean on, int x, int y) {
        graphics.blitSprite(sprite(on ? "switch_on" : "switch_off"), x, y, 18, 10);
    }

    /** Colour between {@code a} and {@code b} (alpha included). */
    public static int mix(int a, int b, float t) {
        int aa = a >>> 24, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = b >>> 24, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16)
                | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }
}
