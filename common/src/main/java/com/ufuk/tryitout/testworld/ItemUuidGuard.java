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
 * <p>The same goes for components that hold a position in another dimension (a remote, a wireless terminal or a
 * linking card bound to a block in the real world): written as {@code {dimension: "ns:path", pos: [I; x, y, z]}}
 * (vanilla's GlobalPos format) or with {@code dim}/{@code level}/{@code world} and {@code x, y, z}. Links to the test
 * dimension itself stay, so tools bound inside the test world keep working. Vanilla's lodestone compass is kept.
 *
 * <p>Works on saved item NBT ({@code {id, count, components}}), anywhere in a tag: items inside containers, bundles
 * and modded components are cleaned first, so a shulker box keeps its other contents.
 */
public final class ItemUuidGuard {
    /** Components whose UUIDs or positions are not storage links. */
    private static final List<String> KEEP = List.of("minecraft:profile", "minecraft:lodestone_tracker");
    private static final Pattern UUID_TEXT =
            Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private ItemUuidGuard() {
    }

    /** Cleans every item found in {@code tag} in place; returns how many components were removed. */
    public static int strip(Tag tag) {
        return strip(tag, true);
    }

    /**
     * Like {@link #strip} but only cuts links to positions in other dimensions, keeping storage ids: for saves made
     * after storage ids were already cut, whose backpacks were created inside the test world.
     */
    public static int stripRemoteLinks(Tag tag) {
        return strip(tag, false);
    }

    private static int strip(Tag tag, boolean uuids) {
        int removed = 0;
        if (tag instanceof CompoundTag compound) {
            for (String key : new ArrayList<>(compound.getAllKeys())) {
                Tag child = compound.get(key);
                if (child != null) {
                    removed += strip(child, uuids);
                }
            }
            if (isItem(compound)) {
                removed += stripComponents(compound.getCompound("components"), uuids);
            }
        } else if (tag instanceof ListTag list) {
            for (Tag child : list) {
                removed += strip(child, uuids);
            }
        }
        return removed;
    }

    private static boolean isItem(CompoundTag tag) {
        return tag.contains("id", Tag.TAG_STRING) && tag.contains("components", Tag.TAG_COMPOUND);
    }

    private static int stripComponents(CompoundTag components, boolean uuids) {
        int removed = 0;
        for (String key : new ArrayList<>(components.getAllKeys())) {
            Tag value = components.get(key);
            boolean link = uuids && hasUuid(value) || hasRemoteLink(value);
            if (link && !KEEP.contains(key.startsWith("!") ? key.substring(1) : key)) {
                components.remove(key);
                removed++;
            }
        }
        return removed;
    }

    private static final List<String> DIMENSION_KEYS = List.of("dimension", "Dimension", "dim", "Dim", "level",
            "world");

    /** True when {@code tag} holds, anywhere, a position in a dimension other than the test world. */
    static boolean hasRemoteLink(Tag tag) {
        if (tag instanceof CompoundTag compound) {
            if (isRemotePosition(compound)) {
                return true;
            }
            for (String key : compound.getAllKeys()) {
                if (hasRemoteLink(compound.get(key))) {
                    return true;
                }
            }
            return false;
        }
        if (tag instanceof ListTag list) {
            for (Tag child : list) {
                if (hasRemoteLink(child)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isRemotePosition(CompoundTag compound) {
        boolean realDimension = false;
        for (String key : DIMENSION_KEYS) {
            if (compound.contains(key, Tag.TAG_STRING) && BoundaryRule.isRealDimension(compound.getString(key))) {
                realDimension = true;
                break;
            }
        }
        if (!realDimension) {
            return false;
        }
        Tag pos = compound.get("pos");
        if (pos == null) {
            pos = compound.get("Pos");
        }
        if (pos instanceof IntArrayTag ints && ints.size() == 3) {
            return true;
        }
        if (pos instanceof CompoundTag nested && hasXyz(nested)) {
            return true;
        }
        return hasXyz(compound);
    }

    private static boolean hasXyz(CompoundTag tag) {
        return tag.contains("x", Tag.TAG_ANY_NUMERIC) && tag.contains("y", Tag.TAG_ANY_NUMERIC)
                && tag.contains("z", Tag.TAG_ANY_NUMERIC)
                || tag.contains("X", Tag.TAG_ANY_NUMERIC) && tag.contains("Y", Tag.TAG_ANY_NUMERIC)
                && tag.contains("Z", Tag.TAG_ANY_NUMERIC);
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
