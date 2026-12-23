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
    void nothingIsBannedByDefault() {
        TestServerConfig.Values values = TestServerConfig.parse("{}");
        assertTrue(values.bannedBlocks.isEmpty());
        assertTrue(values.bannedItems.isEmpty());
        assertEquals(TestServerConfig.CONFIG_VERSION, values.configVersion);
    }

    @Test
    void oldFilesLoseTheOldDefaultsButKeepTheAdminsOwn() {
        for (int version = 0; version < 5; version++) {
            TestServerConfig.Values old = TestServerConfig.parse("{\"configVersion\": " + version
                    + ", \"bannedBlocks\": [\"mymod:portal\", \"enderstorage:ender_chest\","
                    + " \"powah:ender_cell_nitro\", \"refinedstorage:red_network_transmitter\"],"
                    + " \"bannedItems\": [\"ae2:wireless_terminal\", \"mymod:wand\"]}");
            assertEquals(List.of("mymod:portal"), old.bannedBlocks);
            assertEquals(List.of("mymod:wand"), old.bannedItems);
        }
    }

    @Test
    void aBanTheAdminAddsNowStays() {
        TestServerConfig.Values values = TestServerConfig.parse(
                "{\"configVersion\": 5, \"bannedBlocks\": [\"enderstorage:ender_chest\"]}");
        assertEquals(List.of("enderstorage:ender_chest"), values.bannedBlocks);
    }
}
