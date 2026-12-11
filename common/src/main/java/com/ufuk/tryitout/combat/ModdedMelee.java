package com.ufuk.tryitout.combat;

import com.ufuk.tryitout.TryItOut;
import java.lang.reflect.Array;
import java.lang.reflect.Method;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Melee data that weapon frameworks keep outside vanilla attributes. Better Combat (used by most modded weapon
 * packs: Simply Swords, Mythic weapons, ...) gives every weapon its own reach and a combo whose attacks deal
 * different damage. Read by reflection from {@code net.bettercombat.logic.WeaponRegistry.getAttributes(ItemStack)}:
 * no compile dependency, and any mismatch (other Better Combat version) turns the bridge off instead of crashing.
 *
 * @param rangeBonus  added to the vanilla reach (Better Combat 2.x {@code range_bonus})
 * @param attackRange absolute reach replacing the vanilla one (older {@code attack_range}), 0 when unused
 * @param combo       damage multiplier of each attack of the combo, in order (at least one entry)
 */
public record ModdedMelee(String source, double rangeBonus, double attackRange, double[] combo, boolean twoHanded) {
    private static final double[] SINGLE = {1.0};
    private static boolean tried;
    @Nullable
    private static Method getAttributes;

    /** Reach of the weapon given the vanilla reach from attributes. */
    public double reach(double vanillaReach) {
        return attackRange > 0.0 ? attackRange : vanillaReach + rangeBonus;
    }

    public double multiplier(int comboIndex) {
        return combo[Math.floorMod(comboIndex, combo.length)];
    }

    @Nullable
    public static ModdedMelee of(ItemStack stack) {
        Method method = registry();
        if (method == null || stack.isEmpty()) {
            return null;
        }
        try {
            Object attributes = method.invoke(null, stack);
            if (attributes == null) {
                return null;
            }
            double bonus = number(attributes, "rangeBonus");
            double range = number(attributes, "attackRange");
            Object attacks = call(attributes, "attacks");
            double[] combo = SINGLE;
            if (attacks != null && attacks.getClass().isArray() && Array.getLength(attacks) > 0) {
                combo = new double[Array.getLength(attacks)];
                for (int i = 0; i < combo.length; i++) {
                    double value = number(Array.get(attacks, i), "damageMultiplier");
                    combo[i] = value > 0.0 ? value : 1.0;
                }
            }
            Object twoHanded = call(attributes, "isTwoHanded");
            return new ModdedMelee("Better Combat", bonus, range, combo, Boolean.TRUE.equals(twoHanded));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            TryItOut.LOGGER.warn("TryItOut: Better Combat weapon data unreadable, bridge off: {}", e.toString());
            getAttributes = null;
            return null;
        }
    }

    @Nullable
    private static Method registry() {
        if (!tried) {
            tried = true;
            try {
                Class<?> registry = Class.forName("net.bettercombat.logic.WeaponRegistry");
                getAttributes = registry.getMethod("getAttributes", ItemStack.class);
                TryItOut.LOGGER.info("TryItOut: Better Combat weapon support enabled");
            } catch (ClassNotFoundException e) {
                getAttributes = null; // not installed
            } catch (ReflectiveOperationException | LinkageError e) {
                TryItOut.LOGGER.warn("TryItOut: Better Combat found but its API differs: {}", e.toString());
                getAttributes = null;
            }
        }
        return getAttributes;
    }

    @Nullable
    private static Object call(Object target, String name) throws ReflectiveOperationException {
        if (target == null) {
            return null;
        }
        try {
            return target.getClass().getMethod(name).invoke(target);
        } catch (NoSuchMethodException e) {
            return null; // this Better Combat version does not have it
        }
    }

    private static double number(Object target, String name) throws ReflectiveOperationException {
        return call(target, name) instanceof Number number ? number.doubleValue() : 0.0;
    }
}
