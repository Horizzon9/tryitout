package com.ufuk.tryitout.testworld;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/**
 * Damage numbers above a training dummy: a vanilla text display rises for one second and disappears. Server side,
 * so every player in the test world sees them (nothing to install on top of the mod). Tagged, never saved for long:
 * a popup left over after a restart is removed by the next scan.
 */
final class DamagePopups {
    static final String TAG = "tryitout_popup";
    private static final int LIFE_TICKS = 20;
    private static final double RISE_PER_TICK = 0.04;

    private record Popup(Entity entity, long until) {
    }

    private static final List<Popup> live = new ArrayList<>();

    private DamagePopups() {
    }

    /** Server stopped. */
    static void reset() {
        live.clear();
    }

    static void spawn(ServerLevel level, LivingEntity dummy, float damage, boolean killing) {
        String text = String.format(Locale.ROOT, damage >= 100 ? "%.0f" : "%.1f", damage);
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:text_display");
        tag.putString("billboard", "center");
        tag.putInt("teleport_duration", 1);
        tag.putInt("background", 0);
        tag.putBoolean("shadow", true);
        String color = killing ? "red" : damage >= dummy.getMaxHealth() * 0.5F ? "gold" : "yellow";
        tag.putString("text", Component.Serializer.toJson(
                Component.literal("-" + text).withStyle(style -> style.withBold(true)
                        .withColor(net.minecraft.network.chat.TextColor.parseColor(color).getOrThrow())),
                level.registryAccess()));
        Entity popup = EntityType.loadEntityRecursive(tag, level, entity -> entity);
        if (popup == null) {
            return;
        }
        double spread = 0.35;
        popup.setPos(dummy.getX() + (level.random.nextDouble() - 0.5) * spread,
                dummy.getY() + dummy.getBbHeight() + 0.3, dummy.getZ() + (level.random.nextDouble() - 0.5) * spread);
        popup.addTag(TAG);
        if (level.addFreshEntity(popup)) {
            live.add(new Popup(popup, level.getGameTime() + LIFE_TICKS));
        }
    }

    /** Raises the numbers and removes the old ones (every tick of the test level). */
    static void tick(ServerLevel level) {
        if (live.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        Iterator<Popup> it = live.iterator();
        while (it.hasNext()) {
            Popup popup = it.next();
            Entity entity = popup.entity();
            if (entity.isRemoved() || entity.level() != level) {
                it.remove();
            } else if (now >= popup.until()) {
                entity.discard();
                it.remove();
            } else {
                entity.setPos(entity.getX(), entity.getY() + RISE_PER_TICK, entity.getZ());
            }
        }
    }

    /** A popup found by a full scan that is not tracked (left over after a restart). */
    static boolean stale(Entity entity) {
        if (!entity.getTags().contains(TAG)) {
            return false;
        }
        for (Popup popup : live) {
            if (popup.entity() == entity) {
                return false;
            }
        }
        return true;
    }
}
