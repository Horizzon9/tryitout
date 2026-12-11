package com.ufuk.tryitout.testworld;

import com.ufuk.tryitout.TryItOut;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** Shared ids of the server-side test world. The dimension itself comes from the mod's data pack JSON. */
public final class TestWorld {
    public static final ResourceLocation DIMENSION_ID = ResourceLocation.fromNamespaceAndPath(TryItOut.MOD_ID, "test");
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, DIMENSION_ID);

    private TestWorld() {
    }

    private static int allowedDepth;

    /** Runs {@code move} with dimension changes into / out of the test world allowed (our own teleports only). */
    public static void allowDimensionChange(Runnable move) {
        allowedDepth++;
        try {
            move.run();
        } finally {
            allowedDepth--;
        }
    }

    /** True when {@code entity} would move into or out of the test world by anything but our own teleport. */
    public static boolean crossesTestBorder(net.minecraft.world.entity.Entity entity, Level target) {
        if (allowedDepth > 0 || target == null) {
            return false;
        }
        return isTestWorld(entity.level()) != isTestWorld(target);
    }

    /** True for a test player's body in the real world. */
    public static boolean isBody(net.minecraft.world.entity.Entity entity) {
        return TestBodies.isBody(entity);
    }

    public static void hurtBody(net.minecraft.world.entity.decoration.ArmorStand body,
            net.minecraft.world.damagesource.DamageSource source, float amount) {
        TestBodies.hurt(body, source, amount);
    }

    /** A training dummy of a room where dummies cannot die (server side). */
    public static boolean isImmortalDummy(net.minecraft.world.entity.Entity entity) {
        // Cheapest checks first: this runs for every living entity's health change and tick.
        return entity instanceof net.minecraft.world.entity.monster.Husk && isTestWorld(entity.level())
                && TestDummies.isDummy(entity) && TestDummies.immortal(entity);
    }

    /**
     * A training dummy by its look (a husk named with our keys), on servers and clients alike: entity tags do not
     * reach clients, but the name does.
     */
    public static boolean looksLikeDummy(net.minecraft.world.entity.Entity entity) {
        if (!(entity instanceof net.minecraft.world.entity.monster.Husk) || !entity.hasCustomName()) {
            return false;
        }
        net.minecraft.network.chat.Component name = entity.getCustomName();
        return name != null && name.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents c
                && c.getKey().startsWith("tryitout.test.dummy.name");
    }

    /** True while TryItOut itself removes entities (clearing an area, removing dummies, the crash guard). */
    public static boolean dummyRemovalAllowed() {
        return TestDummies.removing > 0;
    }

    /** Damage an immortal dummy took but never applied (shown to the attacker like any hit). */
    public static void dummyDamaged(net.minecraft.world.entity.LivingEntity dummy, float amount) {
        TestDummies.recordLoss(dummy, amount);
    }

    /**
     * True when progress other mods would record for this player (quest kills, items found...) must not count:
     * the player is in the test world, with a temporary character.
     */
    public static boolean blocksProgress(net.minecraft.world.entity.Entity entity) {
        return entity != null && !entity.level().isClientSide() && isTestWorld(entity.level());
    }

    /** A player stepped into a portal in the test world: say why nothing happens (action bar). */
    public static void portalRefused(net.minecraft.world.entity.Entity entity) {
        if (entity instanceof net.minecraft.server.level.ServerPlayer player && player.tickCount % 20 == 0) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("tryitout.test.no_portal"),
                    true);
        }
    }

    public static boolean isTestWorld(Level level) {
        return level != null && level.dimension() == DIMENSION;
    }
}
