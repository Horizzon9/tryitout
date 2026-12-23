package com.ufuk.tryitout.neoforge;

import com.ufuk.tryitout.testworld.TestSwaps;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The mods that keep world-wide storage in their own fields, each read in its jar (versions in the comments). By
 * reflection: none of them is a dependency. See {@link TestSwaps} for what happens with it.
 */
final class ModStorage {
    private static final String STORAGE_REQUESTS = "me.almana.logisticsnetworks.integration.storage.";

    private ModStorage() {
    }

    static void register() {
        TestSwaps.register("mekanism", ModStorage::mekanism);
        TestSwaps.register("ae2lt", ModStorage::ae2LightningTech);
        TestSwaps.register("thunderbolt", (mod, server) -> mod.field(
                field("com.moakiee.thunderbolt.core.storage.cell.IndexedCellStorageSavedData", "cached"), null, null));
        TestSwaps.register("enderstorage", ModStorage::enderStorage);
        TestSwaps.register("create", ModStorage::create);
        TestSwaps.register("numismatics", ModStorage::numismatics);
        TestSwaps.register("fluxnetworks", ModStorage::fluxNetworks);
        TestSwaps.register("excessive_utilities", ModStorage::excessiveUtilities);
        TestSwaps.register("refurbished_furniture", ModStorage::refurbishedFurniture);
        TestSwaps.register("yigd", ModStorage::youreInGraveDanger);
        TestSwaps.register("buildinggadgets2", ModStorage::buildingGadgets);
        TestSwaps.register("logisticsnetworks", ModStorage::logisticsNetworks);
    }

    /** Mekanism 10.7.19: frequencies (QIO, entangloporter, teleporter, security) and personal storage. */
    @SuppressWarnings("unchecked")
    private static void mekanism(TestSwaps.Mod mod, MinecraftServer server) throws ReflectiveOperationException {
        Class<?> manager = type("mekanism.common.lib.frequency.FrequencyManager");
        Class<?> wrapper = type("mekanism.common.lib.frequency.FrequencyManagerWrapper");
        Class<?> frequency = type("mekanism.common.lib.frequency.FrequencyType");
        Field publicManager = field(wrapper, "publicManager");
        Field wrapperOf = field(frequency, "managerWrapper");
        Field kindOf = field(wrapper, "type");
        Method newWrapper = method(wrapper, "create", frequency, kindOf.getType());
        Set<Object> managers = (Set<Object>) field(manager, "managers").get(null);
        Set<Object> testManagers = new LinkedHashSet<>();
        for (Object frequencyType : ((Map<?, ?>) field(frequency, "registryMap").get(null)).values()) {
            Object live = wrapperOf.get(frequencyType);
            Object fresh = newWrapper.invoke(null, frequencyType, kindOf.get(live));
            Object created = publicManager.get(fresh);
            if (created != null) {
                // A manager adds itself to the list of all managers; that would load and save the real data twice.
                managers.remove(created);
                testManagers.add(created);
            }
            mod.twin(live, fresh);
        }
        List<Object> publicManagers = List.copyOf(testManagers);
        mod.field(field(manager, "managers"), null, testManagers);
        mod.field(field(manager, "loaded"), null, true);
        mod.field(field("mekanism.common.lib.inventory.personalstorage.PersonalStorageManager",
                "STORAGE_BY_PLAYER_UUID"), null, new LinkedHashMap<>());
        Method load = method(manager, "createOrLoad");
        mod.onStart(started -> {
            for (Object created : publicManagers) {
                load.invoke(created);
            }
        });
        Method tick = method(manager, "tick", boolean.class);
        mod.onTick(running -> tick.invoke(null, running.tickRateManager().runsNormally()));
    }

