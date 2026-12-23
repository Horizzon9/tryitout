package com.ufuk.tryitout.testworld;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Saved test worlds: {@code <world>/tryitout/saves/<owner>/<name>.nbt} holds the room settings, the test
 * profile (the test character's inventory and state at that moment) and the area's blocks, block entities and
 * entities (a vanilla structure template, walls and floor included). Only the test profile is stored, never
 * the real one, so loading a save can only ever give things back inside the test world.
 */
final class TestSaves {
    static final int MAX_NAME = 32;
    /** Compressing and writing a big save takes a while: off the server thread. Reads wait for it. */
    private static final OrderedWriter WRITER = new OrderedWriter("TryItOut saves");

    /** Name inside a save file, remembered while the file stays the same (a save can be several megabytes). */
    private record Named(java.nio.file.attribute.FileTime modified, long size, String name) {
    }

    private static final java.util.Map<Path, Named> NAMES = new java.util.HashMap<>();

    private TestSaves() {
    }

    /** Letters, digits, spaces, - and _; trimmed and shortened. Empty when nothing usable is left. */
    static String cleanName(String raw) {
        StringBuilder out = new StringBuilder();
        for (char c : (raw == null ? "" : raw.trim()).toCharArray()) {
            if (Character.isLetterOrDigit(c) || c == ' ' || c == '-' || c == '_') {
                out.append(c);
            }
            if (out.length() >= MAX_NAME) {
                break;
            }
        }
        return out.toString().trim();
    }

    private static Path dir(MinecraftServer server, UUID owner) {
        return server.getWorldPath(LevelResource.ROOT).resolve("tryitout").resolve("saves").resolve(owner.toString());
    }

    /** File name of a save, in lower case: no two saves differing only by case on Windows. */
    static String key(String name) {
        return name.toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    private static Path file(MinecraftServer server, UUID owner, String name) {
        return dir(server, owner).resolve(key(name) + ".nbt");
    }

    static void onServerStopped() {
        WRITER.drain();
        NAMES.clear();
    }

    static List<String> list(MinecraftServer server, UUID owner) {
        List<String> names = new ArrayList<>();
        Path dir = dir(server, owner);
        WRITER.drain();
        if (!Files.isDirectory(dir)) {
            return names;
        }
        try (var files = Files.list(dir)) {
            for (Path path : files.filter(p -> p.getFileName().toString().endsWith(".nbt")).sorted().toList()) {
                String name = nameIn(path);
                if (!name.isEmpty()) {
                    names.add(name);
                }
            }
        } catch (IOException e) {
            com.ufuk.tryitout.TryItOut.LOGGER.warn("TryItOut: could not list the saved test worlds in {}", dir, e);
        }
        return names;
    }

    private static String nameIn(Path path) throws IOException {
        Named known = NAMES.get(path);
        java.nio.file.attribute.FileTime modified = Files.getLastModifiedTime(path);
        long size = Files.size(path);
        if (known == null || known.size() != size || !known.modified().equals(modified)) {
            known = new Named(modified, size, read(path).map(tag -> tag.getString("Name")).orElse(""));
            NAMES.put(path, known);
        }
        return known.name();
    }

    static boolean exists(MinecraftServer server, UUID owner, String name) {
        WRITER.drain();
        return Files.exists(file(server, owner, name));
    }

    /**
     * Box saved with the area: the whole build box inside the border markers (blocks next to and below the
     * floor too, not only the floor square).
     */
    private static BlockPos origin(TestArea area) {
        return new BlockPos(area.buildMinX(), area.buildMinY(), area.buildMinZ());
    }

    private static Vec3i size(TestArea area) {
        return new Vec3i(area.buildMaxX() - area.buildMinX() + 1, area.buildMaxY() - area.buildMinY() + 1,
                area.buildMaxZ() - area.buildMinZ() + 1);
    }

    /** Saves made before the build box held only the floor square + wall ring, from the floor layer up. */
    private static BlockPos legacyOrigin(TestArea area) {
        return new BlockPos(area.minX() - 1, area.floorY(), area.minZ() - 1);
    }

    /** Copies the area now and writes it in the background; {@code done} is told there whether it worked. */
    static void save(MinecraftServer server, UUID owner, String name, CompoundTag room, CompoundTag profile,
            ServerLevel level, TestArea area, long[] changedChunks, int slot, java.util.function.Consumer<Boolean> done) {
        StructureTemplate template = new StructureTemplate();
        // Without air (a 101 area has over a million empty cells): the area is empty when a save is loaded, except
        // for the room itself, so its missing cells are listed.
        template.fillFromWorld(level, origin(area), size(area), true, net.minecraft.world.level.block.Blocks.AIR);
        CompoundTag tag = new CompoundTag();
        tag.putInt("Format", 3);
        // Items in saves made from now on carry only storage ids created in the test world (see ItemUuidGuard).
        tag.putBoolean(UUID_SAFE, true);
        tag.putBoolean(LINK_SAFE, true);
        tag.putString("Name", name);
        tag.put("Room", room.copy());
        tag.put("Profile", profile.copy());
        tag.put("Structure", template.save(new CompoundTag()));
        tag.putLongArray(MISSING, missingRoomCells(level, area, room));
        saveOutside(level, area, changedChunks, slot, tag);
        Path path = file(server, owner, name);
        WRITER.later(() -> {
            boolean written = false;
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                NbtIo.writeCompressed(tag, out);
                AtomicFiles.write(path, out.toByteArray());
                written = true;
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                com.ufuk.tryitout.TryItOut.LOGGER.error("TryItOut: writing the test world save {} failed", path, e);
            }
            done.accept(written);
        });
    }

    /** Floor, wall and ceiling cells that are empty now, relative to the box's corner. */
    private static final String MISSING = "MissingRoomCells";

    private static long[] missingRoomCells(ServerLevel level, TestArea area, CompoundTag room) {
        BlockPos origin = origin(area);
        it.unimi.dsi.fastutil.longs.LongList missing = new it.unimi.dsi.fastutil.longs.LongArrayList();
        for (BlockPos pos : BlockPos.betweenClosed(area.minX(), area.floorY(), area.minZ(), area.maxX(),
                area.floorY(), area.maxZ())) {
            if (level.getBlockState(pos).isAir()) {
                missing.add(pos.subtract(origin).asLong());
            }
        }
        for (BlockPos pos : TestAreaBuilder.structureCells(room, area).keySet()) {
            if (level.getBlockState(pos).isAir()) {
                missing.add(pos.subtract(origin).asLong());
            }
        }
        return missing.toLongArray();
    }

    private static void addPart(ServerLevel level, net.minecraft.nbt.ListTag parts, int x0, int z0, int minY,
            int maxY) {
        if (minY > maxY) {
            return;
        }
        StructureTemplate part = new StructureTemplate();
        part.fillFromWorld(level, new BlockPos(x0, minY, z0), new Vec3i(16, maxY - minY + 1, 16), false,
                net.minecraft.world.level.block.Blocks.AIR);
        CompoundTag entry = new CompoundTag();
        entry.putInt("X", x0);
        entry.putInt("Y", minY);
        entry.putInt("Z", z0);
        entry.put("Structure", part.save(new CompoundTag()));
        parts.add(entry);
    }

    /** Largest number of entities outside the border box a save keeps. */
    private static final int MAX_OUTSIDE_ENTITIES = 300;

    /**
     * Whatever was built outside the border box too (an unlimited area, flowing fluids, explosions...): each changed
     * chunk is kept as its own template, only the height that has blocks and without air (the area is empty when a
     * save is loaded), plus the entities outside the box.
     */
    private static void saveOutside(ServerLevel level, TestArea area, long[] changedChunks, int slot,
            CompoundTag tag) {
        net.minecraft.world.phys.AABB main = new net.minecraft.world.phys.AABB(area.buildMinX(), area.buildMinY(),
                area.buildMinZ(), area.buildMaxX() + 1, area.buildMaxY() + 1, area.buildMaxZ() + 1);
        net.minecraft.nbt.ListTag parts = new net.minecraft.nbt.ListTag();
        for (long chunk : changedChunks) {
            int cx = net.minecraft.world.level.ChunkPos.getX(chunk);
            int cz = net.minecraft.world.level.ChunkPos.getZ(chunk);
            int x0 = cx * 16;
            int z0 = cz * 16;
            if (TestDirtyChunks.slotOf(x0 + 8) != slot) {
                continue;
            }
            boolean insideXZ = x0 >= area.buildMinX() && x0 + 15 <= area.buildMaxX() && z0 >= area.buildMinZ()
                    && z0 + 15 <= area.buildMaxZ();
            net.minecraft.world.level.chunk.LevelChunk column = level.getChunk(cx, cz);
            int minY = Integer.MAX_VALUE;
            int maxY = Integer.MIN_VALUE;
            net.minecraft.world.level.chunk.LevelChunkSection[] sections = column.getSections();
            for (int i = 0; i < sections.length; i++) {
                if (!sections[i].hasOnlyAir()) {
                    int bottom = net.minecraft.core.SectionPos.sectionToBlockCoord(column.getSectionYFromSectionIndex(i));
                    minY = Math.min(minY, bottom);
                    maxY = Math.max(maxY, bottom + 15);
                }
            }
            if (minY > maxY) {
                continue;
            }
            if (insideXZ) {
                // The main template has this column's middle: only what is below and above it.
                addPart(level, parts, x0, z0, minY, Math.min(maxY, area.buildMinY() - 1));
                addPart(level, parts, x0, z0, Math.max(minY, area.buildMaxY() + 1), maxY);
            } else {
                addPart(level, parts, x0, z0, minY, maxY);
            }
        }
        tag.put("Outside", parts);
        net.minecraft.nbt.ListTag entities = new net.minecraft.nbt.ListTag();
        for (net.minecraft.world.entity.Entity entity : level.getAllEntities()) {
            if (entities.size() >= MAX_OUTSIDE_ENTITIES) {
                break;
            }
            if (entity instanceof net.minecraft.world.entity.player.Player || entity.isPassenger()
                    || main.contains(entity.position())
                    || !TestDirtyChunks.inRegion(slot, entity.getX(), entity.getZ())) {
                continue;
            }
            CompoundTag saved = new CompoundTag();
            if (entity.save(saved)) { // with passengers, without players
                entities.add(saved);
            }
        }
        tag.put("OutsideEntities", entities);
    }

    /** Marks saves whose items hold no real storage ids (older versions could copy a real backpack in). */
    private static final String UUID_SAFE = "UuidSafe";
    /** Marks saves whose items hold no links to positions outside the test world (see ItemUuidGuard). */
    private static final String LINK_SAFE = "LinkSafe";

    static java.util.Optional<CompoundTag> load(MinecraftServer server, UUID owner, String name) throws IOException {
        WRITER.drain();
        java.util.Optional<CompoundTag> save = read(file(server, owner, name));
        save.ifPresent(tag -> {
            if (!tag.getBoolean(UUID_SAFE)) {
                // An older save may hold a copy of a real backpack (same storage id): cut every storage link.
                int removed = ItemUuidGuard.strip(tag);
                if (removed > 0) {
                    com.ufuk.tryitout.TryItOut.LOGGER.info(
                            "TryItOut: removed {} storage links from the older save '{}'", removed, name);
                }
            } else if (!tag.getBoolean(LINK_SAFE)) {
                int removed = ItemUuidGuard.stripRemoteLinks(tag);
                if (removed > 0) {
                    com.ufuk.tryitout.TryItOut.LOGGER.info(
                            "TryItOut: removed {} links to other dimensions from the older save '{}'", removed, name);
                }
            }
        });
        return save;
    }

    static void delete(MinecraftServer server, UUID owner, String name) throws IOException {
        Path path = file(server, owner, name);
        WRITER.drain();
        Files.deleteIfExists(path);
        Files.deleteIfExists(AtomicFiles.backup(path));
    }

    /** Puts the saved blocks and entities back into a freshly reset area. */
    static void place(ServerLevel level, TestArea area, CompoundTag save) {
        StructureTemplate template = new StructureTemplate();
        template.load(level.holderLookup(Registries.BLOCK), save.getCompound("Structure"));
        BlockPos origin = save.getInt("Format") >= 2 ? origin(area) : legacyOrigin(area);
        for (long cell : save.getLongArray(MISSING)) {
            level.setBlock(origin.offset(BlockPos.of(cell)),
                    net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        }
        template.placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(), 2);
        for (net.minecraft.nbt.Tag raw : save.getList("Outside", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) raw;
            StructureTemplate part = new StructureTemplate();
            part.load(level.holderLookup(Registries.BLOCK), entry.getCompound("Structure"));
            BlockPos at = new BlockPos(entry.getInt("X"), entry.getInt("Y"), entry.getInt("Z"));
            part.placeInWorld(level, at, at, new StructurePlaceSettings(), level.getRandom(), 2);
        }
        for (net.minecraft.nbt.Tag raw : save.getList("OutsideEntities", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            CompoundTag entityTag = ((CompoundTag) raw).copy();
            removeUuids(entityTag);
            net.minecraft.world.entity.EntityType.loadEntityRecursive(entityTag, level, entity -> {
                level.addFreshEntity(entity);
                return entity;
            });
        }
    }

    /** New entities get new ids (the saved ones may still exist somewhere, and a save can be loaded twice). */
    private static void removeUuids(CompoundTag entity) {
        entity.remove("UUID");
        for (net.minecraft.nbt.Tag passenger : entity.getList("Passengers", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            removeUuids((CompoundTag) passenger);
        }
    }

    private static java.util.Optional<CompoundTag> read(Path path) throws IOException {
        return AtomicFiles.read(path,
                data -> NbtIo.readCompressed(new ByteArrayInputStream(data), NbtAccounter.unlimitedHeap()));
    }
}
