package com.ufuk.tryitout.world.light;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class LightGridTest {
    private static final int S = 9;

    private static int idx(int x, int y, int z) {
        return (y * S + z) * S + x;
    }

    @Test
    void torchFallsOffByOnePerBlockInOpenAir() {
        int[] emission = new int[S * S * S];
        int[] opacity = new int[S * S * S];
        emission[idx(4, 4, 4)] = 14;
        LightGrid grid = LightGrid.compute(S, S, S, emission, opacity);
        assertEquals(14, grid.block(4, 4, 4));
        assertEquals(13, grid.block(5, 4, 4));
        assertEquals(12, grid.block(5, 5, 4));
        assertEquals(10, grid.block(8, 4, 4));
    }

    @Test
    void opaqueWallStopsBlockLight() {
        int[] emission = new int[S * S * S];
        int[] opacity = new int[S * S * S];
        emission[idx(2, 4, 4)] = 15;
        // Full wall at x = 4 from floor to ceiling.
        for (int y = 0; y < S; y++) {
            for (int z = 0; z < S; z++) {
                opacity[idx(4, y, z)] = 15;
            }
        }
        LightGrid grid = LightGrid.compute(S, S, S, emission, opacity);
        assertEquals(0, grid.block(4, 4, 4));
        assertEquals(0, grid.block(6, 4, 4));
        assertEquals(13, grid.block(3, 5, 4));
    }

    @Test
    void skyFallsStraightDownUntilRoof() {
        int[] emission = new int[S * S * S];
        int[] opacity = new int[S * S * S];
        LightGrid open = LightGrid.compute(S, S, S, emission, opacity);
        assertEquals(15, open.sky(4, 0, 4));
        // Roof one layer high covering the middle, sides open: light under it comes in from the sides.
        for (int z = 1; z < S - 1; z++) {
            for (int x = 1; x < S - 1; x++) {
                opacity[idx(x, 5, z)] = 15;
            }
        }
        LightGrid roofed = LightGrid.compute(S, S, S, emission, opacity);
        assertEquals(0, roofed.sky(4, 5, 4));
        assertEquals(15, roofed.sky(0, 2, 4), "edge column is open sky");
        assertEquals(11, roofed.sky(4, 2, 4), "4 steps in from the open edge");
    }

    @Test
    void outsideTheBoxIsOpenSkyAndDark() {
        LightGrid grid = LightGrid.compute(2, 2, 2, new int[8], new int[8]);
        assertEquals(15, grid.sky(-1, 0, 0));
        assertEquals(0, grid.block(-1, 0, 0));
    }

    @Test
    void wrongArraySizeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> LightGrid.compute(2, 2, 2, new int[7], new int[8]));
    }

    /** The rules written as plainly as possible: repeat until nothing changes. */
    private static int[] slow(int n, int[] start, int[] opacity) {
        int[] light = start.clone();
        for (boolean changed = true; changed;) {
            changed = false;
            for (int i = 0; i < light.length; i++) {
                int x = i % n;
                int z = i / n % n;
                int y = i / n / n;
                int best = light[i];
                int[][] around = {{x + 1, y, z}, {x - 1, y, z}, {x, y + 1, z}, {x, y - 1, z}, {x, y, z + 1},
                        {x, y, z - 1}};
                for (int[] c : around) {
                    if (c[0] >= 0 && c[1] >= 0 && c[2] >= 0 && c[0] < n && c[1] < n && c[2] < n) {
                        best = Math.max(best, light[(c[1] * n + c[2]) * n + c[0]] - Math.max(1, opacity[i]));
                    }
                }
                if (best != light[i]) {
                    light[i] = best;
                    changed = true;
                }
            }
        }
        return light;
    }

    @Test
    void randomRoomsMatchThePlainRulesAlsoWhenTheGridIsReused() {
        java.util.Random random = new java.util.Random(7);
        int cells = S * S * S;
        LightGrid reused = LightGrid.compute(S, S, S, new int[cells], new int[cells]);
        for (int round = 0; round < 60; round++) {
            int[] emission = new int[cells];
            int[] opacity = new int[cells];
            for (int i = 0; i < cells; i++) {
                emission[i] = random.nextInt(40) == 0 ? random.nextInt(16) : 0;
                opacity[i] = random.nextInt(3) == 0 ? random.nextInt(16) : 0;
            }
            int[] sky = new int[cells];
            for (int x = 0; x < S; x++) {
                for (int z = 0; z < S; z++) {
                    int level = 15;
                    for (int y = S - 1; y >= 0; y--) {
                        level = Math.max(0, level - opacity[idx(x, y, z)]);
                        boolean edge = x == 0 || z == 0 || x == S - 1 || z == S - 1;
                        sky[idx(x, y, z)] = edge ? Math.max(level, 15 - Math.max(1, opacity[idx(x, y, z)])) : level;
                    }
                }
            }
            int[] expectedBlock = slow(S, emission, opacity);
            int[] expectedSky = slow(S, sky, opacity);
            reused.update(emission, opacity);
            for (int i = 0; i < cells; i++) {
                int x = i % S;
                int z = i / S % S;
                int y = i / S / S;
                assertEquals(expectedBlock[i], reused.block(x, y, z), "block light, round " + round);
                assertEquals(expectedSky[i], reused.sky(x, y, z), "sky light, round " + round);
            }
        }
    }
}