    /** AE2 Lightning Tech 2.1.5: wireless frequencies, links and energy, all driven by the server tick. */
    private static void ae2LightningTech(TestSwaps.Mod mod, MinecraftServer server)
            throws ReflectiveOperationException {
        Class<?> frequencies = type("com.moakiee.ae2lt.grid.WirelessFrequencyManager");
        Class<?> links = type("com.moakiee.ae2lt.grid.wirelesslink.WirelessLinkRegistry");
        Class<?> endpoints = type("com.moakiee.ae2lt.logic.energy.WirelessEnergyEndpoints");
        Class<?> admissions = type("com.moakiee.ae2lt.logic.energy.WirelessEnergyAdmissions");
        for (Class<?> each : List.of(frequencies, links, endpoints, admissions)) {
            mod.field(field(each, "instance"), null, null);
        }
        mod.field(field(endpoints, "owner"), null, null);
        mod.field(field(admissions, "owner"), null, null);
        Method startFrequencies = method(frequencies, "onServerStart", MinecraftServer.class);
        Method startLinks = method(links, "onServerStart", MinecraftServer.class);
        Method endpointsOf = method(endpoints, "get", MinecraftServer.class);
        Method admissionsOf = method(admissions, "get", MinecraftServer.class);
        mod.onStart(started -> {
            startFrequencies.invoke(null, started);
            startLinks.invoke(null, started);
            endpointsOf.invoke(null, started);
            admissionsOf.invoke(null, started);
        });
        Method validations = method(endpoints, "tickValidations", MinecraftServer.class);
        Method bulk = method(endpoints, "tickBulkConnections", MinecraftServer.class);
        Method tickAdmissions = method(admissions, "tick", MinecraftServer.class);
        Method tickEndpoints = method(endpoints, "tick", MinecraftServer.class);
        Method flush = method(frequencies, "flushPendingDeviceNotifications");
        Method linksOf = method(links, "get", MinecraftServer.class);
        Method tickLinks = method(links, "tick", MinecraftServer.class);
        mod.onTick(running -> { // the order of AE2LightningTech#onServerTickPost
            Object energy = endpointsOf.invoke(null, running);
            validations.invoke(energy, running);
            bulk.invoke(energy, running);
            tickAdmissions.invoke(admissionsOf.invoke(null, running), running);
            tickEndpoints.invoke(energy, running);
            flush.invoke(null);
            Object registry = linksOf.invoke(null, running);
            if (registry != null) {
                tickLinks.invoke(registry, running);
            }
        });
    }

    /**
     * EnderStorage 2.13 (and add-ons that store through it): own files in {@code <world>/EnderStorage}. The test
     * world's manager gets a folder of its own; the mod saves it with the test dimension.
     */
    private static void enderStorage(TestSwaps.Mod mod, MinecraftServer server)
            throws ReflectiveOperationException, IOException {
        Class<?> manager = type("codechicken.enderstorage.manager.EnderStorageManager");
        Constructor<?> create = manager.getDeclaredConstructor(boolean.class);
        create.setAccessible(true);
        Object test = create.newInstance(false); // has read the real files: replaced below, before anyone uses it
        Field saveDir = field(manager, "saveDir");
        File folder = new File(((File) saveDir.get(test)).getParentFile(), "EnderStorage_tryitout");
        if (!folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("cannot create " + folder);
        }
        File[] files = {new File(folder, "data1.dat"), new File(folder, "data2.dat"), new File(folder, "lock.dat")};
        int saveTo = 0;
        CompoundTag saved = new CompoundTag();
        if (files[2].length() > 0) {
            try (FileInputStream lock = new FileInputStream(files[2])) {
                saveTo = (lock.read() ^ 1) & 1;
            }
            File last = files[saveTo ^ 1];
            if (last.exists()) {
                saved = NbtIo.readCompressed(last.toPath(), NbtAccounter.unlimitedHeap());
            }
        }
        saveDir.set(test, folder);
        field(manager, "saveFiles").set(test, files);
        field(manager, "saveTo").setInt(test, saveTo);
        field(manager, "saveTag").set(test, saved);
        mod.field(field(manager, "serverManager"), null, test);
    }

