package com.ufuk.tryitout.testworld;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * Keeps real storage out of the test world. Backpack mods (Sophisticated Backpacks and others) keep a backpack's
 * contents on the server under an id written on the item: a copy of a real backpack inside the test world opens the
 * very same storage, so whatever was put in it there showed up in the real backpack afterwards. Every item
 * component that carries a UUID (other than a player head's profile) is removed from items entering the test world:
 * the copy becomes a new, empty backpack with storage of its own.
 *
 * <p>Works on saved item NBT ({@code {id, count, components}}), anywhere in a tag: items inside containers, bundles
 * and modded components are cleaned first, so a shulker box keeps its other contents.
 */
public final class ItemUuidGuard {
    /** Components whose UUIDs are not storage keys. */
    private static final List<String> KEEP = List.of("minecraft:profile");
    private static final Pattern UUID_TEXT =
            Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private ItemUuidGuard() {
    }

    /** Cleans every item found in {@code tag} in place; returns how many components were removed. */
    public static int strip(Tag tag) {
        int removed = 0;
        if (tag instanceof CompoundTag compound) {
            for (String key : new ArrayList<>(compound.getAllKeys())) {
                Tag child = compound.get(key);
                if (child != null) {
                    removed += strip(child);
                }
            }
            if (isItem(compound)) {
                removed += stripComponents(compound.getCompound("components"));
            }
        } else if (tag instanceof ListTag list) {
            for (Tag child : list) {
                removed += strip(child);
            }
        }
        return removed;
    }

    private static boolean isItem(CompoundTag tag) {
        return tag.contains("id", Tag.TAG_STRING) && tag.contains("components", Tag.TAG_COMPOUND);
    }

    private static int stripComponents(CompoundTag components) {
        int removed = 0;
        for (String key : new ArrayList<>(components.getAllKeys())) {
            if (!KEEP.contains(key.startsWith("!") ? key.substring(1) : key) && hasUuid(components.get(key))) {
                components.remove(key);
                removed++;
            }
        }
        return removed;
    }

    /** True when {@code tag} holds a UUID anywhere (as 4 ints, or as text). */
    static boolean hasUuid(Tag tag) {
        if (tag instanceof IntArrayTag ints) {
            return ints.size() == 4;
        }
        if (tag instanceof StringTag text) {
            return UUID_TEXT.matcher(text.getAsString()).find();
        }
        if (tag instanceof CompoundTag compound) {
            for (String key : compound.getAllKeys()) {
                if (hasUuid(compound.get(key))) {
                    return true;
                }
            }
            return false;
        }
        if (tag instanceof ListTag list) {
            for (Tag child : list) {
                if (hasUuid(child)) {
                    return true;
                }
            }
        }
        return false;
    }
}
