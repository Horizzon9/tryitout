package com.ufuk.tryitout.testworld;

import com.ufuk.tryitout.TryItOut;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Per-player session files under {@code <world>/tryitout/}: {@code sessions/<uuid>.dat} holds the state
 * and the saved real profile (written with {@link AtomicFiles} before any swap), {@code slots.dat} the area
 * slot of every owner. All writes go through one background thread, in order: {@link #save} waits for its write
 * (the swaps), {@link #saveSoon} does not (room settings), so the server thread does not stand still for the disk.
 */
public final class SessionStore {
    private static final OrderedWriter WRITER = new OrderedWriter("TryItOut sessions");
    private final Path root;

    public SessionStore(MinecraftServer server) {
        this.root = server.getWorldPath(LevelResource.ROOT).resolve("tryitout");
    }

    /** Saved state of one player. {@code real} is the full real player NBT (empty while REAL). */
    public record Session(SessionState state, int slot, CompoundTag real, String realDimension,
            double x, double y, double z, float yaw, float pitch, CompoundTag room) {
        public Session withState(SessionState next) {
            return new Session(next, slot, real, realDimension, x, y, z, yaw, pitch, room);
        }

        /** Floor size of the room (falls back to the configured area size). */
        public int size() {
            int size = room.getInt("Size");
            return size > 0 ? size : Math.min(25, TestServerConfig.get().areaSize);
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("State", state.name());
            tag.putInt("Slot", slot);
            tag.put("Real", real);
            tag.putString("RealDimension", realDimension);
            tag.putDouble("X", x);
            tag.putDouble("Y", y);
            tag.putDouble("Z", z);
            tag.putFloat("Yaw", yaw);
            tag.putFloat("Pitch", pitch);
            tag.put("Room", room);
            return tag;
        }

        static Session fromTag(CompoundTag tag) {
            return new Session(SessionState.byName(tag.getString("State")), tag.getInt("Slot"),
                    tag.getCompound("Real"), tag.getString("RealDimension"), tag.getDouble("X"),
                    tag.getDouble("Y"), tag.getDouble("Z"), tag.getFloat("Yaw"), tag.getFloat("Pitch"),
                    tag.getCompound("Room"));
        }
    }

    private Path sessionFile(UUID player) {
        return root.resolve("sessions").resolve(player + ".dat");
    }

    /** The player's session on disk; empty when there is none. Fails when the file is there but stays locked. */
    public Optional<Session> load(UUID player) throws IOException {
        return WRITER.call(() -> AtomicFiles.read(sessionFile(player), data -> Session.fromTag(readTag(data))));
    }

    /** Writes the session and returns when it is on disk. */
    public void save(UUID player, Session session) throws IOException {
        byte[] data = writeTag(session.toTag());
        WRITER.call(() -> {
            AtomicFiles.write(sessionFile(player), data);
            return null;
        });
    }

    /** Writes the session in the background (a change that may be lost in a crash: room settings, body damage). */
    public void saveSoon(UUID player, Session session) {
        CompoundTag copy = session.toTag().copy(); // the live tags may change while this is written
        WRITER.later(() -> {
            try {
                AtomicFiles.write(sessionFile(player), writeTag(copy));
            } catch (IOException | RuntimeException e) {
                TryItOut.LOGGER.warn("TryItOut: could not save the test session of {}", player, e);
            }
        });
    }

    /**
     * The session is over: the file says REAL and its backup goes too. The backup would be the state before, with
     * the old real profile in it, which must never be applied again.
     */
    public void finish(UUID player, Session done) throws IOException {
        byte[] data = writeTag(done.toTag());
        WRITER.call(() -> {
            AtomicFiles.write(sessionFile(player), data);
            AtomicFiles.retry(() -> Files.deleteIfExists(AtomicFiles.backup(sessionFile(player))));
            return null;
        });
    }

    /**
     * The real profile an older TryItOut version may have left behind: it could close a session on disk while the
     * player file still held the test character. That version kept the state before as the backup.
     */
    public Optional<Session> leftover(UUID player) {
        Path backup = AtomicFiles.backup(sessionFile(player));
        try {
            if (!Files.exists(backup)) {
                return Optional.empty();
            }
            Session session = WRITER.call(() -> Session.fromTag(readTag(Files.readAllBytes(backup))));
            return session.state().needsRecovery() && !session.real().isEmpty() ? Optional.of(session)
                    : Optional.empty();
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    /** Finishes the queued writes. */
    static void drain() {
        WRITER.drain();
    }

    /** Area slot of {@code owner}; a new one is taken (and saved) the first time. */
    public int slotFor(UUID owner) throws IOException {
        Path file = root.resolve("slots.dat");
        CompoundTag slots = AtomicFiles.read(file, SessionStore::readTag).orElseGet(CompoundTag::new);
        String key = owner.toString();
        if (slots.contains(key)) {
            return slots.getInt(key);
        }
        List<Integer> taken = new ArrayList<>();
        for (String other : slots.getAllKeys()) {
            taken.add(slots.getInt(other));
        }
        int slot = SlotAllocator.lowestFree(taken);
        slots.putInt(key, slot);
        AtomicFiles.write(file, writeTag(slots));
        return slot;
    }

    private static CompoundTag readTag(byte[] data) throws IOException {
        return NbtIo.readCompressed(new ByteArrayInputStream(data), NbtAccounter.unlimitedHeap());
    }

    private static byte[] writeTag(CompoundTag tag) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        NbtIo.writeCompressed(tag, out);
        return out.toByteArray();
    }
}
