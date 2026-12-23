package com.ufuk.tryitout.testworld;

import com.ufuk.tryitout.TryItOut;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

/**
 * The test world's own copy of every mod's world-wide data. Mods keep storage shared by frequency, channel, owner or
 * id (ender drawers, backpack contents, disks, wireless networks...) in the overworld's saved data, so an item put in
 * on one side of the border would come out on the other. While code runs for the test world
 * ({@link TestBoundary#inTest}), the overworld's data storage answers with a second copy, kept in the test
 * dimension's data folder: the blocks work, but only among themselves.
 *
 * <p>Mods that remember their data object in a field are handled by identity: when the code switches to the test
 * world, a field that holds the real object gets the test copy, and the real one back afterwards. A field that was
 * empty and got the test copy is emptied again. So the real world never sees the copy and never loses its own data.
 *
 * <p>Some data classes keep their contents in a static map (backpack mods, by item id): both copies would share it.
 * The contents of such a map are exchanged together with the fields ({@link TestSwaps#addContents}).
 */
public final class TestShadowData {
    public static final String PREFIX = "tryitout_shadow_";
    private static final Set<String> VANILLA = Set.of("raids", "raids_end", "chunks", "random_sequences",
            "scoreboard", "idcounts");
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    /** One saved data name mods asked the overworld for, and the fields that may remember its object. */
    private static final class Entry {
        final String name;
        final SavedData.Factory<?> factory;
        final List<Holder> holders = new ArrayList<>();

        Entry(String name, SavedData.Factory<?> factory) {
            this.name = name;
            this.factory = factory;
        }
    }

    /** A field (static, or of a mod's singleton object) that can hold the data object. */
    private static final class Holder {
        final Field field;
        final Object owner;
        Object real;

        Holder(Field field, Object owner) {
            this.field = field;
            this.owner = owner;
        }
    }

    private static final Map<String, Entry> ENTRIES = new HashMap<>();
    private static final List<Entry> WITH_HOLDERS = new ArrayList<>();
    private static final List<Entry> NOT_LOADED_YET = new ArrayList<>();
    private static final Set<String> WARNED = new HashSet<>();
    private static MinecraftServer server;
    private static DimensionDataStorage overworld;
    private static DimensionDataStorage test;

    private TestShadowData() {
    }

    static void bind(MinecraftServer started) {
        ServerLevel testLevel = started.getLevel(TestWorld.DIMENSION);
        server = started;
        overworld = started.overworld().getDataStorage();
        test = testLevel == null ? null : testLevel.getDataStorage();
    }

    static void unbind() {
        server = null;
        overworld = null;
        test = null;
        ENTRIES.clear();
        WITH_HOLDERS.clear();
        NOT_LOADED_YET.clear();
        WARNED.clear();
    }

    /** The storage to ask instead of {@code asked}, or null to go on as usual. Runs on every saved data access. */
    public static DimensionDataStorage redirect(DimensionDataStorage asked, String name) {
        return asked == overworld && test != null && TestBoundary.inTest() && !isVanilla(name) ? test : null;
    }

    public static String shadowName(String name) {
        return PREFIX + name;
    }

    /** Some mods save in a subfolder they make themselves; the copy's folder has another name. */
    public static void makeFolder(java.io.File dataFolder, String shadowName) {
        if (shadowName.indexOf('/') >= 0 || shadowName.indexOf('\\') >= 0) {
            java.io.File folder = new java.io.File(dataFolder, shadowName + ".dat").getParentFile();
            if (!folder.isDirectory() && !folder.mkdirs() && WARNED.add(folder.getPath())) {
                TryItOut.LOGGER.warn("TryItOut: could not create {}", folder);
            }
        }
    }