    /** Create 6.0.10: trains, tracks and stock networks; both managers only tick with the overworld. */
    private static void create(TestSwaps.Mod mod, MinecraftServer server) throws ReflectiveOperationException {
        Class<?> trains = type("com.simibubi.create.content.trains.GlobalRailwayManager");
        Class<?> logistics = type("com.simibubi.create.content.logistics.packagerLink.GlobalLogisticsManager");
        Object liveTrains = field("com.simibubi.create.Create", "RAILWAYS").get(null);
        Object liveLogistics = field("com.simibubi.create.Create", "LOGISTICS").get(null);
        mod.twin(liveTrains, trains.getConstructor().newInstance());
        mod.twin(liveLogistics, logistics.getConstructor().newInstance());
        mod.field(field("com.simibubi.create.content.trains.display.GlobalTrainDisplayData", "statusByDestination"),
                null, new LinkedHashMap<>());
        Method loadTrains = method(trains, "levelLoaded", LevelAccessor.class);
        Method loadLogistics = method(logistics, "levelLoaded", LevelAccessor.class);
        mod.onStart(started -> {
            loadTrains.invoke(liveTrains, started.overworld());
            loadLogistics.invoke(liveLogistics, started.overworld());
        });
        Method tickTrains = method(trains, "tick", Level.class);
        Method tickLogistics = method(logistics, "tick", Level.class);
        Field sync = field(trains, "sync");
        Method tickSync = method(sync.getType(), "serverTick");
        mod.onTick(running -> {
            tickTrains.invoke(liveTrains, running.overworld());
            tickLogistics.invoke(liveLogistics, running.overworld());
            tickSync.invoke(sync.get(liveTrains));
        });
    }

    /** Numismatics 1.0.20: bank accounts by player. */
    private static void numismatics(TestSwaps.Mod mod, MinecraftServer server) throws ReflectiveOperationException {
        Class<?> bank = type("dev.ithundxr.createnumismatics.content.backend.GlobalBankManager");
        Object live = field("dev.ithundxr.createnumismatics.Numismatics", "BANK").get(null);
        mod.twin(live, bank.getConstructor().newInstance());
        Method load = method(bank, "levelLoaded", LevelAccessor.class);
        mod.onStart(started -> load.invoke(live, started.overworld()));
    }

    /** Flux Networks 8.0.0: the data is redirected, its networks only move energy in the server tick. */
    private static void fluxNetworks(TestSwaps.Mod mod, MinecraftServer server) throws ReflectiveOperationException {
        Method all = method(type("sonar.fluxnetworks.common.connection.FluxNetworkData"), "getAllNetworks");
        Method tick = method(type("sonar.fluxnetworks.common.connection.FluxNetwork"), "onEndServerTick");
        mod.onTick(running -> {
            for (Object network : (Collection<?>) all.invoke(null)) {
                tick.invoke(network);
            }
        });
    }

    /** Excessive Utilities 1.13: grid power and rainbow generators, redirected, ticked with the overworld. */
    private static void excessiveUtilities(TestSwaps.Mod mod, MinecraftServer server)
            throws ReflectiveOperationException {
        String handlers = "dev.aaronhowser.mods.excessive_utilities.handler.";
        List<Object[]> parts = new ArrayList<>();
        for (String name : List.of("grid_power.GridPowerHandler", "rainbow_generator.RainbowGeneratorHandler")) {
            Class<?> handler = type(handlers + name);
            Object companion = field(handler, "Companion").get(null);
            parts.add(new Object[] {method(companion.getClass(), "get", ServerLevel.class), companion,
                    method(handler, "tick", ServerLevel.class)});
        }
        mod.onTick(running -> {
            for (Object[] part : parts) {
                Object handler = ((Method) part[0]).invoke(part[1], running.overworld());
                ((Method) part[2]).invoke(handler, running.overworld());
            }
        });
    }

    /** Refurbished Furniture 1.0.22: mail is redirected, but delivered in the server tick. */
    private static void refurbishedFurniture(TestSwaps.Mod mod, MinecraftServer server)
            throws ReflectiveOperationException {
        Class<?> service = type("com.mrcrayfish.furniture.refurbished.mail.DeliveryService");
        Method get = method(service, "get", MinecraftServer.class);
        Method tick = method(service, "serverTick");
        mod.onTick(running -> {
            Optional<?> found = (Optional<?>) get.invoke(null, running);
            if (found.isPresent()) {
                tick.invoke(found.get());
            }
        });
    }

    /** You're in Grave Danger 2.0.13: graves are placed and removed by work queued for the end of the tick. */
    @SuppressWarnings("unchecked")
    private static void youreInGraveDanger(TestSwaps.Mod mod, MinecraftServer server)
            throws ReflectiveOperationException {
        Field queue = field("com.b1n_ry.yigd.Yigd", "END_OF_TICK");
        mod.field(queue, null, new ArrayList<>());
        mod.onTick(running -> {
            List<Runnable> waiting = (List<Runnable>) queue.get(null);
            if (!waiting.isEmpty()) {
                List<Runnable> now = List.copyOf(waiting);
                waiting.clear();
                now.forEach(Runnable::run);
            }
        });
    }

