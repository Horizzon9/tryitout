package com.ufuk.tryitout.testworld;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * Builds and applies player profiles. The real profile is the player's full NBT ({@code saveWithoutId}: inventory,
 * ender chest, health, food, XP, effects, game mode, spawn point, mod data attached to the player). Applying a
 * profile loads that NBT into the live player; the dimension change that follows re-sends everything to the client.
 */
public final class TestProfiles {
    private TestProfiles() {
    }

    public static CompoundTag capture(ServerPlayer player) {
        CompoundTag tag = player.saveWithoutId(new CompoundTag());
        CosArmorCompat.save(player, tag); // kept outside the player NBT by its mod
        return tag;
    }

    /**
     * True when {@code profile} was captured from this very player: its stored UUID is the player's. A profile of
     * another player is never applied (that would hand one player's inventory, race and skills to someone else).
     */
    public static boolean belongsTo(CompoundTag profile, ServerPlayer player) {
        return profile.hasUUID("UUID") && profile.getUUID("UUID").equals(player.getUUID());
    }

    /**
     * A fresh "second character": built from the real NBT so the entity keeps its identity, with everything a
     * player carries or has reset: empty inventory and ender chest, full health and food, no XP, no effects,
     * Creative. Mod data attached to the player is copied; none of it ever flows back, because leaving replaces
     * everything on the player with the saved real NBT ({@link ProfileLeftovers}).
     */
    public static CompoundTag blankTestProfile(CompoundTag real, float maxHealth) {
        CompoundTag tag = real.copy();
        tag.put("Inventory", new ListTag());
        tag.put("EnderItems", new ListTag());
        tag.remove("active_effects");
        tag.remove("ActiveEffects");
        tag.putFloat("Health", maxHealth);
        tag.putInt("foodLevel", 20);
        tag.putFloat("foodSaturationLevel", 5.0F);
        tag.putFloat("foodExhaustionLevel", 0.0F);
        tag.putInt("foodTickTimer", 0);
        tag.putInt("XpLevel", 0);
        tag.putFloat("XpP", 0.0F);
        tag.putInt("XpTotal", 0);
        tag.putInt("Score", 0);
        tag.putShort("Fire", (short) 0);
        tag.putShort("Air", (short) 300);
        tag.putFloat("FallDistance", 0.0F);
        tag.putInt("SelectedItemSlot", 0);
        tag.putInt("playerGameType", GameType.CREATIVE.getId());
        tag.putInt("previousPlayerGameType", -1);
        tag.remove("RootVehicle");
        tag.remove("SleepingX");
        tag.remove("SleepingY");
        tag.remove("SleepingZ");
        tag.put(CosArmorCompat.KEY, new CompoundTag()); // empty cosmetic armor slots
        ItemUuidGuard.strip(tag); // items carried over in mod data must not open real storage
        return tag;
    }

    /** Loads {@code profile} into the live player (position comes from the teleport that follows). */
    public static void apply(ServerPlayer player, CompoundTag profile) {
        apply(player, profile, false);
    }

    /**
     * {@code freshEntity}: the player entity was just created (respawn), so nothing worn has its bonuses applied yet
     * and Curios must equip everything it finds. The same is true for one that has just joined.
     */
    public static void apply(ServerPlayer player, CompoundTag profile, boolean freshEntity) {
        player.stopRiding();
        // Curios only unequips (bonuses off, client synced) what it sees leave a slot: tell the new slots what
        // was worn before the swap.
        CuriosCompat.Worn worn = freshEntity || player.tickCount == 0 ? null : CuriosCompat.worn(player);
        CompoundTag own = ProfileLeftovers.clear(player, profile);
        own.remove("UUID"); // the entity keeps its own identity: a profile never changes whose player this is
        player.load(own);
        player.getRecipeBook().sendInitialRecipeBook(player);
        CuriosCompat.handOver(player, worn);
        CosArmorCompat.load(player, profile);
        oweHealth(player, profile.getFloat("Health"), profile.getFloat("AbsorptionAmount"));
        // Each profile has its own game mode (creative in the test world never carries over): set it explicitly
        // so the client and the abilities follow at once, whatever path the teleport takes.
        if (profile.contains("playerGameType", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC)) {
            GameType mode = GameType.byId(profile.getInt("playerGameType"));
            if (player.gameMode.getGameModeForPlayer() != mode) {
                player.setGameMode(mode);
            }
        }
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        player.fallDistance = 0.0F;
    }

    /** Health (and golden hearts) a loaded profile had above what the bare player can have. */
    private record OwedHealth(ServerPlayer player, float health, float given, float absorption, int until) {
    }

    private static final java.util.Map<java.util.UUID, OwedHealth> owed = new java.util.HashMap<>();

    /**
     * The game cuts loaded health to the maximum of that moment, and the bonuses of armour and Curios only come back
     * with the next ticks: someone with 40 health would come back with 20.
     */
    private static void oweHealth(ServerPlayer player, float health, float absorption) {
        if (health > player.getHealth() || absorption > player.getMaxAbsorption()) {
            owed.put(player.getUUID(), new OwedHealth(player, health, player.getHealth(), absorption,
                    player.server.getTickCount() + 10));
        } else {
            owed.remove(player.getUUID());
        }
    }

    /** Pays {@link #oweHealth} as the bonuses return; not to someone hurt since. */
    static void payHealth(ServerPlayer player) {
        OwedHealth debt = owed.get(player.getUUID());
        if (debt == null) {
            return;
        }
        if (debt.player() != player || player.isDeadOrDying() || player.getHealth() < debt.given()
                || player.server.getTickCount() > debt.until()) {
            owed.remove(player.getUUID());
            return;
        }
        float golden = Math.min(debt.absorption(), player.getMaxAbsorption());
        if (golden > player.getAbsorptionAmount()) {
            player.setAbsorptionAmount(golden);
        }
        float now = Math.min(debt.health(), player.getMaxHealth());
        if (now > player.getHealth()) {
            player.setHealth(now);
            owed.put(player.getUUID(), new OwedHealth(player, debt.health(), now, debt.absorption(), debt.until()));
        }
        if (player.getHealth() >= debt.health() && player.getAbsorptionAmount() >= debt.absorption()) {
            owed.remove(player.getUUID());
        }
    }

    /** Another world starts: nothing is owed there. */
    static void forget() {
        owed.clear();
    }
}