    /** First request for a name: remember how it is made and which fields may keep the object. */
    public static void seen(DimensionDataStorage asked, SavedData.Factory<?> factory, String name,
            boolean orCreate) {
        if (factory == null || ENTRIES.containsKey(name) || isVanilla(name)
                || (overworld != null && asked != overworld) || !TestBoundary.onServerThread()) {
            return;
        }
        if (factory.constructor() != null && isPlatform(factory.constructor().getClass().getName())) {
            return;
        }
        Entry entry = new Entry(name, factory);
        ENTRIES.put(name, entry);
        Set<Class<?>> callers = WALKER.walk(frames -> {
            Set<Class<?>> found = new LinkedHashSet<>();
            frames.map(StackWalker.StackFrame::getDeclaringClass).filter(type -> !isPlatform(type.getName()))
                    .limit(12).forEach(type -> {
                        for (Class<?> c = type; c != null; c = c.getEnclosingClass()) {
                            found.add(c);
                        }
                    });
            return found;
        });
        for (Class<?> type : callers) {
            collect(entry, type);
        }
        NOT_LOADED_YET.add(entry);
        if (!entry.holders.isEmpty()) {
            WITH_HOLDERS.add(entry);
        }
        if (server != null && TestBoundary.inTest()) {
            // The first one to ask is the test world. The real object is loaded first, for the real world: only then
            // is the data class known, and where it keeps its contents.
            TestBoundary.run(server.overworld(), () -> loadReal(asked, factory, name, orCreate));
        }
    }

    private static <T extends SavedData> void loadReal(DimensionDataStorage storage, SavedData.Factory<T> factory,
            String name, boolean orCreate) {
        if (orCreate) {
            storage.computeIfAbsent(factory, name);
        } else {
            storage.get(factory, name);
        }
    }

    /** The class of a data object often keeps it itself ("private static MyData instance"). */
    private static void searchOwnClasses() {
        NOT_LOADED_YET.removeIf(entry -> {
            SavedData data = stored(overworld, entry.name);
            if (data == null) {
                return false;
            }
            int before = entry.holders.size();
            for (Class<?> c = data.getClass(); c != null && c != SavedData.class; c = c.getSuperclass()) {
                collect(entry, c);
                if (c.getEnclosingClass() != null) {
                    collect(entry, c.getEnclosingClass());
                }
            }
            if (before == 0 && !entry.holders.isEmpty()) {
                WITH_HOLDERS.add(entry);
            }
            return true;
        });
    }