    /** Building Gadgets 2 21.1.1: a queue of builds per player, worked off in the server tick wherever they are. */
    @SuppressWarnings("unchecked")
    private static void buildingGadgets(TestSwaps.Mod mod, MinecraftServer server)
            throws ReflectiveOperationException {
        Class<?> handler = type("com.direwolf20.buildinggadgets2.common.events.ServerTickHandler");
        Field queue = field(handler, "buildMap");
        Map<Object, Object> builds = (Map<Object, Object>) queue.get(null);
        mod.field(queue, null, new LinkedHashMap<>());
        Method tick = method(handler, "handleTickEndEvent", ServerTickEvent.Pre.class);
        mod.onTick(running -> tick.invoke(null, new ServerTickEvent.Pre(() -> true, running)));
        Field playerId = field("com.direwolf20.buildinggadgets2.common.events.ServerBuildList", "playerUUID");
        // Otherwise the build goes on with the other profile's items (and hands its drops to it).
        mod.onLeave(player -> removeOf(builds.values(), playerId, player.getUUID(), null));
    }

    /** Logistics Networks 1.18.1: networks run in the server tick; open requests hold items of the player. */
    private static void logisticsNetworks(TestSwaps.Mod mod, MinecraftServer server)
            throws ReflectiveOperationException {
        Class<?> registry = type("me.almana.logisticsnetworks.data.NetworkRegistry");
        Method get = method(registry, "get", ServerLevel.class);
        Method process = method(registry, "processDirtyNetworks", MinecraftServer.class);
        mod.onTick(running -> process.invoke(get.invoke(null, running.overworld()), running));

        Collection<?> supplies = ((Map<?, ?>) field(STORAGE_REQUESTS + "StorageSupplyRequests", "ACTIVE").get(null))
                .values();
        Field supplyPlayer = field(STORAGE_REQUESTS + "StorageSupplyRequests$Request", "player");
        Method cancelSupply = method(type(STORAGE_REQUESTS + "StorageSupplyRequests$Request"), "cancel");
        Collection<?> upgrades = (Collection<?>) field(STORAGE_REQUESTS + "StorageUpgradeRequests", "REQUESTS")
                .get(null);
        Field upgradePlayer = field(STORAGE_REQUESTS + "StorageUpgradeRequests$UpgradeRequest", "playerId");
        Method cancelUpgrade = method(type(STORAGE_REQUESTS + "StorageUpgradeRequests$UpgradeRequest"), "cancel");
        Collection<?> placements = ((Map<?, ?>) field(STORAGE_REQUESTS + "StorageNodePlacementRequests", "GROUPS")
                .get(null)).values();
        Field placementPlayer = field(STORAGE_REQUESTS + "StorageNodePlacementRequests$PlacementGroup", "playerId");
        Method cancelPlacement = method(type(STORAGE_REQUESTS + "StorageNodePlacementRequests$PlacementGroup"),
                "cancel");
        mod.onLeave(player -> {
            removeOf(supplies, supplyPlayer, player, cancelSupply);
            removeOf(upgrades, upgradePlayer, player.getUUID(), cancelUpgrade);
            removeOf(placements, placementPlayer, player.getUUID(), cancelPlacement);
        });
    }

    /** Takes out every entry whose {@code field} is {@code owner}, after calling {@code end} on it. */
    private static void removeOf(Collection<?> entries, Field field, Object owner, Method end)
            throws ReflectiveOperationException {
        for (Object entry : new ArrayList<>(entries)) {
            if (owner.equals(field.get(entry))) {
                if (end != null) {
                    end.invoke(entry); // may already take the entry out
                }
                entries.remove(entry);
            }
        }
    }

    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(name);
    }

    private static Field field(String owner, String name) throws ReflectiveOperationException {
        return field(type(owner), name);
    }

    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Method method(Class<?> owner, String name, Class<?>... parameters)
            throws ReflectiveOperationException {
        Method method = owner.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }
}
