package com.ufuk.tryitout.testworld;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * Layer 2 of the test world border: the checks that per-mod mixins call where a mod links one place to another
 * (refuse a binding, drop a partner, hide a far player). Exactly one end in the test world means "crosses".
 * Allocation free; safe on hot paths.
 */
public final class TestLinks {
    private TestLinks() {
    }

    public static boolean crosses(Level from, Level to) {
        return from != null && to != null && TestWorld.isTestWorld(from) != TestWorld.isTestWorld(to);
    }

    public static boolean crosses(Level from, ResourceKey<Level> to) {
        return from != null && to != null && TestWorld.isTestWorld(from) != (to == TestWorld.DIMENSION);
    }

    public static boolean crosses(ResourceLocation from, ResourceLocation to) {
        return from != null && to != null
                && TestWorld.DIMENSION_ID.equals(from) != TestWorld.DIMENSION_ID.equals(to);
    }

    public static boolean crosses(Level from, Entity to) {
        return to != null && crosses(from, to.level());
    }
}
