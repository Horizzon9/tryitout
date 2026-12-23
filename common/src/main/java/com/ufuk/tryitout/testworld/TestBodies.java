package com.ufuk.tryitout.testworld;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameType;

/**
 * The player's body left in the real world while they are in the test world: an armour stand wearing their
 * head, named "Name (testing)". It holds nothing that could be taken (no copies of real items). Damage it
 * takes comes off the real profile's health; if that reaches zero the test session ends and the player dies
 * for real where the body stood. Mobs do not target armour stands: damage comes from the world and players.
 */
final class TestBodies {
    static final String TAG = "tryitout_body";
    static final String OWNER_TAG = "tryitout_body_owner_";
    /** Every slot: no taking, replacing or placing items. */
    private static final int ALL_SLOTS_DISABLED = 0x3F3F3F;
    /** Bodies that must go but whose chunk was not loaded when the session ended. */
    private static final List<UUID[]> pendingRemoval = new ArrayList<>();

    private TestBodies() {
    }

    static boolean isBody(Entity entity) {
        return entity instanceof ArmorStand && entity.getTags().contains(TAG);
    }

    /**
     * Builds (does not add) the body for the saved real position. The caller records its UUID in the session
     * first, then adds it: a body that is not recorded is treated as an orphan and refused.
     */
    static ArmorStand create(ServerPlayer player, SessionStore.Session session, ServerLevel realLevel) {
        ArmorStand stand = EntityType.ARMOR_STAND.create(realLevel);
        if (stand == null) {
            return null;
        }
        stand.moveTo(session.x(), session.y(), session.z(), session.yaw(), 0.0F);
        stand.setYHeadRot(session.yaw());
        ((com.ufuk.tryitout.mixin.ArmorStandAccessor) stand).tryitout$setDisabledSlots(ALL_SLOTS_DISABLED);
        stand.setShowArms(true);
        stand.setNoGravity(true); // it stays where the player stood, also in mid-air
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponents.PROFILE, new ResolvableProfile(player.getGameProfile()));
        stand.setItemSlot(EquipmentSlot.HEAD, head);
        stand.setCustomName(Component.translatable("tryitout.test.body.name", player.getGameProfile().getName()));
        stand.setCustomNameVisible(true);
        stand.addTag(TAG);
        stand.addTag(OWNER_TAG + player.getUUID());
        return stand;
    }

    /** Removes the body (now, or as soon as its chunk is loaded). */
    static void remove(MinecraftServer server, SessionStore.Session session) {
        String id = session.room().getString("Body");
        if (id.isEmpty()) {
            return;
        }
        try {
            UUID body = UUID.fromString(id);
            ServerLevel level = levelOf(server, session.realDimension());
            Entity entity = level == null ? null : level.getEntity(body);
            if (entity != null) {
                entity.discard();
            } else {
                pendingRemoval.add(new UUID[] {body});
            }
        } catch (IllegalArgumentException ignored) {
            // no body recorded
        }
    }

    /** Every second: bodies whose chunk has loaded since their session ended are removed. */
    static void tick(MinecraftServer server) {
        if (pendingRemoval.isEmpty() || server.getTickCount() % 20 != 0) {
            return;
        }
        pendingRemoval.removeIf(entry -> {
            for (ServerLevel level : server.getAllLevels()) {
                Entity entity = level.getEntity(entry[0]);
                if (entity != null) {
                    entity.discard();
                    return true;
                }
            }
            return false;
        });
    }

    /** A body that is loaded while its owner is not in the test world (old, orphaned) is not kept. */
    static boolean isOrphan(Entity entity) {
        if (!isBody(entity)) {
            return false;
        }
        UUID owner = ownerOf(entity);
        return owner == null || !TestSessions.ownsBody(owner, entity.getUUID());
    }

    /** Ticks between two hits that count, as for a living player. */
    private static final int HIT_COOLDOWN = 10;

    /**
     * Damage to a body: taken from the real profile's health the way the player standing there would have lost it
     * (game mode, PvP setting, fire resistance, armour, protection, resistance). The stand itself never breaks.
     */
    static void hurt(ArmorStand stand, DamageSource source, float amount) {
        UUID owner = ownerOf(stand);
        CompoundTag real = owner == null ? null : TestSessions.realOf(owner);
        if (real == null || amount <= 0.0F || !(stand.level() instanceof ServerLevel level)
                || ignores(stand, level, real, source)) {
            return;
        }
        if (stand.invulnerableTime > 0 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
            return;
        }
        stand.invulnerableTime = HIT_COOLDOWN;
        float left = afterProtection(level, real, source, amount);
        if (left > 0.0F) {
            TestSessions.bodyHurt(level.getServer(), owner, left);
        }
    }

    private static UUID ownerOf(Entity body) {
        for (String tag : body.getTags()) {
            if (tag.startsWith(OWNER_TAG)) {
                try {
                    return UUID.fromString(tag.substring(OWNER_TAG.length()));
                } catch (IllegalArgumentException e) {
                    return null;
                }
            }
        }
        return null;
    }

    private static boolean ignores(ArmorStand stand, ServerLevel level, CompoundTag real, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        GameType mode = GameType.byId(real.getInt("playerGameType"));
        return mode == GameType.CREATIVE || mode == GameType.SPECTATOR
                || real.getCompound("abilities").getBoolean("invulnerable")
                || stand.isInvulnerableTo(source)
                || source.getEntity() instanceof Player && !level.getServer().isPvpAllowed()
                || source.scalesWithDifficulty() && level.getDifficulty() == Difficulty.PEACEFUL
                || source.is(DamageTypeTags.IS_FIRE) && effect(real, "minecraft:fire_resistance") >= 0;
    }

    private static float afterProtection(ServerLevel level, CompoundTag real, DamageSource source, float amount) {
        ArmorStand wearer = EntityType.ARMOR_STAND.create(level); // never added: only wears the real armour
        if (wearer == null) {
            return amount;
        }
        float[] armour = new float[2];
        for (Tag entry : real.getList("Inventory", Tag.TAG_COMPOUND)) {
            CompoundTag item = (CompoundTag) entry;
            EquipmentSlot slot = armourSlot(item.getByte("Slot") & 255);
            if (slot == null) {
                continue;
            }
            ItemStack stack = ItemStack.parse(level.registryAccess(), item).orElse(ItemStack.EMPTY);
            wearer.setItemSlot(slot, stack);
            stack.forEachModifier(slot, (attribute, modifier) -> {
                if (modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                    armour[0] += attribute.is(Attributes.ARMOR) ? (float) modifier.amount() : 0.0F;
                    armour[1] += attribute.is(Attributes.ARMOR_TOUGHNESS) ? (float) modifier.amount() : 0.0F;
                }
            });
        }
        float left = amount;
        if (!source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            left = CombatRules.getDamageAfterAbsorb(wearer, left, source, armour[0], armour[1]);
        }
        if (source.is(DamageTypeTags.BYPASSES_EFFECTS)) {
            return left;
        }
        if (!source.is(DamageTypeTags.BYPASSES_RESISTANCE)) {
            left *= Math.max(0, 25 - (effect(real, "minecraft:resistance") + 1) * 5) / 25.0F;
        }
        return source.is(DamageTypeTags.BYPASSES_ENCHANTMENTS) ? left : CombatRules.getDamageAfterMagicAbsorb(left,
                EnchantmentHelper.getDamageProtection(level, wearer, source));
    }

    /** Slot numbers of worn armour in a saved player inventory. */
    private static EquipmentSlot armourSlot(int slot) {
        return switch (slot) {
            case 100 -> EquipmentSlot.FEET;
            case 101 -> EquipmentSlot.LEGS;
            case 102 -> EquipmentSlot.CHEST;
            case 103 -> EquipmentSlot.HEAD;
            default -> null;
        };
    }

    /** Amplifier of a saved effect, -1 when the player does not have it. */
    private static int effect(CompoundTag real, String id) {
        for (Tag entry : real.getList("active_effects", Tag.TAG_COMPOUND)) {
            CompoundTag effect = (CompoundTag) entry;
            if (id.equals(effect.getString("id"))) {
                return effect.getByte("amplifier") & 255;
            }
        }
        return -1;
    }

    /** Server stopped: bodies still waiting are recognised as orphans when their chunk loads. */
    static void reset() {
        pendingRemoval.clear();
    }

    static Component hurtMessage(float amount, float health) {
        return Component.translatable("tryitout.test.body.hurt", String.format(java.util.Locale.ROOT, "%.1f", amount),
                String.format(java.util.Locale.ROOT, "%.1f", Math.max(0.0F, health))).withStyle(ChatFormatting.RED);
    }

    private static ServerLevel levelOf(MinecraftServer server, String dimension) {
        var id = net.minecraft.resources.ResourceLocation.tryParse(dimension);
        if (id == null) {
            return null;
        }
        return server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, id));
    }
}
