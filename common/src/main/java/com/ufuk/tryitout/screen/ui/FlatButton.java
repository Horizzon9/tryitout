package com.ufuk.tryitout.screen.ui;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * A button in the TryItOut pixel style. Still a vanilla {@link Button} (same click, focus, narration and keyboard
 * behaviour), drawn with our frame sprites: raised, lighter on hover, sunken with an amber edge while "on",
 * blue for the main action, red for leaving / destructive actions. It may carry a pixel icon (icon-only when the
 * label is empty) or an item icon.
 */
public class FlatButton extends Button {
    public enum Style { NORMAL, ACCENT, DANGER }

    private final Style style;
    @Nullable
    private final ItemStack icon;
    @Nullable
    private final Supplier<String> sprite;
    @Nullable
    private final BooleanSupplier highlighted;

    protected FlatButton(int x, int y, int w, int h, Component label, OnPress onPress, Style style,
            @Nullable ItemStack icon, @Nullable Supplier<String> sprite, @Nullable BooleanSupplier highlighted) {
        super(x, y, w, h, label, onPress, DEFAULT_NARRATION);
        this.style = style;
        this.icon = icon;
        this.sprite = sprite;
        this.highlighted = highlighted;
    }

    public static Builder flat(Component label, OnPress onPress) {
        return new Builder(label, onPress);
    }

    /** An icon-only tool button; {@code name} is read out and shown as the tooltip. */
    public static Builder tool(String icon, Component name, OnPress onPress) {
        return new Builder(name, onPress).sprite(icon).iconOnly();
    }

    private boolean iconOnly;

    private String frame(boolean hot, boolean lit) {
        if (!active) {
            return "button_disabled";
        }
        return switch (style) {
            case ACCENT -> hot ? "button_primary_hover" : "button_primary";
            case DANGER -> hot ? "button_danger_hover" : "button_danger";
            case NORMAL -> lit ? "button_active" : hot ? "button_hover" : "button";
        };
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        boolean hot = active && isHoveredOrFocused();
        boolean lit = highlighted != null && highlighted.getAsBoolean();
        UiTheme.frame(graphics, frame(hot, lit), x, y, w, h);
        int sink = lit && style == Style.NORMAL ? 1 : 0;
        String spriteName = sprite == null ? null : sprite.get();
        if (iconOnly && spriteName != null) {
            int size = h >= 18 ? 16 : 8;
            UiTheme.icon(graphics, spriteName, x + (w - size) / 2, y + (h - size) / 2 + sink, size);
            return;
        }
        Font font = Minecraft.getInstance().font;
        int iconW = spriteName != null ? (h >= 18 ? 16 : 8) : icon != null && !icon.isEmpty() && h >= 16 ? 16 : 0;
        Component label = getMessage();
        int room = w - 8 - (iconW > 0 ? iconW + 3 : 0);
        String text = label.getString();
        if (font.width(text) > room) {
            text = font.plainSubstrByWidth(text, Math.max(0, room - font.width("..."))) + "...";
            label = Component.literal(text);
        }
        int contentW = font.width(label) + (iconW > 0 ? iconW + 3 : 0);
        int cx = x + (w - contentW) / 2;
        if (spriteName != null) {
            UiTheme.icon(graphics, spriteName, cx, y + (h - iconW) / 2 + sink, iconW);
            cx += iconW + 3;
        } else if (iconW > 0) {
            graphics.renderItem(icon, cx, y + (h - 16) / 2);
            cx += iconW + 3;
        }
        if (active) {
            graphics.drawString(font, label, cx, y + (h - 8) / 2 + sink, UiTheme.TEXT, true);
        } else {
            graphics.drawString(font, label, cx, y + (h - 8) / 2, UiTheme.DISABLED, false);
        }
    }

    /** Builder in the style of {@link Button#builder}. */
    public static final class Builder {
        private final Component label;
        private final OnPress onPress;
        private int x;
        private int y;
        private int w = 120;
        private int h = 18;
        private Style style = Style.NORMAL;
        @Nullable
        private ItemStack icon;
        @Nullable
        private Supplier<String> sprite;
        @Nullable
        private BooleanSupplier highlighted;
        @Nullable
        private Tooltip tooltip;
        private boolean iconOnly;
        private boolean active = true;

        Builder(Component label, OnPress onPress) {
            this.label = label;
            this.onPress = onPress;
        }

        public Builder bounds(int x, int y, int w, int h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            return this;
        }

        public Builder style(Style style) {
            this.style = style;
            return this;
        }

        public Builder icon(ItemStack icon) {
            this.icon = icon;
            return this;
        }

        /** A pixel icon from the sprite set ("light", "room", ...). */
        public Builder sprite(String name) {
            this.sprite = () -> name;
            return this;
        }

        /** A pixel icon that changes with the state (for example day / dusk / night). */
        public Builder sprite(Supplier<String> name) {
            this.sprite = name;
            return this;
        }

        /** Only the icon is drawn; the label is the tooltip and the narration. */
        public Builder iconOnly() {
            this.iconOnly = true;
            return this;
        }

        /** Drawn sunken with an amber edge while this is true (a tool that is switched on). */
        public Builder highlighted(BooleanSupplier highlighted) {
            this.highlighted = highlighted;
            return this;
        }

        public Builder active(boolean active) {
            this.active = active;
            return this;
        }

        public Builder tooltip(Component text) {
            this.tooltip = Tooltip.create(text);
            return this;
        }

        public FlatButton build() {
            FlatButton button = new FlatButton(x, y, w, h, label, onPress, style, icon, sprite, highlighted);
            button.active = active;
            button.iconOnly = iconOnly && sprite != null;
            if (tooltip != null) {
                button.setTooltip(tooltip);
            } else if (button.iconOnly) {
                button.setTooltip(Tooltip.create(label));
            }
            return button;
        }
    }
}
