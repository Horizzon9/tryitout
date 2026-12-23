package com.ufuk.tryitout.testworld;

import com.ufuk.tryitout.TryItOut;
import dev.architectury.platform.Platform;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * World-wide mod data that {@link TestShadowData} cannot redirect because the mod keeps it in fields of its own (a
 * frequency manager, a train manager, a queue). Each such field has a second value for the test world; whenever the
 * server's code switches between the test world and the rest ({@link TestBoundary}), the two are exchanged. The mod
 * works on both sides, without either side seeing the other's contents.
 *
 * <p>What to exchange is defined per mod ({@link #register}) and looked up by reflection once per server start. A mod
 * version that looks different is reported in the log and left as it is.
 */
public final class TestSwaps {
    private static final int MAX_FAILURES = 20;

    /** Work of one mod, run for the test world. */
    @FunctionalInterface
    public interface Step {
        void run(MinecraftServer server) throws Exception;
    }

    /** Runs for the world a player is about to leave, while the old profile is still on. */
    @FunctionalInterface
    public interface Leave {
        void run(ServerPlayer player) throws Exception;
    }

    /** Says what a mod keeps where. Runs for the real world, once per server start. */
    @FunctionalInterface
    public interface Definition {
        void define(Mod mod, MinecraftServer server) throws Exception;
    }

    private abstract static class Slot {
        private boolean swapped;

        abstract void exchange() throws IllegalAccessException;

        /** Idempotent: puts the test world's value in, or the real one back. */
        final void set(boolean toTest) {
            if (swapped == toTest) {
                return;
            }
            try {
                exchange();
                swapped = toTest;
            } catch (IllegalAccessException | RuntimeException e) {
                TryItOut.LOGGER.error("TryItOut: could not exchange {}", this, e);
            }
        }
    }

    private static final class FieldSlot extends Slot {
        private final Field field;
        private final Object owner;
        private Object other;

        FieldSlot(Field field, Object owner, Object other) {
            this.field = field;
            this.owner = owner;
            this.other = other;
        }

        @Override
        void exchange() throws IllegalAccessException {
            Object value = field.get(owner);
            field.set(owner, other);
            other = value;
        }

        @Override
        public String toString() {
            return field.toString();
        }
    }

    /** A final map cannot be replaced: its contents are exchanged. */
    private static final class MapSlot extends Slot {
        private final String name;
        private final Map<Object, Object> live;
        private Map<Object, Object> other;

        MapSlot(String name, Map<Object, Object> live, Map<Object, Object> other) {
            this.name = name;
            this.live = live;
            this.other = other;
        }

        @Override
        void exchange() {
            if (live.isEmpty() && other.isEmpty()) {
                return;
            }
            Map<Object, Object> now = new LinkedHashMap<>(live);
            live.clear();
            live.putAll(other);
            other = now;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private static final class CollectionSlot extends Slot {
        private final String name;
        private final Collection<Object> live;
        private Collection<Object> other;

        CollectionSlot(String name, Collection<Object> live, Collection<Object> other) {
            this.name = name;
            this.live = live;
            this.other = other;
        }

        @Override
        void exchange() {
            if (live.isEmpty() && other.isEmpty()) {
                return;
            }
            Collection<Object> now = new ArrayList<>(live);
            live.clear();
            live.addAll(other);
            other = now;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    /** One mod's exchanged fields and the work it needs for the test world. */
    public static final class Mod {
        private final String id;
        private final List<Slot> slots = new ArrayList<>();
        private Step start;
        private Step tick;
        private Leave leave;
        private int failures;

        private Mod(String id) {
            this.id = id;
        }

        /**
         * Exchanges one field ({@code owner} null: a static one). A final map or collection has its contents
         * exchanged instead; {@code testValue} is then what the test world starts with.
         */
        @SuppressWarnings("unchecked")
        public void field(Field field, Object owner, Object testValue) throws IllegalAccessException {
            field.setAccessible(true);
            if (!Modifier.isFinal(field.getModifiers())) {
                field.set(owner, field.get(owner)); // fails here, not in the middle of a swap
                slots.add(new FieldSlot(field, owner, testValue));
                return;
            }
            Object live = field.get(owner);
            if (live instanceof Map<?, ?> map) {
                slots.add(mapSlot(field.toString(), (Map<Object, Object>) map, (Map<Object, Object>) testValue));
            } else if (live instanceof Collection<?> collection) {
                List<Object> now = new ArrayList<>(collection);
                collection.clear();
                ((Collection<Object>) collection).addAll(now);
                slots.add(new CollectionSlot(field.toString(), (Collection<Object>) collection,
                        (Collection<Object>) testValue));
            } else {
                throw new IllegalArgumentException("cannot exchange " + field);
            }
        }

        /** Exchanges every field of {@code live} that can change with the one of {@code twin}, a fresh object. */
        public void twin(Object live, Object twin) throws IllegalAccessException {
            for (Class<?> type = live.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
                for (Field field : type.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers()) && !Modifier.isFinal(field.getModifiers())) {
                        field.setAccessible(true);
                        field(field, live, field.get(twin));
                    }
                }
            }
        }

        /** Runs once for the test world after the fields are in place: load the test world's data. */
        public void onStart(Step step) {
            start = step;
        }

        /** Runs every tick for the test world while someone is in it: what the mod only does for the real world. */
        public void onTick(Step step) {
            tick = step;
        }

        /** Runs when a player enters or leaves the test world, before the profile is exchanged. */
        public void onLeave(Leave step) {
            leave = step;
        }
    }

    private static final Map<String, Definition> DEFINITIONS = new LinkedHashMap<>();
    private static final List<Mod> MODS = new ArrayList<>();
    /** Flat list of all slots: walked on every switch. */
    private static final List<Slot> SLOTS = new ArrayList<>();

    private TestSwaps() {
    }

    public static void register(String modId, Definition definition) {
        DEFINITIONS.put(modId, definition);
    }

    static void bind(MinecraftServer server) {
        ServerLevel testLevel = server.getLevel(TestWorld.DIMENSION);
        if (testLevel == null) {
            return;
        }
        DEFINITIONS.forEach((id, definition) -> {
            if (!Platform.isModLoaded(id)) {
                return;
            }
            Mod mod = new Mod(id);
            try {
                definition.define(mod, server);
            } catch (Exception | LinkageError e) {
                TryItOut.LOGGER.error("TryItOut: this version of {} is not known: its world-wide storage is NOT separate"
                        + " in the test world", id, e);
                return;
            }
            MODS.add(mod);
            SLOTS.addAll(mod.slots);
        });
        if (MODS.isEmpty()) {
            return;
        }
        TestBoundary.run(testLevel, () -> {
            for (Mod mod : MODS) {
                step(mod, mod.start, server);
            }
        });
        TryItOut.LOGGER.info("TryItOut: separate test world storage for {}",
                MODS.stream().map(mod -> mod.id).toList());
    }

    /** Server stopped; {@link TestBoundary#reset} has put the real values back. */
    static void unbind() {
        switched(false);
        MODS.clear();
        SLOTS.clear();
    }

    /** A static map found by {@link TestShadowData}: its contents belong to one world. */
    static void addContents(Field field, Map<Object, Object> live) {
        for (Slot slot : SLOTS) {
            if (slot instanceof MapSlot known && known.live == live) {
                return;
            }
        }
        Slot slot = mapSlot(field.toString(), live, new LinkedHashMap<>());
        SLOTS.add(slot);
        slot.set(TestBoundary.isTest());
    }

    private static MapSlot mapSlot(String name, Map<Object, Object> live, Map<Object, Object> testValue) {
        Map<Object, Object> now = new LinkedHashMap<>(live);
        live.clear(); // a read-only map fails here, before anything depends on it
        live.putAll(now);
        return new MapSlot(name, live, testValue);
    }

    static void switched(boolean toTest) {
        for (int i = 0; i < SLOTS.size(); i++) {
            SLOTS.get(i).set(toTest);
        }
    }

    /** End of the server tick: the mods' own work for the test world's data. */
    static void tick(MinecraftServer server) {
        ServerLevel testLevel = MODS.isEmpty() || !TestSessions.anyActive() ? null
                : server.getLevel(TestWorld.DIMENSION);
        if (testLevel == null) {
            return;
        }
        TestBoundary.run(testLevel, () -> {
            for (Mod mod : MODS) {
                step(mod, mod.tick, server);
            }
        });
    }

    /** {@code player} is about to get the other profile: their unfinished work on this side ends here. */
    static void leaving(ServerPlayer player) {
        for (Mod mod : MODS) {
            if (mod.leave != null) {
                try {
                    mod.leave.run(player);
                } catch (Exception | LinkageError e) {
                    TryItOut.LOGGER.error("TryItOut: could not end the work of {} for {}", mod.id,
                            player.getGameProfile().getName(), e);
                }
            }
        }
    }

    private static void step(Mod mod, Step step, MinecraftServer server) {
        if (step == null || mod.failures >= MAX_FAILURES) {
            return;
        }
        try {
            step.run(server);
        } catch (Exception | LinkageError e) {
            mod.failures++;
            if (mod.failures == 1 || mod.failures == MAX_FAILURES) {
                TryItOut.LOGGER.error("TryItOut: {} does not run for the test world{}", mod.id,
                        mod.failures == MAX_FAILURES ? " (given up until the next server start)" : "", e);
            }
        }
    }
}
