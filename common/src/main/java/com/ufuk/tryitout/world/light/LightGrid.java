package com.ufuk.tryitout.world.light;

import java.util.Arrays;

/**
 * Block and sky light of the scene's box, computed from scratch with a flood fill. Its arrays are reused by
 * {@link #update} (a 101x101 scene has 360 000 cells). Pure: no Minecraft classes.
 *
 * <p>Rules follow vanilla closely: light drops by {@code max(1, opacity)} of the cell it enters; sky light
 * falls straight down through fully transparent cells without loss; cells outside the box are open air.
 */
public final class LightGrid {
    public static final int MAX = 15;

    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final int[] block;
    private final int[] sky;
    /** Cells whose neighbours are still to be lit: a ring buffer of packed positions (its length a power of two). */
    private int[] queue = new int[1 << 10];
    private int head;
    private int tail;

    private LightGrid(int sizeX, int sizeY, int sizeZ) {
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.block = new int[sizeX * sizeY * sizeZ];
        this.sky = new int[sizeX * sizeY * sizeZ];
    }

    /**
     * @param emission light emitted per cell (0..15), index {@code (y * sizeZ + z) * sizeX + x}
     * @param opacity light blocked per cell (0..15), same indexing
     */
    public static LightGrid compute(int sizeX, int sizeY, int sizeZ, int[] emission, int[] opacity) {
        LightGrid grid = new LightGrid(sizeX, sizeY, sizeZ);
        grid.update(emission, opacity);
        return grid;
    }

    public boolean hasSize(int x, int y, int z) {
        return sizeX == x && sizeY == y && sizeZ == z;
    }

    /** Computes everything again for other contents of the same box. */
    public void update(int[] emission, int[] opacity) {
        if (emission.length != block.length || opacity.length != block.length) {
            throw new IllegalArgumentException("arrays must have " + block.length + " cells");
        }
        for (int i = 0; i < block.length; i++) {
            block[i] = clamp(emission[i]);
        }
        spread(block, opacity);
        fillSky(opacity);
        spread(sky, opacity);
    }

    public int index(int x, int y, int z) {
        return (y * sizeZ + z) * sizeX + x;
    }

    public boolean inside(int x, int y, int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < sizeX && y < sizeY && z < sizeZ;
    }

    public int block(int x, int y, int z) {
        return inside(x, y, z) ? block[index(x, y, z)] : 0;
    }

    /** Sky light; above and around the box it is open sky (15). */
    public int sky(int x, int y, int z) {
        return inside(x, y, z) ? sky[index(x, y, z)] : MAX;
    }

    private void fillSky(int[] opacity) {
        Arrays.fill(sky, 0);
        for (int z = 0; z < sizeZ; z++) {
            for (int x = 0; x < sizeX; x++) {
                int level = MAX;
                for (int y = sizeY - 1; y >= 0; y--) {
                    int cellOpacity = clamp(opacity[index(x, y, z)]);
                    level = cellOpacity == 0 ? level : Math.max(0, level - cellOpacity);
                    sky[index(x, y, z)] = level;
                }
            }
        }
        // Open sky around the box lights its sides too.
        for (int y = 0; y < sizeY; y++) {
            for (int z = 0; z < sizeZ; z++) {
                boolean edge = z == 0 || z == sizeZ - 1;
                for (int x = 0; x < sizeX; x += edge ? 1 : Math.max(1, sizeX - 1)) {
                    int i = index(x, y, z);
                    sky[i] = Math.max(sky[i], MAX - Math.max(1, clamp(opacity[i])));
                }
            }
        }
    }

    /** Lights the neighbours of every lit cell, then of those that got brighter, until nothing changes. */
    private void spread(int[] light, int[] opacity) {
        head = 0;
        tail = 0;
        for (int y = 0, i = 0; y < sizeY; y++) {
            for (int z = 0; z < sizeZ; z++) {
                for (int x = 0; x < sizeX; x++, i++) {
                    if (light[i] > 1) {
                        neighbours(x, y, z, i, light, opacity);
                    }
                }
            }
        }
        while (head != tail) {
            int cell = queue[head];
            head = (head + 1) & (queue.length - 1);
            int x = cell & 0x3FF;
            int z = cell >> 10 & 0x3FF;
            int y = cell >> 20 & 0x3FF;
            neighbours(x, y, z, index(x, y, z), light, opacity);
        }
    }

    private void neighbours(int x, int y, int z, int i, int[] light, int[] opacity) {
        int current = light[i];
        int layer = sizeX * sizeZ;
        if (x + 1 < sizeX) {
            enter(x + 1, y, z, i + 1, current, light, opacity);
        }
        if (x > 0) {
            enter(x - 1, y, z, i - 1, current, light, opacity);
        }
        if (z + 1 < sizeZ) {
            enter(x, y, z + 1, i + sizeX, current, light, opacity);
        }
        if (z > 0) {
            enter(x, y, z - 1, i - sizeX, current, light, opacity);
        }
        if (y + 1 < sizeY) {
            enter(x, y + 1, z, i + layer, current, light, opacity);
        }
        if (y > 0) {
            enter(x, y - 1, z, i - layer, current, light, opacity);
        }
    }

    private void enter(int x, int y, int z, int i, int from, int[] light, int[] opacity) {
        int next = from - Math.max(1, clamp(opacity[i]));
        if (next <= light[i]) {
            return;
        }
        light[i] = next;
        if (next > 1) {
            queue[tail] = x | z << 10 | y << 20;
            tail = (tail + 1) & (queue.length - 1);
            if (tail == head) {
                grow();
            }
        }
    }

    private void grow() {
        int[] bigger = new int[queue.length * 2];
        int first = queue.length - head;
        System.arraycopy(queue, head, bigger, 0, first);
        System.arraycopy(queue, 0, bigger, first, head);
        head = 0;
        tail = queue.length;
        queue = bigger;
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(MAX, value));
    }
}
