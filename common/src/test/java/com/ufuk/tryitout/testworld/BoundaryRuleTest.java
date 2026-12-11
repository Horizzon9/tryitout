package com.ufuk.tryitout.testworld;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BoundaryRuleTest {
    @Test
    void lookupsAcrossTheBorderDuringATickAreCut() {
        assertTrue(BoundaryRule.blocks(true, false, true, false, false));
        assertTrue(BoundaryRule.blocks(true, false, false, true, false));
    }

    @Test
    void lookupsOnOneSideStayOpen() {
        assertFalse(BoundaryRule.blocks(true, true, true, true, false));
        assertFalse(BoundaryRule.blocks(true, false, false, false, false));
        assertFalse(BoundaryRule.blocks(true, false, true, true, false));
    }

    @Test
    void outsideATickOrInOwnCodeNothingIsCut() {
        assertFalse(BoundaryRule.blocks(false, false, true, false, false));
        assertFalse(BoundaryRule.blocks(true, false, true, false, true));
    }

    @Test
    void realDimensionsAreLinksToCut() {
        assertTrue(BoundaryRule.isRealDimension("minecraft:overworld"));
        assertTrue(BoundaryRule.isRealDimension("minecraft:the_nether"));
        assertTrue(BoundaryRule.isRealDimension("compactmachines:compact_world"));
        assertTrue(BoundaryRule.isRealDimension("ae2:spatial_storage"));
    }

    @Test
    void theTestWorldAndNonIdsAreNot() {
        assertFalse(BoundaryRule.isRealDimension(BoundaryRule.TEST_DIMENSION));
        assertFalse(BoundaryRule.isRealDimension(null));
        assertFalse(BoundaryRule.isRealDimension(""));
        assertFalse(BoundaryRule.isRealDimension("overworld"));
        assertFalse(BoundaryRule.isRealDimension("minecraft:"));
        assertFalse(BoundaryRule.isRealDimension(":overworld"));
        assertFalse(BoundaryRule.isRealDimension("Minecraft:Overworld"));
        assertFalse(BoundaryRule.isRealDimension("a:b:c"));
        assertFalse(BoundaryRule.isRealDimension("hello world:x"));
    }

    @Test
    void aModLinkCrossesOnlyWithExactlyOneEndInTheTestWorld() {
        assertTrue(BoundaryRule.linkCrosses(BoundaryRule.TEST_DIMENSION, "minecraft:overworld"));
        assertTrue(BoundaryRule.linkCrosses("minecraft:the_nether", BoundaryRule.TEST_DIMENSION));
        assertFalse(BoundaryRule.linkCrosses(BoundaryRule.TEST_DIMENSION, BoundaryRule.TEST_DIMENSION));
        assertFalse(BoundaryRule.linkCrosses("minecraft:overworld", "minecraft:the_nether"));
        assertFalse(BoundaryRule.linkCrosses(null, BoundaryRule.TEST_DIMENSION));
        assertFalse(BoundaryRule.linkCrosses(BoundaryRule.TEST_DIMENSION, null));
    }
}
