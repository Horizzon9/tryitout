package com.ufuk.tryitout.testworld;

import com.ufuk.tryitout.TryItOut;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Every chunk of the test dimension where any block changed, per area slot: by players, explosions, flowing fluids,
 * pistons, machines, other mods, guests... A reset or leaving clears all of them, so nothing built or left anywhere
 * in the slot's region (inside or outside the border, unlimited or not) survives. Kept in memory and written now and
 * then to a small file of its own ({@code <world>/tryitout/dirty/slot<N>.dat}) on a background thread, so a crash
 * does not forget them and the server thread never waits for the disk (writing the whole session file there every
 * few seconds made the test world stutter). Saved test worlds also use the list (blocks outside the border box).
 */
public final class TestDirtyChunks {
    /** Room setting: the slot's changed chunks (long array of chunk positions). */
    static final String KEY = "DirtyChunks";
    private static final Map<Integer, LongOpenHashSet> bySlot = new HashMap<>();
    /** Depth of our own clearing: those block changes are not recorded. */
    private static int quiet;
    /** Size of each slot's set when it was last written to disk. */
    private static final Map<Integer, Integer> written = new HashMap<>();
    /** One background writer: writes happen in order, the last snapshot wins. */
    private static final java.util.concurrent.ExecutorService WRITER =
            java.util.concurrent.Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "TryItOut dirty chunks");
                thread.setDaemon(true);
                return thread;
            });

    private TestDirtyChunks() {
    }

    /** Slot whose region holds block x / z ({@link TestArea#forSlot}: centres at slot × SPACING + 8, z = 8). */
    static int slotOf(double x) {
        return Math.floorDiv((int) Math.floor(x) - 8 + TestArea.SPACING / 2, TestArea.SPACING);
    }

    static boolean inRegion(int slot, double x, double z) {
        return slotOf(x) == slot && Math.abs(z - 8) < TestArea.SPACING / 2.0;
    }

    /** Called for every block change of every chunk (cheap unless it is the test dimension's server side). */
    public static void mark(Level level, BlockPos pos) {
        if (quiet > 0 || level.isClientSide() || !TestWorld.isTestWorld(level)
                || Math.abs(pos.getZ() - 8) >= TestArea.SPACING / 2) {
            return;
        }
        long chunk = ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == lastChunk) {
            return; // machines and fluids change the same chunk again and again
        }
        bySlot.computeIfAbsent(slotOf(pos.getX()), s -> new LongOpenHashSet()).add(chunk);
        lastChunk = chunk;
    }

    /** Last chunk recorded by {@link #mark} (reset whenever a slot's list is cleared). */
    private static long lastChunk = Long.MIN_VALUE;

    private static java.nio.file.Path file(net.minecraft.server.MinecraftServer server, int slot) {
        return server.getWorldPath(LevelResource.ROOT).resolve("tryitout").resolve("dirty")
                .resolve("slot" + slot + ".dat");
    }

    /** Writes the slot's list in the background when it grew since the last write (cheap on the server thread). */
    static void persist(net.minecraft.server.MinecraftServer server, int slot) {
        LongOpenHashSet set = bySlot.get(slot);
        if (set == null || set.isEmpty() || written.getOrDefault(slot, 0) == set.size()) {
            return;
        }
        written.put(slot, set.size());
        long[] snapshot = set.toLongArray();
        java.nio.file.Path path = file(server, slot);
        WRITER.execute(() -> {
            try {
                long[] merged = snapshot;
                java.util.Optional<long[]> old = readFile(path);
                if (old.isPresent()) {
                    LongOpenHashSet union = new LongOpenHashSet(snapshot);
                    for (long chunk : old.get()) {
                        union.add(chunk);
                    }
                    merged = union.toLongArray();
                }
                CompoundTag tag = new CompoundTag();
                tag.putLongArray(KEY, merged);
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                net.minecraft.nbt.NbtIo.writeCompressed(tag, out);
                java.nio.file.Files.createDirectories(path.getParent());
                AtomicFiles.write(path, out.toByteArray());
            } catch (java.io.IOException | RuntimeException e) {
                TryItOut.LOGGER.warn("TryItOut: could not write the changed chunks of test slot {}", slot, e);
            }
        });
    }

    private static java.util.Optional<long[]> readFile(java.nio.file.Path path) {
        if (!java.nio.file.Files.exists(path)) {
            return java.util.Optional.empty();
        }
        return AtomicFiles.read(path, data -> net.minecraft.nbt.NbtIo.readCompressed(
                new java.io.ByteArrayInputStream(data), net.minecraft.nbt.NbtAccounter.unlimitedHeap()))
                .map(tag -> tag.getLongArray(KEY));
    }

    /** Every chunk of the slot that changed (memory, the file, and an older room list), for saving. */
    static LongOpenHashSet chunks(net.minecraft.server.MinecraftServer server, int slot, CompoundTag room) {
        LongOpenHashSet chunks = new LongOpenHashSet();
        LongOpenHashSet live = bySlot.get(slot);
        if (live != null) {
            chunks.addAll(live);
        }
        readFile(file(server, slot)).ifPresent(old -> {
            for (long chunk : old) {
                chunks.add(chunk);
            }
        });
        if (room != null) {
            for (long chunk : room.getLongArray(KEY)) {
                chunks.add(chunk);
            }
        }
        return chunks;
    }

    /**
     * Clears every changed chunk of the slot (all non-empty sections, block entities first) and every entity left
     * in the slot's region (players excepted), then forgets them. The area itself is rebuilt by the caller.
     */
    static void clear(ServerLevel level, int slot, CompoundTag room) {
        LongOpenHashSet chunks = chunks(level.getServer(), slot, room);
        bySlot.remove(slot);
        lastChunk = Long.MIN_VALUE;
        written.remove(slot);
        if (room != null) {
            room.remove(KEY);
        }
        java.nio.file.Path path = file(level.getServer(), slot);
        WRITER.execute(() -> { // after any write still queued
            try {
                java.nio.file.Files.deleteIfExists(path);
                java.nio.file.Files.deleteIfExists(AtomicFiles.backup(path));
            } catch (java.io.IOException e) {
                TryItOut.LOGGER.warn("TryItOut: could not delete {}", path, e);
            }
        });
        quiet++;
        try {
            int done = 0;
            for (long chunk : chunks) {
                int cx = ChunkPos.getX(chunk);
                int cz = ChunkPos.getZ(chunk);
                if (slotOf(cx * 16 + 8) != slot) {
                    continue; // never another slot's ground
                }
                TestAreaBuilder.clearColumns(level, cx * 16, cz * 16, cx * 16 + 15, cz * 16 + 15);
                done++;
            }
            List<Entity> loose = new ArrayList<>();
            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof Player) && inRegion(slot, entity.getX(), entity.getZ())) {
                    loose.add(entity);
                }
            }
            loose.forEach(TestDummies::discard);
            if (done > 0 || !loose.isEmpty()) {
                TryItOut.LOGGER.info("TryItOut: cleared {} changed chunks and {} entities of test slot {}", done,
                        loose.size(), slot);
            }
        } finally {
            quiet--;
            bySlot.remove(slot); // what the clearing itself touched is not kept
            lastChunk = Long.MIN_VALUE;
        }
    }

    /** Runs our own building without recording it (it is rebuilt from settings anyway). */
    static void quietly(Runnable action) {
        quiet++;
        try {
            action.run();
        } finally {
            quiet--;
        }
    }

    static void onServerStopped() {
        bySlot.clear();
        lastChunk = Long.MIN_VALUE;
        written.clear();
        quiet = 0;
    }
}
