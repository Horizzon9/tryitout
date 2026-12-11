package com.ufuk.tryitout.testworld;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TestServerConfigTest {
    @Test
    void defaultsWhenEmpty() {
        TestServerConfig.Values values = TestServerConfig.parse("{}");
        assertEquals(101, values.areaSize);
        assertEquals(3, values.saveLimit);
        assertTrue(values.allowFriends);
        assertTrue(values.extraCommands.isEmpty());
        assertTrue(values.invulnerable);
        assertTrue(values.allowDirectJoin);
        org.junit.jupiter.api.Assertions.assertFalse(values.restrictCommands);
    }

    @Test
    void valuesAreClamped() {
        TestServerConfig.Values values = TestServerConfig.parse("{\"areaSize\": 500, \"saveLimit\": -4}");
        assertEquals(TestServerConfig.MAX_AREA, values.areaSize);
        assertEquals(0, values.saveLimit);
        assertEquals(TestServerConfig.MIN_AREA, TestServerConfig.parse("{\"areaSize\": 1}").areaSize);
    }

    @Test
    void commandNamesAreCleaned() {
        TestServerConfig.Values values = TestServerConfig.parse(
                "{\"extraCommands\": [\" /Create \", \"create\", \"\", null, \"ponder\"]}");
        assertEquals(List.of("create", "ponder"), values.extraCommands);
    }

    @Test
    void oldFilesGetTheBigAreas() {
        // Written before version 2 with the old default: brought up to the new default.
        assertEquals(101, TestServerConfig.parse("{\"areaSize\": 25}").areaSize);
        // A value the owner chose stays, and so does 25 in an up-to-date file.
        assertEquals(15, TestServerConfig.parse("{\"areaSize\": 15}").areaSize);
        assertEquals(25, TestServerConfig.parse("{\"configVersion\": 2, \"areaSize\": 25}").areaSize);
    }

    @Test
    void version4BansReachOldFiles() {
        // A version 3 file keeps the admin's own list and gets the version 4 bans added once.
        TestServerConfig.Values old = TestServerConfig.parse(
                "{\"configVersion\": 3, \"bannedBlocks\": [\"mymod:portal\"], \"bannedItems\": []}");
        assertTrue(old.bannedBlocks.contains("mymod:portal"));
        assertTrue(old.bannedBlocks.containsAll(TestServerConfig.V4_BLOCKS));
        assertTrue(old.bannedItems.containsAll(TestServerConfig.V4_ITEMS));
        assertEquals(TestServerConfig.CONFIG_VERSION, old.configVersion);
        // An entry the admin removed from a version 4 file stays removed.
        TestServerConfig.Values current = TestServerConfig.parse(
                "{\"configVersion\": 4, \"bannedBlocks\": [\"mymod:portal\"], \"bannedItems\": []}");
        assertEquals(List.of("mymod:portal"), current.bannedBlocks);
        assertTrue(current.bannedItems.isEmpty());
    }

    @Test
    void defaultsHoldTheVersion4BansOnce() {
        TestServerConfig.Values values = TestServerConfig.parse("{}");
        assertTrue(values.bannedBlocks.containsAll(TestServerConfig.V4_BLOCKS));
        assertTrue(values.bannedBlocks.contains("refinedstorage:red_network_transmitter"));
        assertTrue(values.bannedBlocks.contains("powah:ender_cell_nitro"));
        assertEquals(values.bannedBlocks.size(), new java.util.HashSet<>(values.bannedBlocks).size());
    }
}
