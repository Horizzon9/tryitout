package com.ufuk.tryitout.testworld;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.ufuk.tryitout.TryItOut;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * {@code config/tryitout-server.json}: rules of the server-side test world, set by the server admin (in
 * single player: by the player). Broken or missing values fall back to defaults and the file is rewritten.
 */
public final class TestServerConfig {
    public static final String FILE_NAME = "tryitout-server.json";
    public static final int MIN_AREA = 5;
    public static final int MAX_AREA = 128;
    public static final int MAX_SAVES = 20;
    /** Version of the file layout; older files are brought up to date when read. */
    public static final int CONFIG_VERSION = 4;
    /** areaSize every file written before version 2 had by default (the big 51 / 101 areas did not exist yet). */
    private static final int OLD_DEFAULT_AREA = 25;
    /** The 15 non-default dye colours; Refined Storage 2 registers each coloured block as {@code <colour>_<id>}. */
    private static final List<String> RS2_COLOURS = List.of("white", "orange", "magenta", "yellow", "lime", "pink",
            "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");
    /** Powah registers each of these blocks once per tier as {@code <id>_<tier>} (the creative tier has none). */
    private static final List<String> POWAH_TIERS = List.of("starter", "basic", "hardened", "blazing", "niotic",
            "spirited", "nitro");
    /**
     * Block bans added in version 4. Ids read from each mod's 1.21.1 source (not from an installed jar; see
     * AI_MEMORY.md): Mekanism QIO (one storage per frequency for the whole server), AE2 spatial IO port (writes
     * into the shared spatial storage dimension), Flux Networks (one network per id for the whole server),
     * Tesseract and Functional Storage's ender drawer (frequencies kept in overworld data), XNet's antenna dish
     * (infinite range, also across dimensions), Powah's ender cells / gates (one energy network per owner, kept in
     * overworld data) and player transmitters (charge their bound player in any world), and Refined Storage 2's
     * coloured network transmitters / receivers.
     * Files written before version 4 get these added once; entries the admin removed later stay removed.
     */
    static final List<String> V4_BLOCKS = v4Blocks();
    /** Item bans added in version 4 (see {@link #V4_BLOCKS}). */
    static final List<String> V4_ITEMS = List.of("mekanism:portable_qio_dashboard",
            "refinedstorage:creative_wireless_grid");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static Values current = new Values();

    /** Plain data, read and written by Gson. Defaults are the field initialisers. */
    public static final class Values {
        /** File layout version (missing in files written before 51 / 101 areas existed). */
        public int configVersion;
        /** Shown in the file; ignored when read. */
        public String _note = "restrictCommands: false (default) = every command works in the test world as it does"
                + " outside (normal permissions). true = commands are off unless the world owner turns them on, and"
                + " then only a short list for yourself plus extraCommands (TryItOut cannot guarantee that a mod's"
                + " command only affects the test world: whoever adds one is responsible for it)."
                + " invulnerable: players take no damage in the test world (falling into the void and /kill still"
                + " work). allowDirectJoin: '/tryitout join <player>' (or the list in the game) joins a friend's"
                + " test world without an invitation. autoSaveOnExit: leaving the test world normally saves it as"
                + " 'Auto save' (not counted in saveLimit).";
        /**
         * Largest test world floor (5..128). Players pick 5/7/9/15/25/51/101 inside the test world; sizes above
         * this are not offered. Big areas take a moment to build.
         */
        public int areaSize = 101;
        /** Saved test worlds per player (0..20; 0 = saving off). */
        public int saveLimit = 3;
        /**
         * Whether players may switch their test area to "unlimited" (no border wall; they can still not go further
         * than 4900 blocks from its centre, so areas never meet). Off: the switch is locked in the game.
         */
        public boolean allowUnlimited = true;
        /** Whether owners may invite friends into their test world. */
        public boolean allowFriends = true;
        /**
         * Leaving the test world normally (not by closing the game) saves it as "Auto save" (outside saveLimit,
         * overwritten each time; needs saveLimit above 0).
         */
        public boolean autoSaveOnExit = true;
        /** Players cannot be hurt inside the test world (void and /kill excepted). */
        public boolean invulnerable = true;
        /** Anyone may join a friend's test world directly ({@code /tryitout join}); needs allowFriends. */
        public boolean allowDirectJoin = true;
        /**
         * Off (default): every command works in the test world, with the server's normal permissions. On: commands
         * are off unless the room allows them, then only the built-in simple list (yourself only) + extraCommands.
         */
        public boolean restrictCommands = false;
        /** With restrictCommands: command names allowed on top of the built-in simple list, e.g. "create". */
        public List<String> extraCommands = new ArrayList<>();
        /** Block ids that cannot be placed or used inside the test world (cross-dimension storage and the like). */
        public List<String> bannedBlocks = new ArrayList<>(List.of(
                "enderstorage:ender_chest", "enderstorage:ender_tank",
                "ae2:quantum_link", "ae2:quantum_ring",
                "refinedstorage:network_transmitter", "refinedstorage:network_receiver",
                "mekanism:quantum_entangloporter"));
        /** Item ids that cannot be used inside the test world. */
        public List<String> bannedItems = new ArrayList<>(List.of(
                "enderstorage:ender_pouch",
                "ae2:wireless_terminal", "ae2:wireless_crafting_terminal",
                "refinedstorage:wireless_grid", "refinedstorage:wireless_crafting_grid", "refinedstorage:portable_grid"));

