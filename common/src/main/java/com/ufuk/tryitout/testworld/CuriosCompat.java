package com.ufuk.tryitout.testworld;

import com.ufuk.tryitout.TryItOut;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Curios (and everything worn in its slots: Relics, rings, backpacks...) across the profile swap.
 *
 * <p>How Curios works (checked in curios-neoforge 9.6.1 bytecode): the slots are a player data attachment, so they
 * travel inside the profile NBT, and loading a profile builds brand-new slot handlers. Curios notices a change of
 * what is worn only in its own tick, by comparing each slot with a "previous stack" ({@code ItemStack.matches});
 * only then it runs the item's unequip/equip code, takes its attribute bonuses off / puts them on and tells the
 * client. New handlers start with every previous stack empty, so after a swap:
 * <ul>
 * <li>items worn before the swap were never unequipped: their bonuses and effects (health, speed, flight...) stayed
 * on the player, e.g. test-world curios kept working in the real world;</li>
 * <li>slots that are empty after the swap were never sent to the client, which kept showing the old items.</li>
 * </ul>
 * The fix: {@link #worn} is taken before every profile is loaded and {@link #handOver} gives it to the new handlers
 * as their previous stacks, so Curios' next tick unequips exactly what was worn, equips what is worn now and syncs
 * both. A fresh test character also starts with every slot empty ({@link #clear}).
 *
 * <p>No compile dependency: reflection on the public API ({@code CuriosApi.getCuriosInventory},
 * {@code ICuriosItemHandler.getCurios}, {@code ICurioStacksHandler.getStacks/getCosmeticStacks},
 * {@code IDynamicStackHandler.getSlots/getStackInSlot/setStackInSlot/setPreviousStackInSlot}). Without Curios, or
 * on a mismatch, it does nothing.
 */
final class CuriosCompat {
    /** What one player wears: slot id → worn stacks and cosmetic stacks. */
    record Worn(Map<String, ItemStack[]> stacks, Map<String, ItemStack[]> cosmetics) {
    }

    private static boolean failed;
    private static Method inventory;
    private static Method curiosMap;
    private static Method stacks;
    private static Method cosmetic;
    private static Method slotCount;
    private static Method getStack;
    private static Method setStack;
    private static Method setPrevious;

    private CuriosCompat() {
    }

    /** Copies of everything the player wears right now (null without Curios). Never throws. */
    @Nullable
    static Worn worn(ServerPlayer player) {
        Map<?, ?> slots = slots(player);
        if (slots == null) {
            return null;
        }
        try {
            Map<String, ItemStack[]> worn = new HashMap<>();
            Map<String, ItemStack[]> cosmetics = new HashMap<>();
            for (Map.Entry<?, ?> entry : slots.entrySet()) {
                String id = String.valueOf(entry.getKey());
                worn.put(id, copy(stacks.invoke(entry.getValue())));
                cosmetics.put(id, copy(cosmetic.invoke(entry.getValue())));
            }
            return new Worn(worn, cosmetics);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            off(e);
            return null;
        }
    }

    /**
     * After a profile was loaded: what was worn before becomes the "previous" content of the new slots, so Curios
     * unequips it (bonuses and effects off), equips the new items and syncs the client on its next tick.
     */
    static void handOver(ServerPlayer player, @Nullable Worn before) {
        if (before == null) {
            return;
        }
        Map<?, ?> slots = slots(player);
        if (slots == null) {
            return;
        }
        try {
            int handedOver = 0;
            for (Map.Entry<?, ?> entry : slots.entrySet()) {
                String id = String.valueOf(entry.getKey());
                handedOver += previous(stacks.invoke(entry.getValue()), before.stacks().get(id));
                handedOver += previous(cosmetic.invoke(entry.getValue()), before.cosmetics().get(id));
            }
            if (handedOver > 0) {
                TryItOut.LOGGER.debug("TryItOut: {} Curios slots of {} will be unequipped by Curios", handedOver,
                        player.getGameProfile().getName());
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            off(e);
        }
    }

    /** Empties every Curios slot of the (test) player. Never throws. */
    static void clear(ServerPlayer player) {
        Map<?, ?> slots = slots(player);
        if (slots == null) {
            return;
        }
        try {
            int cleared = 0;
            for (Object stacksHandler : slots.values()) {
                cleared += empty(stacks.invoke(stacksHandler));
                cleared += empty(cosmetic.invoke(stacksHandler));
            }
            if (cleared > 0) {
                TryItOut.LOGGER.info("TryItOut: cleared {} Curios slots of {}'s test character", cleared,
                        player.getGameProfile().getName());
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            off(e);
        }
    }

    @Nullable
    private static Map<?, ?> slots(ServerPlayer player) {
        if (failed) {
            return null;
        }
        try {
            if (inventory == null) {
                Class<?> api;
                try {
                    api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
                } catch (ClassNotFoundException e) {
                    failed = true; // Curios not installed
                    return null;
                }
                // Methods from the public API interfaces (the implementing classes may not be accessible).
                Class<?> handlerType = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
                Class<?> slotType = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
                Class<?> stackType = Class.forName("top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler");
                curiosMap = handlerType.getMethod("getCurios");
                stacks = slotType.getMethod("getStacks");
                cosmetic = slotType.getMethod("getCosmeticStacks");
                slotCount = stackType.getMethod("getSlots");
                getStack = stackType.getMethod("getStackInSlot", int.class);
                setStack = stackType.getMethod("setStackInSlot", int.class, ItemStack.class);
                setPrevious = stackType.getMethod("setPreviousStackInSlot", int.class, ItemStack.class);
                inventory = api.getMethod("getCuriosInventory", net.minecraft.world.entity.LivingEntity.class);
            }
            // A new capability each call: it builds the slots from freshly loaded NBT when needed.
            Optional<?> handler = (Optional<?>) inventory.invoke(null, player);
            return handler.isEmpty() ? null : (Map<?, ?>) curiosMap.invoke(handler.get());
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            off(e);
            return null;
        }
    }

    private static ItemStack[] copy(Object handler) throws ReflectiveOperationException {
        int slots = (Integer) slotCount.invoke(handler);
        ItemStack[] copy = new ItemStack[slots];
        for (int i = 0; i < slots; i++) {
            copy[i] = ((ItemStack) getStack.invoke(handler, i)).copy();
        }
        return copy;
    }

    private static int previous(Object handler, @Nullable ItemStack[] before) throws ReflectiveOperationException {
        if (before == null) {
            return 0;
        }
        int slots = Math.min((Integer) slotCount.invoke(handler), before.length);
        int set = 0;
        for (int i = 0; i < slots; i++) {
            if (!before[i].isEmpty()) {
                setPrevious.invoke(handler, i, before[i]);
                set++;
            }
        }
        return set;
    }

    private static int empty(Object handler) throws ReflectiveOperationException {
        int slots = (Integer) slotCount.invoke(handler);
        int cleared = 0;
        for (int i = 0; i < slots; i++) {
            if (!((ItemStack) getStack.invoke(handler, i)).isEmpty()) {
                setStack.invoke(handler, i, ItemStack.EMPTY);
                cleared++;
            }
        }
        return cleared;
    }

    private static void off(Throwable e) {
        if (!failed) {
            failed = true;
            TryItOut.LOGGER.warn("TryItOut: Curios support disabled (API mismatch)", e);
        }
    }
}
