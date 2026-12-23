package com.ufuk.tryitout.testworld;

import com.ufuk.tryitout.TryItOut;
import com.ufuk.tryitout.testworld.net.TestStatusPayload;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Entering and leaving the test world. Every step is written to disk first ({@link SessionStore}); the real
 * profile is never only in memory. Entering is refused unless the player is in the REAL state (no nesting), and
 * the only way out is {@link #exit}: anyone found in the test world without a session, or out of it while in a
 * session, is put right on the next tick.
 */
public final class TestSessions {
    private static MinecraftServer server;
    private static SessionStore store;
    /** Players whose swap back failed in this server run (see {@link #onJoin}). */
    private static final java.util.Set<UUID> failedRestore = new java.util.HashSet<>();
    /** Finished sessions whose REAL state could not be written yet (file locked): never recovered twice. */
    private static final Map<UUID, SessionStore.Session> pendingDone = new HashMap<>();
    /** Cache of the live states; the files stay the source of truth. */
    private static final Map<UUID, SessionStore.Session> active = new HashMap<>();

    /**
     * Owner sessions in the test world with their area and allowed space, for the hot lookups (collision of every
     * moving entity, explosions, fluids, falling floor blocks, dummies). Rebuilt at most once per tick or when the
     * sessions change, instead of reading the room NBT and allocating boxes on every call.
     */
    private record AreaEntry(SessionStore.Session session, TestArea area, int[] limits, double[] outer) {
    }

    private static AreaEntry[] areaCache = new AreaEntry[0];
    private static int areaCacheTick = Integer.MIN_VALUE;

    /** Forgets the cached areas (sessions or their room settings changed). */
    static void invalidateAreas() {
        areaCacheTick = Integer.MIN_VALUE;
    }

    private static AreaEntry[] areas() {
        int tick = server == null ? 0 : server.getTickCount();
        if (tick != areaCacheTick) {
            java.util.List<AreaEntry> list = new java.util.ArrayList<>(active.size());
            for (SessionStore.Session session : active.values()) {
                if (session.state() == SessionState.IN_TEST && !isGuest(session)) {
                    TestArea area = area(session);
                    int[] limits = area.limits(unlimited(session));
                    list.add(new AreaEntry(session, area, limits, outer(limits)));
                }
            }
            areaCache = list.toArray(new AreaEntry[0]);
            areaCacheTick = tick;
        }
        return areaCache;
    }

    private static void putActive(UUID id, SessionStore.Session session) {
        active.put(id, session);
        invalidateAreas();
    }

    private static void removeActive(UUID id) {
        active.remove(id);
        invalidateAreas();
    }

    private static void clearActive() {
        active.clear();
        invalidateAreas();
    }

    private TestSessions() {
    }

    static void onServerStarted(MinecraftServer started) {
        forget();
        server = started;
        store = new SessionStore(started);
    }

    static void onServerStopped() {
        flushPending();
        SessionStore.drain();
        server = null;
        store = null;
        forget();
    }

    /** Nothing of one server run (one opened world) carries over to the next. */
    private static void forget() {
        clearActive();
        pendingDone.clear();
        failedRestore.clear();
        TestProfiles.forget();
        deathProfiles.clear();
        lastSave.clear();
    }

    /**
     * What the player file should hold instead of the live player: the real profile while {@code player} is in the
     * test world, null otherwise. However the server ends, the player file never contains a test character.
     */
    public static CompoundTag realProfileToSave(net.minecraft.world.entity.player.Player player) {
        SessionStore.Session session = active.get(player.getUUID());
        if (session == null || session.real().isEmpty()) {
            return null;
        }
        CompoundTag real = session.real().copy();
        real.remove(CosArmorCompat.KEY); // ours, not the player's
        return real;
    }

    public static boolean isInTest(ServerPlayer player) {
        SessionStore.Session session = active.get(player.getUUID());
        return session != null && session.state() == SessionState.IN_TEST;
    }

    /** Border markers always; walls and ceiling unless the room says they may be broken. */
    static boolean isProtected(ServerPlayer player, net.minecraft.core.BlockPos pos) {
        SessionStore.Session session = active.get(player.getUUID());
        if (session == null || !TestWorld.isTestWorld(player.level())) {
            return false;
        }
        TestArea area = area(session);
        if (area.isMarker(pos.getX(), pos.getY(), pos.getZ())
                && player.level().getBlockState(pos) == TestAreaBuilder.MARKER) {
            return true; // the red border edges never break
        }
        // Walls, ceiling and floor only when the room owner made them unbreakable.
        return RoomBlocks.locked(session.room())
                && (TestAreaBuilder.isFloor(area, pos) || TestAreaBuilder.isStructure(session.room(), area, pos));
    }

    // ---- enter ----

    /** Enters a new test world built from the pocket scene's room. */
    public static void enter(ServerPlayer player, SceneSnapshot room, net.minecraft.world.item.ItemStack target) {
        if (store == null || refuse(player)) {
            return;
        }
        if (!validSize(room.size())) {
            TestNetwork.send(player, new TestStatusPayload(false, "tryitout.test.refused.too_big"));
            return;
        }
        ServerLevel testLevel = player.server.getLevel(TestWorld.DIMENSION);
        try {
            int slot = store.slotFor(player.getUUID());
            begin(player, slot, room.settingsTag(), area -> TestAreaBuilder.reset(testLevel, area, room, room.settingsTag()), null,
                    target, isWeapon(target));
        } catch (IOException e) {
            TryItOut.LOGGER.error("TryItOut: no test area slot for {}", player.getGameProfile().getName(), e);
        }
    }

    /** Enters one of the player's saved test worlds: its room, blocks, entities and test character. */
    public static void enterSaved(ServerPlayer player, String rawName) {
        if (store == null || refuse(player)) {
            return;
        }
        String name = TestSaves.cleanName(rawName);
        Optional<CompoundTag> save = Optional.empty();
        try {
            save = name.isEmpty() ? save : TestSaves.load(player.server, player.getUUID(), name);
        } catch (IOException e) {
            TryItOut.LOGGER.warn("TryItOut: could not read the test world save '{}'", name, e);
        }
        if (save.isEmpty()) {
            TestNetwork.send(player, new TestStatusPayload(false, "tryitout.test.save.missing"));
            return;
        }
        CompoundTag room = save.get().getCompound("Room").copy();
        room.putString("SavedAs", name);
        int size = room.getInt("Size");
        if (!validSize(size)) {
            TestNetwork.send(player, new TestStatusPayload(false, "tryitout.test.refused.too_big"));
            return;
        }
        SceneSnapshot settings = SceneSnapshot.fromTag(room, null);
        ServerLevel testLevel = player.server.getLevel(TestWorld.DIMENSION);
        try {
            int slot = store.slotFor(player.getUUID());
            CompoundTag saved = save.get();
            CompoundTag profile = saved.getCompound("Profile").copy();
            CompoundTag world = room.getCompound(WORLD_SETTINGS);
            room.remove(WORLD_SETTINGS);
            boolean entered = begin(player, slot, room, area -> {
                TestAreaBuilder.reset(testLevel, area, settings, room);
                TestSaves.place(testLevel, area, saved);
            }, profile.isEmpty() ? null : profile, net.minecraft.world.item.ItemStack.EMPTY, false);
            if (entered && !world.isEmpty()) {
                applyWorldSettings(player, world);
            }
        } catch (IOException e) {
            TryItOut.LOGGER.error("TryItOut: no test area slot for {}", player.getGameProfile().getName(), e);
        }
    }

    /** Saved worlds keep the test dimension's time, weather and nature rules too (the room has the rest). */
    private static final String WORLD_SETTINGS = "World";

    private static CompoundTag worldSettings() {
        CompoundTag world = new CompoundTag();
        world.putInt("Time", TestClock.timeSetting());
        world.putInt("Weather", TestClock.weather());
        world.putBoolean("MobSpawning", TestRules.mobSpawning());
        world.putBoolean("FireSpread", TestRules.fireSpread());
        world.putBoolean("RandomTicks", TestRules.randomTicks());
        world.putBoolean("KeepInventory", TestRules.keepInventory());
        return world;
    }

    /** Back as saved (time and weather are shared by the whole test dimension: the last world entered wins). */
    private static void applyWorldSettings(ServerPlayer player, CompoundTag world) {
        TestClock.setTime(player.server, world.getInt("Time"));
        TestClock.setWeather(player.server, world.getInt("Weather"));
        TestRules.set(world.getBoolean("MobSpawning"), world.getBoolean("FireSpread"),
                world.getBoolean("RandomTicks"), world.getBoolean("KeepInventory"));
        SessionStore.Session session = active.get(player.getUUID());
        if (session != null) {
            TestNetwork.sendSettings(player, settingsOf(player, session));
        }
    }

    /** A guest joins the host's test world with a fresh test character of their own. */
    static void enterAsGuest(ServerPlayer guest, ServerPlayer host) {
        SessionStore.Session hostSession = active.get(host.getUUID());
        if (store == null || hostSession == null || hostSession.state() != SessionState.IN_TEST
                || hostSession.room().contains("Host")) {
            TestNetwork.send(guest, new TestStatusPayload(false, "tryitout.test.invite.gone"));
            return;
        }
        if (refuse(guest)) {
            return;
        }
        CompoundTag room = hostSession.room().copy();
        room.putString("Host", host.getUUID().toString());
        room.remove("Body");
        room.remove("SavedAs");
        if (begin(guest, hostSession.slot(), room, null, null, net.minecraft.world.item.ItemStack.EMPTY, false)) {
            TestNetwork.send(host, new TestStatusPayload(true, "tryitout.test.invite.joined"));
        }
    }

    /** Sends the refusal message and returns true when the player may not enter now. */
    private static boolean refuse(ServerPlayer player) {
        String refusal = refusal(player);
        if (refusal != null) {
            TestNetwork.send(player, new TestStatusPayload(isInTest(player), refusal));
            return true;
        }
        return false;
    }

    /**
     * The swap into the test world, the same for every way in: real profile to disk first, area built (unless a
     * guest joins an existing one), test profile on, teleport, body left in the real world, state IN_TEST.
     */
    private static boolean begin(ServerPlayer player, int slot, CompoundTag room,
            java.util.function.Consumer<TestArea> build, CompoundTag testProfile,
            net.minecraft.world.item.ItemStack target, boolean dummy) {
        ServerLevel testLevel = player.server.getLevel(TestWorld.DIMENSION);
        UUID id = player.getUUID();
        try {
            TestSwaps.leaving(player);
            ProfileLeftovers.closeOpenItems(player, false); // items on the cursor belong to the real inventory
            CompoundTag real = TestProfiles.capture(player);
            SessionStore.Session entering = new SessionStore.Session(SessionState.ENTERING, slot, real,
                    player.level().dimension().location().toString(), player.getX(), player.getY(), player.getZ(),
                    player.getYRot(), player.getXRot(), room.copy());
            store.save(id, entering); // the real profile is on disk before anything changes
            putActive(id, entering);
            TestArea area = area(entering);
            if (build != null) {
                TestBoundary.run(testLevel, () -> build.accept(area));
            }
            TestBoundary.swap(testLevel, player, () -> {
                TestProfiles.apply(player, testProfile != null ? testProfile
                        : TestProfiles.blankTestProfile(real, player.getMaxHealth()));
                if (testProfile == null) {
                    CuriosCompat.clear(player); // a fresh test character wears no copies of the real curios
                }
                player.addTag(OWNER_TAG + id); // gone again when the real NBT is loaded back
                giveTarget(player, target);
                double[] spawn = TestAreaBuilder.safeCentre(testLevel, area);
                teleport(player, testLevel, spawn[0], spawn[1], spawn[2], 0.0F, 0.0F);
            });
            broadcastGameMode(player);
            // The body stays where the player stood; recorded before it is added (unrecorded bodies are refused).
            ServerLevel realLevel = levelOrOverworld(entering.realDimension());
            net.minecraft.world.entity.decoration.ArmorStand body = TestBodies.create(player, entering, realLevel);
            if (body != null) {
                entering.room().putString("Body", body.getUUID().toString());
            }
            SessionStore.Session session = entering.withState(SessionState.IN_TEST);
            putActive(id, session);
            store.save(id, session);
            if (body != null && !realLevel.addFreshEntity(body)) {
                TryItOut.LOGGER.warn("TryItOut: the body of {} could not be placed",
                        player.getGameProfile().getName());
            }
            TestNetwork.send(player, new TestStatusPayload(true, "tryitout.test.entered"));
            TestNetwork.sendSettings(player, settingsOf(player, session));
            sendSaves(player);
            if (dummy) {
                TestDummies.add(player, area); // a weapon scene: something to hit right away
            }
            return true;
        } catch (IOException | RuntimeException | LinkageError e) {
            TryItOut.LOGGER.error("TryItOut: entering the test world failed for {}",
                    player.getGameProfile().getName(), e);
            recover(player, "tryitout.test.enter_failed");
            return false;
        }
    }

    // ---- saves, materials, invites ----

    private static boolean isGuest(SessionStore.Session session) {
        return session.room().contains("Host");
    }

    /** Saved worlds of the player (and whether they may save here). */
    public static void sendSaves(ServerPlayer player) {
        SessionStore.Session session = active.get(player.getUUID());
        boolean canSave = session != null && session.state() == SessionState.IN_TEST && !isGuest(session)
                && TestServerConfig.get().saveLimit > 0;
        String current = session == null ? "" : session.room().getString("SavedAs");
        TestNetwork.sendSaves(player, new com.ufuk.tryitout.testworld.net.TestSavesPayload(
                TestSaves.list(player.server, player.getUUID()), TestServerConfig.get().saveLimit, current, canSave,
                session == null ? joinableHosts(player) : java.util.List.of()));
    }

    /** Names of the online players whose test world {@code player} may join directly (owners, not guests). */
    public static java.util.List<String> joinableHosts(ServerPlayer player) {
        java.util.List<String> names = new java.util.ArrayList<>();
        if (!TestServerConfig.get().allowFriends || !TestServerConfig.get().allowDirectJoin) {
            return names;
        }
        for (ServerPlayer other : player.server.getPlayerList().getPlayers()) {
            SessionStore.Session session = active.get(other.getUUID());
            if (other != player && session != null && session.state() == SessionState.IN_TEST && !isGuest(session)
                    && names.size() < 64) {
                names.add(other.getGameProfile().getName());
            }
        }
        return names;
    }

    /**
     * {@code /tryitout join <player>} or the list in the test worlds screen: joins that player's test world without
     * an invitation (server config allowDirectJoin). A guest's name leads to their host's world.
     */
    public static int joinDirect(ServerPlayer player, String hostName) {
        if (!TestServerConfig.get().allowFriends || !TestServerConfig.get().allowDirectJoin) {
            TestNetwork.send(player, new TestStatusPayload(isInTest(player), "tryitout.test.join.disabled"));
            return 0;
        }
        ServerPlayer host = player.server.getPlayerList().getPlayerByName(hostName.trim());
        SessionStore.Session hostSession = host == null ? null : active.get(host.getUUID());
        if (hostSession != null && isGuest(hostSession)) {
            try {
                host = player.server.getPlayerList().getPlayer(UUID.fromString(hostSession.room().getString("Host")));
            } catch (IllegalArgumentException e) {
                host = null;
            }
            hostSession = host == null ? null : active.get(host.getUUID());
        }
        if (host == null || host == player || hostSession == null || hostSession.state() != SessionState.IN_TEST) {
            TestNetwork.send(player, new TestStatusPayload(isInTest(player), "tryitout.test.join.not_in_test"));
            return 0;
        }
        if (active.containsKey(player.getUUID())) {
            TestNetwork.send(player, new TestStatusPayload(true, "tryitout.test.join.already"));
            return 0;
        }
        enterAsGuest(player, host);
        return 1;
    }

    /** Saves the test world as it is now (blocks, entities, test character) under {@code rawName}. */
    public static void save(ServerPlayer player, String rawName) {
        SessionStore.Session session = active.get(player.getUUID());
        ServerLevel testLevel = player.server.getLevel(TestWorld.DIMENSION);
        if (session == null || session.state() != SessionState.IN_TEST || testLevel == null || isGuest(session)) {
            TestNetwork.send(player, new TestStatusPayload(isInTest(player), "tryitout.test.save.not_allowed"));
            return;
        }
        // An empty name is the quick-save key: the save this world came from (or was last saved as), else a fixed one.
        String name = rawName == null || rawName.isBlank()
                ? (session.room().getString("SavedAs").isEmpty() ? QUICK_SAVE : session.room().getString("SavedAs"))
                : TestSaves.cleanName(rawName);
        int limit = TestServerConfig.get().saveLimit;
        boolean typed = rawName != null && !rawName.isBlank();
        if (name.isEmpty() || (typed && TestSaves.key(name).equals(TestSaves.key(AUTO_SAVE)))) {
            TestNetwork.send(player, new TestStatusPayload(true, "tryitout.test.save.bad_name"));
            return;
        }
        int counted = 0;
        for (String saved : TestSaves.list(player.server, player.getUUID())) {
            if (!saved.equalsIgnoreCase(name) && TestSaves.key(saved).equals(TestSaves.key(name))) {
                // "my base" and "my_base" share a file: never write over a save with another name.
                TestNetwork.send(player, new TestStatusPayload(true, "tryitout.test.save.name_taken"));
                return;
            }
            counted += saved.equalsIgnoreCase(AUTO_SAVE) ? 0 : 1; // the automatic one is outside the limit
        }
        if (!TestSaves.exists(player.server, player.getUUID(), name) && counted >= limit) {
            TestNetwork.send(player, new TestStatusPayload(true, "tryitout.test.save.limit"));
            return;
        }
        session.room().putString("SavedAs", name);
        store.saveSoon(player.getUUID(), session);
        boolean ships = SableCompat.shipCount(testLevel, area(session)) > 0;
        write(player, session, testLevel, name, written -> {
            TestNetwork.send(player, new TestStatusPayload(isInTest(player),
                    written ? "tryitout.test.save.done" : "tryitout.test.save.failed"));
            if (written && ships) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        "tryitout.test.save.ships"), false);
            }
            sendSaves(player);
        });
    }

    /** Name of the save written on every normal exit (outside the save limit, always overwritten). */
    static final String AUTO_SAVE = "Auto save";
    /** Server tick of each owner's last save (an exit right after "Save and leave" does not save twice). */
    private static final Map<UUID, Integer> lastSave = new HashMap<>();

    /**
     * Leaving the test world normally (not by closing the game) keeps it: the owner's world, with its settings and
     * test character, goes into the "Auto save" slot (server config autoSaveOnExit; never over a named save).
     */
    private static void autoSave(ServerPlayer player, SessionStore.Session session) {
        ServerLevel testLevel = player.server.getLevel(TestWorld.DIMENSION);
        Integer last = lastSave.get(player.getUUID());
        if (!TestServerConfig.get().autoSaveOnExit || TestServerConfig.get().saveLimit <= 0 || testLevel == null
                || isGuest(session) || (last != null && player.server.getTickCount() - last < 60)) {
            return;
        }
        write(player, session, testLevel, AUTO_SAVE, written -> player.displayClientMessage(
                net.minecraft.network.chat.Component.translatable(
                        written ? "tryitout.test.save.auto" : "tryitout.test.save.failed"), false));
    }

    /**
     * Copies room settings, test dimension settings, test character, blocks and entities now; the file is written in
     * the background, then {@code done} hears on the server thread whether that worked.
     */
    private static void write(ServerPlayer player, SessionStore.Session session, ServerLevel testLevel, String name,
            java.util.function.Consumer<Boolean> done) {
        MinecraftServer running = player.server;
        try {
            CompoundTag room = session.room().copy();
            room.remove("Body");
            room.remove("SavedAs");
            room.remove(TestDirtyChunks.KEY);
            room.put(WORLD_SETTINGS, worldSettings());
            long[] changed = TestDirtyChunks.chunks(running, session.slot(), session.room()).toLongArray();
            TestSaves.save(running, player.getUUID(), name, room, TestProfiles.capture(player), testLevel,
                    area(session), changed, session.slot(), written -> running.execute(() -> done.accept(written)));
            lastSave.put(player.getUUID(), running.getTickCount());
        } catch (RuntimeException e) {
            TryItOut.LOGGER.error("TryItOut: saving the test world of {} failed",
                    player.getGameProfile().getName(), e);
            done.accept(false);
        }
    }

    public static void deleteSave(ServerPlayer player, String rawName) {
        String name = TestSaves.cleanName(rawName);
        try {
            if (!name.isEmpty()) {
                TestSaves.delete(player.server, player.getUUID(), name);
            }
        } catch (IOException e) {
            TryItOut.LOGGER.warn("TryItOut: could not delete test world {}", name, e);
        }
        sendSaves(player);
    }

    /** The build's materials in the player's test area. */
    public static void materials(ServerPlayer player) {
        SessionStore.Session session = active.get(player.getUUID());
        ServerLevel testLevel = player.server.getLevel(TestWorld.DIMENSION);
        if (session == null || session.state() != SessionState.IN_TEST || testLevel == null) {
            return;
        }
        Map<String, Integer> counts = TestMaterials.count(testLevel, area(session), session.room());
        TryItOut.LOGGER.info("TryItOut: materials for {}: {} kinds", player.getGameProfile().getName(),
                counts.size());
        TestNetwork.sendMaterials(player, new com.ufuk.tryitout.testworld.net.TestMaterialsPayload(
                new java.util.ArrayList<>(counts.keySet()), new java.util.ArrayList<>(counts.values())));
    }

    /** Invites another online player into this test world. */
    public static void invite(ServerPlayer host, String targetName) {
        SessionStore.Session session = active.get(host.getUUID());
        if (session == null || session.state() != SessionState.IN_TEST || isGuest(session)) {
            TestNetwork.send(host, new TestStatusPayload(isInTest(host), "tryitout.test.invite.not_owner"));
            return;
        }
        if (!TestServerConfig.get().allowFriends) {
            TestNetwork.send(host, new TestStatusPayload(true, "tryitout.test.invite.disabled"));
            return;
        }
        ServerPlayer target = host.server.getPlayerList().getPlayerByName(targetName.trim());
        if (target == null || target == host) {
            TestNetwork.send(host, new TestStatusPayload(true, "tryitout.test.invite.no_player"));
            return;
        }
        TestInvites.invite(host, target);
        TestNetwork.send(host, new TestStatusPayload(true, "tryitout.test.invite.sent"));
    }

    /**
     * The scene's item goes into the test character's hand (first hotbar slot). It exists only in the test
     * profile: nothing of the test profile ever reaches the real one.
     */
    private static void giveTarget(ServerPlayer player, net.minecraft.world.item.ItemStack target) {
        if (target == null || target.isEmpty()) {
            return;
        }
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(target.getItem()).toString();
        if (TestServerConfig.get().bannedItems.contains(id)
                || (target.getItem() instanceof net.minecraft.world.item.BlockItem block
                        && block.getBlock() instanceof net.minecraft.world.level.block.GameMasterBlock)) {
            return;
        }
        player.getInventory().selected = 0;
        player.getInventory().setItem(0, withoutStorageLinks(player, target.copyWithCount(1)));
        player.inventoryMenu.broadcastChanges();
    }

    /**
     * The item as it goes into the test world: a copy of a real backpack (or any item pointing at storage kept
     * elsewhere by a UUID) would open the real storage, so those links are cut and it becomes a new, empty one.
     */
    private static net.minecraft.world.item.ItemStack withoutStorageLinks(ServerPlayer player,
            net.minecraft.world.item.ItemStack stack) {
        try {
            net.minecraft.nbt.Tag saved = stack.save(player.registryAccess());
            if (ItemUuidGuard.strip(saved) == 0) {
                return stack;
            }
            return net.minecraft.world.item.ItemStack.parseOptional(player.registryAccess(), (CompoundTag) saved);
        } catch (RuntimeException e) {
            TryItOut.LOGGER.warn("TryItOut: could not check {} for storage links, giving a plain one", stack, e);
            return new net.minecraft.world.item.ItemStack(stack.getItem());
        }
    }

    /** Anything that is not placed as a block (swords, axes, bows, tridents...) gets a dummy on entry. */
    private static boolean isWeapon(net.minecraft.world.item.ItemStack target) {
        return target != null && !target.isEmpty()
                && !(target.getItem() instanceof net.minecraft.world.item.BlockItem)
                && !(target.getItem() instanceof net.minecraft.world.item.HangingEntityItem);
    }

    /** Why the player may not enter now, as a message key; null when allowed. */
    private static String refusal(ServerPlayer player) {
        if (player.server.getLevel(TestWorld.DIMENSION) == null) {
            return "tryitout.test.missing_dimension";
        }
        SessionState state = stateOf(player.getUUID());
        if (!state.canEnter() || TestWorld.isTestWorld(player.level())) {
            return "tryitout.test.refused.already";
        }
        if (!player.isAlive()) {
            return "tryitout.test.refused.dead";
        }
        // Entering mid-fight, while falling or burning is allowed (user decision): the player is responsible. The
        // real body stays where the player was and keeps taking whatever damage comes. Riding / sleeping simply end.
        if (player.isPassenger()) {
            player.stopRiding();
        }
        if (player.isSleeping()) {
            player.stopSleepInBed(true, true);
        }
        return null;
    }

    private static SessionState stateOf(UUID id) {
        SessionStore.Session cached = active.get(id);
        if (cached != null) {
            return cached.state();
        }
        try {
            return store == null ? SessionState.REAL
                    : store.load(id).map(SessionStore.Session::state).orElse(SessionState.REAL);
        } catch (IOException e) {
            TryItOut.LOGGER.warn("TryItOut: could not read the test session of {}", id, e);
            return SessionState.EXITING; // unknown: neither entering nor leaving until the file can be read
        }
    }

    /** True while {@code owner} is in the test world and {@code body} is the body recorded for that session. */
    static boolean ownsBody(UUID owner, UUID body) {
        SessionStore.Session session = active.get(owner);
        return session != null && session.state() == SessionState.IN_TEST
                && body.toString().equals(session.room().getString("Body"));
    }

    /** The saved real profile of a player who is in the test world now, or null. */
    static CompoundTag realOf(UUID owner) {
        SessionStore.Session session = active.get(owner);
        return session == null || session.state() != SessionState.IN_TEST ? null : session.real();
    }

    /** The body was hurt: the real profile loses that much health; at zero the player dies for real. */
    static void bodyHurt(MinecraftServer server, UUID owner, float amount) {
        SessionStore.Session session = active.get(owner);
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        if (session == null || session.state() != SessionState.IN_TEST || store == null || player == null) {
            return; // nobody loses health while they are offline
        }
        CompoundTag real = session.real();
        float absorbed = Math.min(real.getFloat("AbsorptionAmount"), amount);
        if (absorbed > 0.0F) {
            real.putFloat("AbsorptionAmount", real.getFloat("AbsorptionAmount") - absorbed);
        }
        float health = real.getFloat("Health") - (amount - absorbed);
        real.putFloat("Health", Math.max(1.0F, health));
        store.saveSoon(owner, session);
        if (health > 0.0F) {
            player.displayClientMessage(TestBodies.hurtMessage(amount, health), true);
            return;
        }
        recover(player, "tryitout.test.body.died");
        if (!TestWorld.isTestWorld(player.level())) {
            // The real character dies where the body stood, by the server's own rules. A player who just changed
            // dimension cannot be hurt until their client answers: that wait is over here.
            player.hasChangedDimension();
            if (player.isHolding(net.minecraft.world.item.Items.TOTEM_OF_UNDYING)) {
                player.hurt(player.damageSources().generic(), Float.MAX_VALUE); // /kill would ignore the totem
            } else {
                player.kill();
            }
        }
    }

    // ---- settings inside the test world ----

    /** Current settings of the player's room and of the test dimension's time and weather. */
    static com.ufuk.tryitout.testworld.net.TestSettingsPayload settingsOf(ServerPlayer player,
            SessionStore.Session session) {
        CompoundTag room = session.room();
        int flags = 0;
        flags |= room.getBoolean("Ceiling") ? com.ufuk.tryitout.testworld.net.TestSettingsPayload.CEILING : 0;
        flags |= room.getBoolean("Commands") ? com.ufuk.tryitout.testworld.net.TestSettingsPayload.COMMANDS : 0;
        flags |= TestRules.mobSpawning() ? com.ufuk.tryitout.testworld.net.TestSettingsPayload.MOB_SPAWNING : 0;
        flags |= TestRules.fireSpread() ? com.ufuk.tryitout.testworld.net.TestSettingsPayload.FIRE_SPREAD : 0;
        flags |= TestRules.randomTicks() ? com.ufuk.tryitout.testworld.net.TestSettingsPayload.RANDOM_TICKS : 0;
        flags |= TestRules.keepInventory() ? com.ufuk.tryitout.testworld.net.TestSettingsPayload.KEEP_INVENTORY : 0;
        flags |= RoomBlocks.locked(room) ? com.ufuk.tryitout.testworld.net.TestSettingsPayload.LOCKED : 0;
        flags |= room.getBoolean(TestDummies.KILLABLE) ? com.ufuk.tryitout.testworld.net.TestSettingsPayload.DUMMY_KILLABLE : 0;
        flags |= room.getBoolean(TestAreaBuilder.BORDER_HIDDEN) ? com.ufuk.tryitout.testworld.net.TestSettingsPayload.BORDER_HIDDEN : 0;
        flags |= room.getBoolean(UNLIMITED) ? com.ufuk.tryitout.testworld.net.TestSettingsPayload.UNLIMITED : 0;
        flags |= TestServerConfig.get().allowUnlimited ? com.ufuk.tryitout.testworld.net.TestSettingsPayload.UNLIMITED_ALLOWED : 0;
        flags |= TestServerConfig.get().restrictCommands ? 0 : com.ufuk.tryitout.testworld.net.TestSettingsPayload.COMMANDS_FREE;
        flags |= room.getBoolean(TestDummies.REMOVE) ? com.ufuk.tryitout.testworld.net.TestSettingsPayload.DUMMY_REMOVE : 0;
        return new com.ufuk.tryitout.testworld.net.TestSettingsPayload(room.getInt("Walls"), flags,
                TestClock.timeSetting(), TestClock.weather(), player.gameMode.getGameModeForPlayer().getId(),
                session.size(), largestSize(), room.getString(RoomBlocks.FLOOR), room.getString(RoomBlocks.WALL),
                room.getString(RoomBlocks.CEILING), TestDummies.health(room));
    }

    /**
     * Applies what the player asked for: walls, ceiling, commands (this room); game mode (this player); time,
     * weather and nature rules (the whole test dimension). The floor never changes here.
     */
    public static void applySettings(ServerPlayer player, com.ufuk.tryitout.testworld.net.TestSettingsPayload wanted) {
        SessionStore.Session session = active.get(player.getUUID());
        ServerLevel testLevel = player.server.getLevel(TestWorld.DIMENSION);
        if (session == null || session.state() != SessionState.IN_TEST || testLevel == null
                || !TestWorld.isTestWorld(player.level())) {
            return;
        }
        if (isGuest(session)) {
            TestNetwork.send(player, new TestStatusPayload(true, "tryitout.test.invite.guest_settings"));
            TestNetwork.sendSettings(player, settingsOf(player, session));
            return;
        }
        com.ufuk.tryitout.testworld.net.TestSettingsPayload next = wanted.sanitized();
        TryItOut.LOGGER.info("TryItOut: test settings for {}: walls={} flags={} time={} weather={} mode={}",
                player.getGameProfile().getName(), next.walls(), next.flags(), next.time(), next.weather(),
                next.gameMode());
        boolean ceiling = next.has(com.ufuk.tryitout.testworld.net.TestSettingsPayload.CEILING);
        CompoundTag before = session.room();
        CompoundTag after = before.copy();
        after.putInt("Walls", next.walls());
        after.putBoolean("Ceiling", ceiling);
        after.putBoolean("Commands", next.has(com.ufuk.tryitout.testworld.net.TestSettingsPayload.COMMANDS));
        after.putBoolean(RoomBlocks.LOCKED, next.has(com.ufuk.tryitout.testworld.net.TestSettingsPayload.LOCKED));
        after.putBoolean(TestDummies.KILLABLE, next.has(com.ufuk.tryitout.testworld.net.TestSettingsPayload.DUMMY_KILLABLE));
        after.putBoolean(TestDummies.REMOVE, next.has(com.ufuk.tryitout.testworld.net.TestSettingsPayload.DUMMY_REMOVE));
        after.putBoolean(TestAreaBuilder.BORDER_HIDDEN, next.has(com.ufuk.tryitout.testworld.net.TestSettingsPayload.BORDER_HIDDEN));
        // Unlimited only when the server allows it; red edges are not shown while it is on.
        after.putBoolean(UNLIMITED, next.has(com.ufuk.tryitout.testworld.net.TestSettingsPayload.UNLIMITED) && TestServerConfig.get().allowUnlimited);
        boolean edgesBefore = !before.getBoolean(TestAreaBuilder.BORDER_HIDDEN) && !before.getBoolean(UNLIMITED);
        boolean edgesAfter = !after.getBoolean(TestAreaBuilder.BORDER_HIDDEN) && !after.getBoolean(UNLIMITED);
        boolean edgesChanged = edgesBefore != edgesAfter;
        boolean dummiesChanged = before.getBoolean(TestDummies.KILLABLE) != after.getBoolean(TestDummies.KILLABLE);
        int size = session.size();
        if (next.size() != 0 && next.size() != size && validSize(next.size())) {
            size = next.size();
            after.putInt("Size", size);
        }
        try {
            if (size != session.size()) {
                TestArea from = area(session);
                TestArea to = TestArea.forSlot(session.slot(), size);
                TestAreaBuilder.resize(testLevel, from, to, before, after);
                TryItOut.LOGGER.info("TryItOut: test area of {} is now {}x{}",
                        player.getGameProfile().getName(), size, size);
            } else if (before.getInt("Walls") != next.walls() || before.getBoolean("Ceiling") != ceiling) {
                TestAreaBuilder.rebuildStructure(testLevel, area(session), before, after);
            }
            SessionStore.Session updated = new SessionStore.Session(session.state(), session.slot(), session.real(),
                    session.realDimension(), session.x(), session.y(), session.z(), session.yaw(), session.pitch(), after);
            store.saveSoon(player.getUUID(), updated);
            putActive(player.getUUID(), updated);
            if (dummiesChanged) {
                TestDummies.applySettings(testLevel, area(updated), after);
            }
            if (edgesChanged && size == session.size()) {
                TestAreaBuilder.setEdgesVisible(testLevel, area(updated), edgesAfter);
            }
            if (next.time() != TestClock.timeSetting()) {
                TestClock.setTime(player.server, next.time());
            }
            if (next.weather() != TestClock.weather()) {
                TestClock.setWeather(player.server, next.weather());
            }
            TestRules.set(next.has(com.ufuk.tryitout.testworld.net.TestSettingsPayload.MOB_SPAWNING),
                    next.has(com.ufuk.tryitout.testworld.net.TestSettingsPayload.FIRE_SPREAD),
                    next.has(com.ufuk.tryitout.testworld.net.TestSettingsPayload.RANDOM_TICKS),
                    next.has(com.ufuk.tryitout.testworld.net.TestSettingsPayload.KEEP_INVENTORY));
            net.minecraft.world.level.GameType mode = net.minecraft.world.level.GameType.byId(next.gameMode());
            if (player.gameMode.getGameModeForPlayer() != mode) {
                player.setGameMode(mode);
            }
            TestNetwork.sendSettings(player, settingsOf(player, updated));
            syncGuests(player.server, player.getUUID());
        } catch (RuntimeException e) {
            TryItOut.LOGGER.error("TryItOut: test world settings of {} failed",
                    player.getGameProfile().getName(), e);
        }
    }

    /** Why a command typed in the test world is refused (null: it may run). Commands are off unless the room allows them. */
    public static String commandRefusal(ServerPlayer player, String command) {
        if (!TestServerConfig.get().restrictCommands) {
            return null; // every command, with the server's normal permissions
        }
        SessionStore.Session session = active.get(player.getUUID());
        if (session == null || !session.room().getBoolean("Commands")) {
            return "tryitout.test.command.off";
        }
        java.util.List<String> others = new java.util.ArrayList<>();
        for (ServerPlayer other : player.server.getPlayerList().getPlayers()) {
            if (other != player) {
                others.add(other.getGameProfile().getName().toLowerCase(java.util.Locale.ROOT));
            }
        }
        return CommandFilter.refusal(command, TestServerConfig.get().extraCommands, others,
                player.getX(), player.getY(), player.getZ());
    }

    // ---- death inside the test world ----

    /** Test profile at the moment of death (inventory kept or not, as the test world's rule says). */
    private static final Map<UUID, CompoundTag> deathProfiles = new HashMap<>();

    static void onDeath(ServerPlayer player) {
        SessionStore.Session session = active.get(player.getUUID());
        if (session == null || session.state() != SessionState.IN_TEST || !TestWorld.isTestWorld(player.level())) {
            return;
        }
        CompoundTag profile = TestProfiles.capture(player);
        if (!TestRules.keepInventory()) {
            profile.put("Inventory", new net.minecraft.nbt.ListTag()); // the items drop in the test world
            profile.putInt("XpLevel", 0);
            profile.putFloat("XpP", 0.0F);
            profile.putInt("XpTotal", 0);
        }
        deathProfiles.put(player.getUUID(), profile);
    }

    /** Where a player who died in the test world comes back: its safe centre. Null for every other respawn. */
    public static net.minecraft.world.level.portal.DimensionTransition testRespawn(ServerPlayer player,
            net.minecraft.world.level.portal.DimensionTransition.PostDimensionTransition after) {
        SessionStore.Session session = active.get(player.getUUID());
        if (session == null || session.state() != SessionState.IN_TEST
                || !(player.level() instanceof ServerLevel level) || !TestWorld.isTestWorld(level)) {
            return null;
        }
        double[] spawn = TestAreaBuilder.safeCentre(level, area(session));
        return new net.minecraft.world.level.portal.DimensionTransition(level,
                new net.minecraft.world.phys.Vec3(spawn[0], spawn[1], spawn[2]), net.minecraft.world.phys.Vec3.ZERO,
                0.0F, 0.0F, after);
    }

    /** Respawn of a test player: back in the test world with the test profile, never at the real spawn. */
    static void onRespawn(ServerPlayer player) {
        CompoundTag profile = deathProfiles.remove(player.getUUID());
        SessionStore.Session session = active.get(player.getUUID());
        ServerLevel testLevel = player.server.getLevel(TestWorld.DIMENSION);
        if (profile == null || session == null || session.state() != SessionState.IN_TEST || testLevel == null) {
            return; // not a test death: the tick puts things right if needed
        }
        profile.putFloat("Health", player.getMaxHealth());
        profile.putInt("foodLevel", 20);
        profile.putFloat("foodSaturationLevel", 5.0F);
        profile.remove("DeathTime");
        profile.remove("HurtTime");
        profile.remove("active_effects");
        profile.putShort("Fire", (short) 0);
        profile.putShort("Air", (short) 300);
        TestBoundary.swap(testLevel, player, () -> {
            // A new entity after respawning: Curios equips everything again.
            TestProfiles.apply(player, profile, true);
            double[] spawn = TestAreaBuilder.safeCentre(testLevel, area(session));
            teleport(player, testLevel, spawn[0], spawn[1], spawn[2], 0.0F, 0.0F);
        });
        TestNetwork.send(player, new TestStatusPayload(true, "tryitout.test.respawned"));
        TestNetwork.sendSettings(player, settingsOf(player, session));
    }

    /** Adds a training dummy in front of the player, or removes every dummy of the player's area. */
    public static void dummy(ServerPlayer player, boolean add) {
        SessionStore.Session session = active.get(player.getUUID());
        if (session == null || session.state() != SessionState.IN_TEST || !TestWorld.isTestWorld(player.level())) {
            return;
        }
        TestArea area = area(session);
        String message = add ? TestDummies.add(player, area) : TestDummies.removeAll(player, area);
        TestNetwork.send(player, new TestStatusPayload(true, message));
    }

    /** Dummy health typed by the owner (1..10 000); applied to the area's dummies at once. */
    public static void setDummyHealth(ServerPlayer player, String value) {
        SessionStore.Session session = active.get(player.getUUID());
        ServerLevel testLevel = player.server.getLevel(TestWorld.DIMENSION);
        if (session == null || session.state() != SessionState.IN_TEST || testLevel == null || isGuest(session)) {
            return;
        }
        int hp;
        try {
            hp = Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return;
        }
        hp = Math.max(1, Math.min(com.ufuk.tryitout.testworld.net.TestSettingsPayload.MAX_DUMMY_HP, hp));
        session.room().putInt(TestDummies.HEALTH, hp);
        store.saveSoon(player.getUUID(), session);
        TestDummies.applySettings(testLevel, area(session), session.room());
        TestNetwork.sendSettings(player, settingsOf(player, session));
        syncGuests(player.server, player.getUUID());
    }

    /**
     * Back to a fresh room: everything built, placed or summoned in the area goes (dummies, items, ships too); floor,
     * walls, ceiling and border come back as the current settings say. Everyone in the area is set on the platform.
     */
    public static void resetArea(ServerPlayer player) {
        SessionStore.Session session = active.get(player.getUUID());
        ServerLevel testLevel = player.server.getLevel(TestWorld.DIMENSION);
        if (session == null || session.state() != SessionState.IN_TEST || testLevel == null
                || !TestWorld.isTestWorld(player.level())) {
            return;
        }
        if (isGuest(session)) {
            TestNetwork.send(player, new TestStatusPayload(true, "tryitout.test.invite.guest_settings"));
            return;
        }
        try {
            TestArea area = area(session);
            // Everything changed anywhere in the slot's region (outside the border too) goes first.
            TestBoundary.run(testLevel, () -> TestAreaBuilder.reset(testLevel, area,
                    SceneSnapshot.fromTag(session.room(), null), session.room()));
            store.saveSoon(player.getUUID(), session);
            double[] spawn = TestAreaBuilder.safeCentre(testLevel, area);
            for (ServerPlayer other : testLevel.players()) {
                SessionStore.Session theirs = active.get(other.getUUID());
                if (theirs == session || (theirs != null && player.getUUID().toString().equals(theirs.room().getString("Host")))) {
                    other.teleportTo(spawn[0], spawn[1], spawn[2]);
                    other.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    other.fallDistance = 0.0F;
                    TestNetwork.send(other, new TestStatusPayload(true, "tryitout.test.reset.done"));
                }
            }
            TryItOut.LOGGER.info("TryItOut: test area of {} reset", player.getGameProfile().getName());
        } catch (RuntimeException e) {
            TryItOut.LOGGER.error("TryItOut: resetting the test area of {} failed", player.getGameProfile().getName(), e);
        }
    }

    /** Renames one dummy of the player's area ({@code arg} = "uuid|name"; an empty name gives back "Dummy N"). */
    public static void renameDummy(ServerPlayer player, String arg) {
        SessionStore.Session session = active.get(player.getUUID());
        int bar = arg == null ? -1 : arg.indexOf('|');
        if (session == null || session.state() != SessionState.IN_TEST || bar < 0) {
            return;
        }
        try {
            TestDummies.rename(player, area(session), UUID.fromString(arg.substring(0, bar)), arg.substring(bar + 1));
        } catch (IllegalArgumentException e) {
            // not a UUID
        }
    }

    /** Removes one dummy ({@code id} = its UUID) or, with an empty id, every dummy of the player's area. */
    public static void removeDummy(ServerPlayer player, String id) {
        SessionStore.Session session = active.get(player.getUUID());
        if (session == null || session.state() != SessionState.IN_TEST || !TestWorld.isTestWorld(player.level())) {
            return;
        }
        TestArea area = area(session);
        if (id == null || id.isBlank()) {
            TestNetwork.send(player, new TestStatusPayload(true, TestDummies.removeAll(player, area)));
            return;
        }
        try {
            TestDummies.removeOne(player, area, UUID.fromString(id.trim()));
        } catch (IllegalArgumentException e) {
            // not a UUID: nothing to remove
        }
    }

    // ---- exit ----

    /** The one way out: the saved real profile goes back on the player, the unsaved area is cleared. */
    public static void exit(ServerPlayer player) {
        if (stateOf(player.getUUID()) != SessionState.IN_TEST) {
            TestNetwork.send(player, new TestStatusPayload(false, "tryitout.test.refused.not_in_test"));
            return;
        }
        SessionStore.Session session = active.get(player.getUUID());
        if (session != null) {
            autoSave(player, session); // before the area is cleared
        }
        recover(player, "tryitout.test.exited", session == null || !isGuest(session));
    }

    static void recover(ServerPlayer player, String messageKey) {
        recover(player, messageKey, false);
    }

    /** Test area sizes (the pocket scene's and the big ones), up to the configured largest area. */
    private static boolean validSize(int size) {
        for (int allowed : TestArea.SIZES) {
            if (allowed == size) {
                return size <= TestServerConfig.get().areaSize;
            }
        }
        return false;
    }

    /**
     * The player's open session: the live one, else the one on disk (after a crash or restart). Never someone else's:
     * an older "owner tag" / "newest session" fallback could hand a LAN host the guest's real profile (inventory,
     * race, skills) and the other way round.
     */
    private static SessionStore.Session openSession(UUID id) throws IOException {
        SessionStore.Session live = active.get(id);
        if (live != null) {
            return live;
        }
        flushPending();
        if (pendingDone.containsKey(id)) {
            return null; // already restored, only the file is behind
        }
        return store.load(id).filter(session -> session.state().needsRecovery()).orElse(null);
    }

    /**
     * Puts the saved real profile back whatever the current state is (normal exit, crash recovery, a player who
     * left the test world some other way). Safe to call twice.
     *
     * <p>Order: swap, then player file and session file, then the clean-up. Once the real profile is on the player
     * the session is over, so a clean-up that fails can never lead to the profile being applied a second time.
     */
    static void recover(ServerPlayer player, String messageKey, boolean sendRoom) {
        if (store == null) {
            removeActive(player.getUUID());
            return;
        }
        UUID id = player.getUUID();
        String name = player.getGameProfile().getName();
        if (!isOnline(player)) {
            TryItOut.LOGGER.warn("TryItOut: {} is not the player on this server; their session stays open", player);
            return;
        }
        SessionStore.Session session;
        try {
            session = openSession(id);
        } catch (IOException e) {
            TryItOut.LOGGER.error("TryItOut: could not read the test session of {}", name, e);
            player.connection.disconnect(net.minecraft.network.chat.Component.translatable(
                    "tryitout.test.session_locked"));
            return;
        }
        if (session == null) {
            removeActive(id);
            return;
        }
        if (session.real().isEmpty() || !TestProfiles.belongsTo(session.real(), player)) {
            TryItOut.LOGGER.error("TryItOut: the saved profile in session {} is not {}'s; it is NOT applied", id, name);
            removeActive(id);
            return;
        }
        boolean guest = isGuest(session);
        if (!guest) {
            evacuateGuests(id);
        }
        ServerLevel testLevel = player.server.getLevel(TestWorld.DIMENSION);
        byte[] room = sendRoom && testLevel != null ? captureRoom(testLevel, session, name) : null;
        putActive(id, session.withState(SessionState.EXITING)); // events fired by the swap must not start another one
        try {
            swapToReal(player, session, testLevel);
        } catch (RuntimeException | LinkageError e) {
            // Half a profile must not be played on. The session stays open, so what is written to the player file
            // now is the saved real profile, and the next join starts from that.
            TryItOut.LOGGER.error("TryItOut: restoring the real profile of {} failed", name, e);
            failedRestore.add(id);
            player.connection.disconnect(net.minecraft.network.chat.Component.translatable(
                    "tryitout.test.restore_failed"));
            return;
        }
        finish(player, session);
        if (testLevel != null && !guest) {
            clearArea(testLevel, session, name);
        }
        TestNetwork.send(player, new TestStatusPayload(false, messageKey));
        if (room != null) {
            TestNetwork.sendRoom(player, room);
        }
    }

    private static byte[] captureRoom(ServerLevel testLevel, SessionStore.Session session, String name) {
        try {
            return TestAreaBuilder.captureBytes(testLevel, area(session), session.room());
        } catch (RuntimeException e) {
            TryItOut.LOGGER.warn("TryItOut: the pocket scene of {} cannot be reopened", name, e);
            return null;
        }
    }

    private static void swapToReal(ServerPlayer player, SessionStore.Session session, ServerLevel testLevel) {
        // The test character's open menus and loose items end while they still count as test world items.
        TestBoundary.swap(testLevel != null ? testLevel : player.level(), player,
                () -> {
                    TestSwaps.leaving(player);
                    ProfileLeftovers.closeOpenItems(player, true);
                });
        ServerLevel target = levelOrOverworld(session.realDimension());
        TestBoundary.swap(target, player, () -> {
            if (player.isRemoved()) {
                // Dead for more than a second and not respawned yet: a removed entity never changes dimension.
                ((com.ufuk.tryitout.mixin.EntityInvoker) player).tryitout$unsetRemoved();
            }
            TestProfiles.apply(player, session.real());
            player.removeTag(OWNER_TAG + player.getUUID()); // older versions could leave it in the real profile
            if (target == player.level()) {
                // Already in the right dimension (left the test world some other way): a plain teleport.
                player.connection.teleport(session.x(), session.y(), session.z(), session.yaw(), session.pitch());
                player.server.getPlayerList().sendAllPlayerInfo(player);
            } else {
                teleport(player, target, session.x(), session.y(), session.z(), session.yaw(), session.pitch());
            }
        });
        if (TestWorld.isTestWorld(player.level())) {
            throw new IllegalStateException("the player is still in the test world");
        }
        broadcastGameMode(player);
    }

    /** The real profile is on the player: write it, close the session, take the body away. */
    private static void finish(ServerPlayer player, SessionStore.Session session) {
        UUID id = player.getUUID();
        removeActive(id);
        deathProfiles.remove(id);
        failedRestore.remove(id);
        try {
            ((com.ufuk.tryitout.mixin.PlayerListInvoker) player.server.getPlayerList()).tryitout$save(player);
        } catch (RuntimeException e) {
            TryItOut.LOGGER.warn("TryItOut: could not write the player file of {} yet",
                    player.getGameProfile().getName(), e);
        }
        SessionStore.Session done = new SessionStore.Session(SessionState.REAL, session.slot(), new CompoundTag(),
                "", 0, 0, 0, 0, 0, new CompoundTag());
        try {
            store.finish(id, done);
        } catch (IOException e) {
            pendingDone.put(id, done); // written again on later ticks
            TryItOut.LOGGER.warn("TryItOut: could not mark the session of {} finished yet; retrying",
                    player.getGameProfile().getName(), e);
        }
        TestBoundary.allowCrossing(() -> TestBodies.remove(player.server, session));
    }

    /** True while someone is in the test world (or on the way in or out). */
    static boolean anyActive() {
        return !active.isEmpty();
    }

    private static void clearArea(ServerLevel testLevel, SessionStore.Session session, String name) {
        try {
            TestBoundary.run(testLevel, () -> {
                TestDirtyChunks.clear(testLevel, session.slot(), session.room());
                TestAreaBuilder.clear(testLevel, area(session));
            });
        } catch (RuntimeException | LinkageError e) {
            // What is left goes when the slot is entered again (its area is always reset first).
            TryItOut.LOGGER.error("TryItOut: clearing the test area of {} failed", name, e);
        }
    }

    /** Every guest of {@code host} who is online goes back to their real profile (the host is leaving). */
    private static void evacuateGuests(UUID host) {
        if (server == null) {
            return;
        }
        String hostId = host.toString();
        for (ServerPlayer other : java.util.List.copyOf(server.getPlayerList().getPlayers())) {
            SessionStore.Session session = active.get(other.getUUID());
            if (session != null && hostId.equals(session.room().getString("Host"))) {
                recover(other, "tryitout.test.invite.host_left");
            }
        }
    }

    /** Everyone in the test world goes back to their real profile (crash guard). */
    static void evacuateAll(String messageKey) {
        if (server == null) {
            return;
        }
        for (ServerPlayer player : java.util.List.copyOf(server.getPlayerList().getPlayers())) {
            if (active.containsKey(player.getUUID())) {
                recover(player, messageKey);
            }
        }
    }

    /** True where blocks may be placed / fluids may flow: inside an active area's build box, or on a ship. */
    public static boolean canBuildAt(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
        return insideBuildBox(pos.getX(), pos.getY(), pos.getZ()) || SableCompat.isShipBlock(level, pos);
    }

    /**
     * True for a block an explosion must spare: the red border edges, and the floor / walls / ceiling of a room set
     * to unbreakable.
     */
    public static boolean unbreakable(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
        for (AreaEntry entry : areas()) {
            TestArea area = entry.area();
            if (area.isMarker(pos.getX(), pos.getY(), pos.getZ())
                    && level.getBlockState(pos) == TestAreaBuilder.MARKER) {
                return true;
            }
            CompoundTag room = entry.session().room();
            if (RoomBlocks.locked(room) && (TestAreaBuilder.isFloor(area, pos)
                    || TestAreaBuilder.isStructure(room, area, pos))) {
                return true;
            }
        }
        return false;
    }

    /** True inside the build box of an active test area (fluids stop at its border). */
    public static boolean insideBuildBox(int x, int y, int z) {
        for (AreaEntry entry : areas()) {
            if (inside(entry.limits(), x, y, z)) {
                return true;
            }
        }
        return false;
    }

    static final String UNLIMITED = "Unlimited";

    static boolean unlimited(SessionStore.Session session) {
        return session.room().getBoolean(UNLIMITED) && TestServerConfig.get().allowUnlimited;
    }

    /** Allowed space of a session's area (see {@link TestArea#limits}). */
    static int[] limits(SessionStore.Session session) {
        return area(session).limits(unlimited(session));
    }

    private static boolean inside(int[] box, double x, double y, double z) {
        return x >= box[0] && x < box[3] + 1 && y >= box[1] && y < box[4] + 1 && z >= box[2] && z < box[5] + 1;
    }

    private static boolean insideXZ(int[] box, double x, double z) {
        return x >= box[0] - 1 && x < box[3] + 2 && z >= box[2] - 1 && z < box[5] + 2;
    }

    /**
     * The collision box of the border (one block outside the allowed space on every side) of the area at (x, z),
     * or null (no area there).
     */
    static double[] borderBoxAt(double x, double z) {
        for (AreaEntry entry : areas()) {
            if (insideXZ(entry.limits(), x, z)) {
                return entry.outer();
            }
        }
        return null;
    }

    static double[] borderBoxOf(ServerPlayer player) {
        SessionStore.Session session = active.get(player.getUUID());
        if (session == null || session.state() != SessionState.IN_TEST) {
            return null;
        }
        SessionStore.Session owner = isGuest(session) ? hostOf(session) : session;
        return outer(owner == null ? limits(session) : limits(owner));
    }

    private static double[] outer(int[] box) {
        return new double[] {box[0] - 1, box[1] - 1, box[2] - 1, box[3] + 1, box[4] + 1, box[5] + 1};
    }

    private static SessionStore.Session hostOf(SessionStore.Session guest) {
        try {
            return active.get(UUID.fromString(guest.room().getString("Host")));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * "gamemode <mode>" for oneself (what F3+F4 / F3+N send) always works in the test world, cheats or commands
     * off: it only changes the test character. True when handled.
     */
    public static boolean quickGameMode(ServerPlayer player, String command) {
        if (!active.containsKey(player.getUUID())) {
            return false;
        }
        String[] parts = command.trim().replaceFirst("^/", "").toLowerCase(java.util.Locale.ROOT).split("\\s+");
        if (parts.length < 2 || parts.length > 3 || !parts[0].equals("gamemode")) {
            return false;
        }
        if (parts.length == 3 && !parts[2].equals("@s")
                && !parts[2].equals(player.getGameProfile().getName().toLowerCase(java.util.Locale.ROOT))) {
            return false;
        }
        net.minecraft.world.level.GameType mode = net.minecraft.world.level.GameType.byName(parts[1], null);
        if (mode == null) {
            return false;
        }
        player.setGameMode(mode);
        player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("commands.gamemode.success.self",
                net.minecraft.network.chat.Component.translatable("gameMode." + mode.getName())));
        return true;
    }

    /** True for a floor cell of an active test area (falling floor blocks are held there). */
    public static boolean isFloorCell(net.minecraft.core.BlockPos pos) {
        for (AreaEntry entry : areas()) {
            if (TestAreaBuilder.isFloor(entry.area(), pos)) {
                return true;
            }
        }
        return false;
    }

    /** The active area whose border box holds (x, z), or null. */
    static TestArea areaAt(double x, double z) {
        for (AreaEntry entry : areas()) {
            if (insideXZ(entry.limits(), x, z)) {
                return entry.area();
            }
        }
        return null;
    }

    /** The test area the player is in (owner or guest), or null. */
    static TestArea areaOf(ServerPlayer player) {
        SessionStore.Session session = active.get(player.getUUID());
        return session == null || session.state() != SessionState.IN_TEST ? null : area(session);
    }

    /** Room settings of the active area at (x, z), or null (no area there). */
    static CompoundTag roomAt(double x, double z) {
        for (AreaEntry entry : areas()) {
            if (insideXZ(entry.limits(), x, z)) {
                return entry.session().room();
            }
        }
        return null;
    }

    /** Areas of every owner in the test world now (for entity limits). */
    static java.util.List<TestArea> activeAreas() {
        java.util.List<TestArea> areas = new java.util.ArrayList<>();
        for (AreaEntry entry : areas()) {
            areas.add(entry.area());
        }
        return areas;
    }

    /** Marks a player carrying a test profile with the owner of the session (survives in the player's NBT). */
    private static final String OWNER_TAG = "tryitout_test_owner_";

    // ---- events ----

    /** A player joins: a session left half-way (crash, disconnect, server stop) is closed, unsaved. */
    static void onJoin(ServerPlayer player) {
        if (store == null) {
            return;
        }
        UUID id = player.getUUID();
        SessionStore.Session session = active.get(id);
        if (session != null && failedRestore.contains(id) && !player.getTags().contains(OWNER_TAG + id)
                && !TestWorld.isTestWorld(player.level())) {
            // The swap back failed before; the game has now loaded the real profile from the player file by itself.
            finish(player, session);
            ServerLevel testLevel = player.server.getLevel(TestWorld.DIMENSION);
            if (testLevel != null && !isGuest(session)) {
                clearArea(testLevel, session, player.getGameProfile().getName());
            }
            TestNetwork.send(player, new TestStatusPayload(false, "tryitout.test.recovered"));
            return;
        }
        recover(player, "tryitout.test.recovered"); // does nothing without an open session
        if (TestWorld.isTestWorld(player.level())) {
            sendOut(player);
        }
    }

    /** The host is gone: guests do not stay behind in a world nobody owns. */
    static void onQuit(ServerPlayer player) {
        SessionStore.Session session = active.get(player.getUUID());
        if (session != null && !isGuest(session)) {
            evacuateGuests(player.getUUID());
        }
    }

    /** Server stopping: put every test player back so their saved player data is the real one. */
    static void onServerStopping() {
        if (server == null) {
            return;
        }
        for (ServerPlayer player : java.util.List.copyOf(server.getPlayerList().getPlayers())) {
            if (active.containsKey(player.getUUID())) {
                recover(player, "tryitout.test.exited");
            }
        }
    }

    /** Retries writing finished sessions whose file was locked. */
    static void flushPending() {
        if (store == null || pendingDone.isEmpty()) {
            return;
        }
        pendingDone.entrySet().removeIf(entry -> {
            try {
                store.finish(entry.getKey(), entry.getValue());
                return true;
            } catch (IOException e) {
                return false;
            }
        });
    }

    /**
     * False for another object with this player's id: a mod's fake player acting for its owner, or the one a lost
     * connection left behind. Sessions are kept by id; the real profile must never go to such a double.
     */
    private static boolean isOnline(ServerPlayer player) {
        return player.server.getPlayerList().getPlayer(player.getUUID()) == player;
    }

    static void onPlayerTick(ServerPlayer player) {
        if (store == null || !isOnline(player)) {
            return;
        }
        TestProfiles.payHealth(player);
        if (!pendingDone.isEmpty() && player.server.getTickCount() % 20 == 0) {
            flushPending();
        }
        SessionStore.Session session = active.get(player.getUUID());
        boolean inTestLevel = TestWorld.isTestWorld(player.level());
        if (session == null) {
            if (inTestLevel) {
                recover(player, "tryitout.test.recovered");
                if (TestWorld.isTestWorld(player.level())) {
                    sendOut(player); // came in by /tp, a portal or another mod: no profile swap, not allowed
                }
            }
            return;
        }
        if (session.state() != SessionState.IN_TEST) {
            return;
        }
        if (!inTestLevel) {
            recover(player, "tryitout.test.left_unexpectedly"); // left by death, portal or a mod
            return;
        }
        // The border is an invisible wall; only someone who still got past it (a spectator flies through blocks,
        // a mod teleport) is set back just inside, where they were, without a message.
        SessionStore.Session owner = isGuest(session) ? hostOf(session) : session;
        int[] box = owner == null ? limits(session) : limits(owner);
        if (!inside(box, player.getX(), player.getY(), player.getZ())) {
            double x = Math.max(box[0] + 0.5, Math.min(box[3] + 0.5, player.getX()));
            double y = Math.max(box[1], Math.min(box[4] - 1.0, player.getY()));
            double z = Math.max(box[2] + 0.5, Math.min(box[5] + 0.5, player.getZ()));
            player.connection.teleport(x, y, z, player.getYRot(), player.getXRot());
            player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            player.fallDistance = 0.0F;
        }
        if (player.tickCount % 100 == 0 && !isGuest(session)) {
            // A crash must not forget where things were built: a small file, written off the server thread.
            TestDirtyChunks.persist(player.server, session.slot());
        }
    }

    static final String QUICK_SAVE = "Quick save";

    /** Largest test area size this server allows. */
    static int largestSize() {
        int best = TestArea.SIZES[0];
        for (int size : TestArea.SIZES) {
            if (size <= TestServerConfig.get().areaSize) {
                best = size;
            }
        }
        return best;
    }

    /**
     * Guests in an owner's area follow every change of it (size, unlimited, walls, rules...): their area is computed
     * from their own room copy, so the owner's room is copied over (keeping what belongs to the guest) and online
     * guests get the new settings and border right away, without leaving and coming back.
     */
    private static void syncGuests(MinecraftServer server, UUID owner) {
        SessionStore.Session host = active.get(owner);
        if (host == null) {
            return;
        }
        for (Map.Entry<UUID, SessionStore.Session> entry : new java.util.ArrayList<>(active.entrySet())) {
            SessionStore.Session guest = entry.getValue();
            if (!owner.toString().equals(guest.room().getString("Host"))) {
                continue;
            }
            CompoundTag room = host.room().copy();
            for (String own : new String[] {"Host", "Body"}) {
                room.remove(own);
                if (guest.room().contains(own)) {
                    room.put(own, guest.room().get(own).copy());
                }
            }
            room.remove("SavedAs");
            SessionStore.Session updated = new SessionStore.Session(guest.state(), guest.slot(), guest.real(),
                    guest.realDimension(), guest.x(), guest.y(), guest.z(), guest.yaw(), guest.pitch(), room);
            putActive(entry.getKey(), updated);
            store.saveSoon(entry.getKey(), updated);
            ServerPlayer online = server.getPlayerList().getPlayer(entry.getKey());
            if (online != null && TestWorld.isTestWorld(online.level())) {
                TestNetwork.sendSettings(online, settingsOf(online, updated));
            }
        }
    }

    /**
     * Floor, walls or ceiling become {@code blockId} ("" = back to the default). Only the room owner, only usable
     * blocks; cells still as built are swapped right away.
     */
    public static void setRoomBlock(ServerPlayer player, String part, String blockId) {
        SessionStore.Session session = active.get(player.getUUID());
        ServerLevel testLevel = player.server.getLevel(TestWorld.DIMENSION);
        if (session == null || session.state() != SessionState.IN_TEST || testLevel == null || isGuest(session)) {
            return;
        }
        String key = switch (part) {
            case "floor" -> RoomBlocks.FLOOR;
            case "wall" -> RoomBlocks.WALL;
            case "ceiling" -> RoomBlocks.CEILING;
            default -> null;
        };
        if (key == null) {
            return;
        }
        String id = blockId == null ? "" : blockId.trim();
        if (!id.isEmpty()) {
            ResourceLocation location = ResourceLocation.tryParse(id);
            if (location == null || !net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(location)
                    || !RoomBlocks.usable(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(location))) {
                TestNetwork.send(player, new TestStatusPayload(true, "tryitout.test.block_not_usable"));
                return;
            }
            id = location.toString();
        }
        CompoundTag before = session.room();
        CompoundTag after = before.copy();
        after.putString(key, id);
        try {
            if (key.equals(RoomBlocks.FLOOR)) {
                TestAreaBuilder.rebuildFloor(testLevel, area(session), before, after);
            } else {
                TestAreaBuilder.rebuildStructure(testLevel, area(session), before, after);
            }
            SessionStore.Session updated = new SessionStore.Session(session.state(), session.slot(), session.real(),
                    session.realDimension(), session.x(), session.y(), session.z(), session.yaw(), session.pitch(), after);
            store.saveSoon(player.getUUID(), updated);
            putActive(player.getUUID(), updated);
            TestNetwork.sendSettings(player, settingsOf(player, updated));
            syncGuests(player.server, player.getUUID());
        } catch (RuntimeException e) {
            TryItOut.LOGGER.error("TryItOut: changing the room block of {} failed",
                    player.getGameProfile().getName(), e);
        }
    }

    /**
     * Someone in the test world without a session. Normally their profile was never swapped and they only go to the
     * spawn point. An older TryItOut version could lose the session while the player file still held the test
     * character: its backup then has the real profile, which goes back on.
     */
    private static void sendOut(ServerPlayer player) {
        if (player.getTags().contains(OWNER_TAG + player.getUUID())) {
            Optional<SessionStore.Session> left = store.leftover(player.getUUID())
                    .filter(session -> TestProfiles.belongsTo(session.real(), player));
            if (left.isPresent()) {
                putActive(player.getUUID(), left.get());
                recover(player, "tryitout.test.recovered");
                return;
            }
        }
        ServerLevel overworld = player.server.overworld();
        var spawn = overworld.getSharedSpawnPos();
        teleport(player, overworld, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, player.getYRot(), 0.0F);
        TestNetwork.send(player, new TestStatusPayload(false, "tryitout.test.kicked_back"));
    }

    // ---- helpers ----

    private static TestArea area(SessionStore.Session session) {
        return TestArea.forSlot(session.slot(), session.size());
    }

    private static ServerLevel levelOrOverworld(String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        if (id != null) {
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
            if (level != null && !TestWorld.isTestWorld(level)) {
                return level;
            }
        }
        return server.getLevel(Level.OVERWORLD);
    }

    private static void teleport(ServerPlayer player, ServerLevel level, double x, double y, double z, float yaw,
            float pitch) {
        // Our own moves are the only ones allowed into or out of the test dimension.
        TestWorld.allowDimensionChange(() -> {
            try {
                player.teleportTo(level, x, y, z, yaw, pitch);
            } catch (RuntimeException | LinkageError e) {
                if (player.level() != level || !level.players().contains(player)) {
                    throw e;
                }
                // Other mods hear of the new dimension last of all: the move is done, one of them failing is no
                // reason to give up the swap half-way.
                TryItOut.LOGGER.warn("TryItOut: another mod failed when {} changed dimension",
                        player.getGameProfile().getName(), e);
            }
        });
    }

    /** Other players' tab list shows the new game mode. */
    private static void broadcastGameMode(ServerPlayer player) {
        player.server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(
                ClientboundPlayerInfoUpdatePacket.Action.UPDATE_GAME_MODE, player));
    }
}
