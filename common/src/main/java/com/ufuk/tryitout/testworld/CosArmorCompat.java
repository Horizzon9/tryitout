package com.ufuk.tryitout.testworld;

import com.ufuk.tryitout.TryItOut;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Cosmetic Armor Reworked keeps the cosmetic armor slots in a file of its own per player, not in the player's NBT, so
 * the profile swap never touched them: the test character wore (and could take out) the real cosmetic armor, and
 * whatever was put there in the test world stayed. The slots now travel inside each profile under {@link #KEY}: a
 * fresh test character starts with them empty, leaving puts the real ones back. Reflection only (checked against
 * {@code cosmeticarmorreworked-1.21.1-v1-neoforge}: {@code CosArmorAPI.getCAStacks(UUID)} returns an item handler
 * with {@code serializeNBT/deserializeNBT(Provider, CompoundTag)}); any mismatch turns the bridge off.
 */
final class CosArmorCompat {
    /** Profile key holding the cosmetic armor slots; absent = leave them alone (profiles from older versions). */
    static final String KEY = "tryitout:cosarmor";

    private static boolean tried;
    private static boolean failed;
    private static Method getStacks;

    private CosArmorCompat() {
    }

    @Nullable
    private static Object stacks(ServerPlayer player) throws ReflectiveOperationException {
        if (!tried) {
            tried = true;
            try {
                getStacks = Class.forName("lain.mods.cos.api.CosArmorAPI").getMethod("getCAStacks", UUID.class);
                TryItOut.LOGGER.info("TryItOut: Cosmetic Armor support enabled");
            } catch (ClassNotFoundException e) {
                failed = true; // not installed
            }
        }
        return failed ? null : getStacks.invoke(null, player.getUUID());
    }

    /** Adds the player's cosmetic armor slots to {@code profile} (no-op without the mod). */
    static void save(ServerPlayer player, CompoundTag profile) {
        try {
            Object stacks = stacks(player);
            if (stacks != null) {
                Object tag = stacks.getClass().getMethod("serializeNBT", HolderLookup.Provider.class)
                        .invoke(stacks, player.registryAccess());
                if (tag instanceof CompoundTag compound) {
                    profile.put(KEY, compound);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            off(e);
        }
    }

    /**
     * Puts the slots stored in {@code profile} on the player: an empty entry empties them, a missing one leaves them
     * as they are.
     */
    static void load(ServerPlayer player, CompoundTag profile) {
        if (!profile.contains(KEY, net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            return;
        }
        try {
            Object stacks = stacks(player);
            if (stacks == null) {
                return;
            }
            Class<?> type = stacks.getClass();
            int slots = (int) type.getMethod("getSlots").invoke(stacks);
            Method set = type.getMethod("setStackInSlot", int.class, ItemStack.class);
            for (int i = 0; i < slots; i++) {
                set.invoke(stacks, i, ItemStack.EMPTY);
            }
            CompoundTag saved = profile.getCompound(KEY);
            if (!saved.isEmpty()) {
                type.getMethod("deserializeNBT", HolderLookup.Provider.class, CompoundTag.class)
                        .invoke(stacks, player.registryAccess(), saved.copy());
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            off(e);
        }
    }

    private static void off(Throwable e) {
        if (!failed) {
            failed = true;
            TryItOut.LOGGER.error("TryItOut: Cosmetic Armor slots could not be swapped, bridge off", e);
        }
    }
}