    private static void collect(Entry entry, Class<?> type) {
        try {
            for (Field field : type.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                if (SavedData.class.isAssignableFrom(field.getType())) {
                    add(entry, field, null);
                } else if (SavedData.class.isAssignableFrom(type) && isKeyedById(field)) {
                    field.setAccessible(true);
                    addContents(field);
                } else if (field.getType() == type) {
                    // A singleton object of the calling class: its own fields may keep the data.
                    field.setAccessible(true);
                    Object singleton = field.get(null);
                    if (singleton == null) {
                        continue;
                    }
                    for (Field inner : type.getDeclaredFields()) {
                        if (!Modifier.isStatic(inner.getModifiers())
                                && SavedData.class.isAssignableFrom(inner.getType())) {
                            add(entry, inner, singleton);
                        }
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            TryItOut.LOGGER.debug("TryItOut: cannot look into {} for saved data {}", type.getName(), entry.name, e);
        }
    }

    /** A static map from UUIDs is never a constant table: it holds the data itself. */
    private static boolean isKeyedById(Field field) {
        return Map.class.isAssignableFrom(field.getType())
                && field.getGenericType() instanceof java.lang.reflect.ParameterizedType generic
                && generic.getActualTypeArguments()[0] == UUID.class;
    }

    @SuppressWarnings("unchecked")
    private static void addContents(Field field) throws IllegalAccessException {
        if (field.get(null) instanceof Map<?, ?> map) {
            TestSwaps.addContents(field, (Map<Object, Object>) map);
        }
    }

    private static void add(Entry entry, Field field, Object owner) {
        for (Holder known : entry.holders) {
            if (known.field.equals(field) && known.owner == owner) {
                return;
            }
        }
        field.setAccessible(true);
        entry.holders.add(new Holder(field, owner));
    }

    /** The code that runs from here on runs for the test world ({@code true}) or no longer does. */
    static void switched(boolean toTest) {
        if (test == null) {
            return;
        }
        if (toTest && !NOT_LOADED_YET.isEmpty()) {
            searchOwnClasses();
        }
        for (int i = 0; i < WITH_HOLDERS.size(); i++) {
            Entry entry = WITH_HOLDERS.get(i);
            for (int j = 0; j < entry.holders.size(); j++) {
                try {
                    if (toTest) {
                        toTest(entry, entry.holders.get(j));
                    } else {
                        toReal(entry, entry.holders.get(j));
                    }
                } catch (ReflectiveOperationException | RuntimeException | LinkageError | StackOverflowError e) {
                    // Nothing may escape: the switch between the worlds would stop half way.
                    warn(entry, entry.holders.get(j), e);
                }
            }
        }
    }

    private static void toTest(Entry entry, Holder holder) throws ReflectiveOperationException {
        Object value = holder.field.get(holder.owner);
        if (value == null || value != stored(overworld, entry.name)) {
            return; // empty, or something else (a client copy): not ours to touch
        }
        SavedData copy = copyOf(entry, value);
        if (copy == null || copy == value) {
            return;
        }
        holder.field.set(holder.owner, copy);
        holder.real = value;
    }

    private static void toReal(Entry entry, Holder holder) throws ReflectiveOperationException {
        Object value = holder.field.get(holder.owner);
        if (value != null && value == stored(test, shadowName(entry.name))) {
            holder.field.set(holder.owner, holder.real); // the real object, or empty as it was before
        }
        holder.real = null;
    }

    private static SavedData copyOf(Entry entry, Object real) throws ReflectiveOperationException {
        SavedData copy = stored(test, shadowName(entry.name));
        return copy != null ? copy : load(entry, real);
    }

    /**
     * Makes the test copy, from its file if there is one. Some mods do not read into a new object but empty the one in
     * their static field and fill that (You're in Grave Danger): with the real one in it, the real world's data would
     * be gone and the test world's in its place. So the field holds an unused object while the file is read.
     */
    private static SavedData load(Entry entry, Object real) throws ReflectiveOperationException {
        TestSwaps.switched(true); // contents kept in a static map: the file must not be read into the real ones
        List<Holder> holders = List.copyOf(entry.holders);
        Object[] before = new Object[holders.size()];
        for (int i = 0; i < before.length; i++) {
            before[i] = holders.get(i).field.get(holders.get(i).owner);
        }
        try {
            for (int i = 0; i < before.length; i++) {
                if (before[i] == real) {
                    // A field that cannot be set ends this here, before anything is read.
                    holders.get(i).field.set(holders.get(i).owner,
                            entry.factory.constructor() == null ? null : entry.factory.constructor().get());
                }
            }
            return create(entry.factory, shadowName(entry.name));
        } catch (RuntimeException | LinkageError | StackOverflowError e) {
            // An unreadable copy is replaced by an empty one: the test world never works on the real data instead.
            SavedData.Factory<?> factory = entry.factory;
            if (factory.constructor() == null) {
                throw e;
            }
            TryItOut.LOGGER.error("TryItOut: the test world's copy of {} cannot be read and starts empty", entry.name,
                    e);
            SavedData empty = factory.constructor().get();
            test.set(shadowName(entry.name), empty);
            return empty;
        } finally {
            for (int i = 0; i < before.length; i++) {
                if (!Modifier.isFinal(holders.get(i).field.getModifiers())) {
                    holders.get(i).field.set(holders.get(i).owner, before[i]);
                }
            }
        }
    }

    private static <T extends SavedData> T create(SavedData.Factory<T> factory, String name) {
        return test.computeIfAbsent(factory, name);
    }

    private static SavedData stored(DimensionDataStorage storage, String name) {
        return ((com.ufuk.tryitout.mixin.DimensionDataStorageAccessor) storage).tryitout$cache().get(name);
    }

    private static void warn(Entry entry, Holder holder, Throwable e) {
        if (WARNED.add(entry.name + holder.field)) {
            TryItOut.LOGGER.warn("TryItOut: the test world cannot get its own copy of {} (field {})", entry.name,
                    holder.field, e);
        }
    }

    private static boolean isVanilla(String name) {
        return VANILLA.contains(name) || name.startsWith("map_") || name.startsWith("command_storage_")
                || name.startsWith(PREFIX);
    }

    private static boolean isPlatform(String className) {
        return className.startsWith("net.minecraft.") || className.startsWith("com.mojang.")
                || className.startsWith("net.neoforged.") || className.startsWith("net.fabricmc.")
                || className.startsWith("com.ufuk.tryitout.") || className.startsWith("java.")
                || className.startsWith("jdk.") || className.startsWith("com.llamalad7.")
                || className.startsWith("org.spongepowered.");
    }
}
