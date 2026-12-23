package com.ufuk.tryitout.testworld;

import com.ufuk.tryitout.platform.SandboxPlatform;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerRecipeBook;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Makes loading a profile a replacement instead of a merge. {@code Entity#load} only reads the keys it finds and
 * leaves the rest of the live player as it is: without this, whatever exists only in the test world (a mod inventory
 * attached to the player, a parrot on the shoulder, a permanent attribute bonus, a tag, a learned recipe) would
 * still be on the real player after leaving.
 */
final class ProfileLeftovers {
    private static final String ATTACHMENTS = "neoforge:attachments";
    /** Keys an empty value would break or that are reset by hand below. */
    private static final Set<String> NOT_EMPTIED = Set.of("RootVehicle", "Passengers", "Brain", "Pos", "Motion",
            "Rotation", "LastDeathLocation", "enteredNetherPosition", "warden_spawn_tracker",
            "current_explosion_impact_pos", "raid_omen_position", "abilities", "attributes", "recipeBook",
            CosArmorCompat.KEY);

    private ProfileLeftovers() {
    }

    /**
     * Ends everything that still holds items of the old profile outside the inventory: the open menu (its input
     * slots and the item on the cursor), the 2x2 crafting grid, an item in use, the fishing hook. Vanilla hands
     * those items back when the menu closes, which would otherwise happen after the swap, into the new profile.
     *
     * @param discard true when leaving the test world: the items are thrown away. The inventory is emptied first, so
     *                a menu that hands items back finds room and never drops them at the player's feet; the profile
     *                loaded right after replaces it.
     */
    static void closeOpenItems(ServerPlayer player, boolean discard) {
        player.stopUsingItem();
        if (player.fishing != null) {
            player.fishing.discard();
        }
        if (discard) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
            player.inventoryMenu.setCarried(ItemStack.EMPTY);
            player.inventoryMenu.getCraftSlots().clearContent();
            player.getInventory().clearContent();
        }
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }
        player.doCloseContainer(); // the inventory's own cursor and crafting grid
        if (discard) {
            player.getInventory().clearContent();
        }
        closeForOthers(player);
    }

    /** Someone else looking into this player's inventory or ender chest would look into the other profile next. */
    private static void closeForOthers(ServerPlayer player) {
        for (ServerPlayer other : java.util.List.copyOf(player.server.getPlayerList().getPlayers())) {
            if (other == player || other.containerMenu == other.inventoryMenu) {
                continue;
            }
            for (net.minecraft.world.inventory.Slot slot : other.containerMenu.slots) {
                if (slot.container == player.getInventory() || slot.container == player.getEnderChestInventory()) {
                    other.closeContainer();
                    break;
                }
            }
        }
    }

    /** Takes off the live player what {@code incoming} does not mention; returns the tag to load instead of it. */
    static CompoundTag clear(ServerPlayer player, CompoundTag incoming) {
        CompoundTag live = player.saveWithoutId(new CompoundTag());
        CompoundTag full = incoming.copy();
        for (String key : live.getAllKeys()) {
            if (full.contains(key) || NOT_EMPTIED.contains(key)) {
                continue;
            }
            // An empty compound or list makes the usual "if the key is there, read it" code read "nothing".
            Tag value = live.get(key);
            if (value instanceof CompoundTag) {
                full.put(key, new CompoundTag());
            } else if (value instanceof ListTag) {
                full.put(key, new ListTag());
            }
        }
        for (String tag : java.util.List.copyOf(player.getTags())) {
            player.removeTag(tag);
        }
        CompoundTag kept = incoming.getCompound(ATTACHMENTS);
        for (String key : live.getCompound(ATTACHMENTS).getAllKeys()) {
            if (!kept.contains(key)) {
                SandboxPlatform.removeAttachment(player, key);
            }
        }
        if (!incoming.contains("CustomName")) {
            player.setCustomName(null);
        }
        if (!incoming.contains("LastDeathLocation")) {
            player.setLastDeathLocation(Optional.empty());
        }
        if (!incoming.contains("SpawnX")) {
            player.setRespawnPosition(Level.OVERWORLD, null, 0.0F, false, false);
        }
        player.removeAllEffects();
        player.getActiveEffectsMap().clear(); // a mod may refuse the removal of its effect
        clearAttributes(player, live.getList("attributes", Tag.TAG_COMPOUND), incoming);
        player.getRecipeBook().copyOverData(new ServerRecipeBook());
        return full;
    }

    /** Attribute NBT is added to what is there: permanent bonuses go first, the profile brings its own back. */
    private static void clearAttributes(ServerPlayer player, ListTag live, CompoundTag incoming) {
        Set<String> coming = new java.util.HashSet<>();
        for (Tag tag : incoming.getList("attributes", Tag.TAG_COMPOUND)) {
            coming.add(((CompoundTag) tag).getString("id"));
        }
        AttributeSupplier defaults = DefaultAttributes.getSupplier(EntityType.PLAYER);
        for (Tag tag : live) {
            CompoundTag saved = (CompoundTag) tag;
            ResourceLocation id = ResourceLocation.tryParse(saved.getString("id"));
            var attribute = id == null ? null : BuiltInRegistries.ATTRIBUTE.getHolder(id).orElse(null);
            AttributeInstance instance = attribute == null ? null : player.getAttribute(attribute);
            if (instance == null) {
                continue;
            }
            for (Tag modifier : saved.getList("modifiers", Tag.TAG_COMPOUND)) {
                ResourceLocation modifierId = ResourceLocation.tryParse(((CompoundTag) modifier).getString("id"));
                if (modifierId != null) {
                    instance.removeModifier(modifierId);
                }
            }
            if (!coming.contains(saved.getString("id")) && defaults.hasAttribute(attribute)) {
                instance.setBaseValue(defaults.getBaseValue(attribute));
            }
        }
    }
}