        {
            // Bans added in version 4 (after both lists above exist).
            bannedBlocks.addAll(V4_BLOCKS);
            bannedItems.addAll(V4_ITEMS);
        }

        /** Copy with every value clamped to its valid range; list entries trimmed, lower-cased, de-duplicated. */
        public Values sanitized() {
            Values v = new Values();
            v.configVersion = CONFIG_VERSION;
            // A file from before version 2 still has the old default (25): the server owner never chose it, so the
            // big areas (51 / 101) become available. A value they did change is kept.
            int area = configVersion < 2 && areaSize == OLD_DEFAULT_AREA ? new Values().areaSize : areaSize;
            v.areaSize = Math.max(MIN_AREA, Math.min(MAX_AREA, area));
            v.saveLimit = Math.max(0, Math.min(MAX_SAVES, saveLimit));
            v.allowFriends = allowFriends;
            v.allowUnlimited = allowUnlimited;
            v.invulnerable = invulnerable;
            v.autoSaveOnExit = autoSaveOnExit;
            v.allowDirectJoin = allowDirectJoin;
            v.restrictCommands = restrictCommands;
            v.extraCommands = clean(extraCommands);
            v.bannedBlocks = clean(bannedBlocks);
            v.bannedItems = clean(bannedItems);
            if (configVersion < 4) {
                addMissing(v.bannedBlocks, V4_BLOCKS);
                addMissing(v.bannedItems, V4_ITEMS);
            }
            return v;
        }

        private static void addMissing(List<String> list, List<String> extra) {
            for (String id : extra) {
                if (!list.contains(id)) {
                    list.add(id);
                }
            }
        }

        private static List<String> clean(List<String> raw) {
            List<String> out = new ArrayList<>();
            if (raw == null) {
                return out;
            }
            for (String entry : raw) {
                if (entry == null) {
                    continue;
                }
                String value = entry.trim().toLowerCase(Locale.ROOT);
                if (value.startsWith("/")) {
                    value = value.substring(1);
                }
                if (!value.isEmpty() && !out.contains(value)) {
                    out.add(value);
                }
            }
            return out;
        }
    }

    private static List<String> v4Blocks() {
        List<String> ids = new ArrayList<>(List.of(
                "mekanism:qio_drive_array", "mekanism:qio_dashboard", "mekanism:qio_importer",
                "mekanism:qio_exporter", "mekanism:qio_redstone_adapter",
                "ae2:spatial_io_port",
                "fluxnetworks:flux_plug", "fluxnetworks:flux_point", "fluxnetworks:flux_controller",
                "fluxnetworks:basic_flux_storage", "fluxnetworks:herculean_flux_storage",
                "fluxnetworks:gargantuan_flux_storage",
                "tesseract:tesseract",
                "functionalstorage:ender_drawer",
                "xnet:antenna_dish"));
        for (String tier : POWAH_TIERS) {
            ids.add("powah:ender_cell_" + tier);
            ids.add("powah:ender_gate_" + tier);
            ids.add("powah:player_transmitter_" + tier);
        }
        for (String colour : RS2_COLOURS) {
            ids.add("refinedstorage:" + colour + "_network_transmitter");
            ids.add("refinedstorage:" + colour + "_network_receiver");
        }
        return List.copyOf(ids);
    }

    private TestServerConfig() {
    }

    public static Values get() {
        return current;
    }

    /** Reads (or creates) the file in {@code configDir}; never throws. */
    public static void load(Path configDir) {
        Path file = configDir.resolve(FILE_NAME);
        Values loaded = new Values();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                Values parsed = GSON.fromJson(reader, Values.class);
                if (parsed != null) {
                    loaded = parsed;
                }
            } catch (IOException | JsonParseException e) {
                TryItOut.LOGGER.warn("TryItOut: {} is invalid, using defaults", file, e);
            }
        }
        current = loaded.sanitized();
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                GSON.toJson(current, writer);
            }
        } catch (IOException e) {
            TryItOut.LOGGER.warn("TryItOut: could not write {}", file, e);
        }
    }

    /** Parses JSON text (for tests): defaults for missing fields, clamped values. */
    public static Values parse(String json) {
        Values parsed = GSON.fromJson(json, Values.class);
        return (parsed == null ? new Values() : parsed).sanitized();
    }
}
