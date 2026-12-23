package com.ufuk.tryitout.world.light;

import com.ufuk.tryitout.safety.FaultRegistry;
import com.ufuk.tryitout.safety.Safe;
import com.ufuk.tryitout.safety.SandboxGuard;
import com.ufuk.tryitout.world.SandboxBounds;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The scene's light map: a {@link LightGrid} over the box plus a one-block air border and one layer of sky
 * above it, brought up to date lazily when the world's version changes, and only computed again when a change
 * touched light (most do not). Emission and opacity come from the blocks themselves (modded overrides included),
 * each call guarded.
 */
public final class SceneLighting {
    private static final int BORDER = 1;

    private LightGrid grid;
    private int[] emission = {};
    private int[] opacity = {};
    /** The previous contents, to see whether anything changed; swapped with the two above on every look. */
    private int[] lastEmission = {};
    private int[] lastOpacity = {};
    private int builtVersion = -1;
    private int originX;
    private int originY;
    private int originZ;
    private boolean computing;

    /** Recomputes when {@code version} differs from the last build. */
    public void ensure(int version, SandboxBounds bounds, BlockGetter level, Map<BlockPos, BlockState> states,
            FaultRegistry faults) {
        if (computing || (version == builtVersion && grid != null)) {
            return; // a block asking for light while we compute gets the previous grid
        }
        computing = true;
        try {
            rebuild(version, bounds, level, states, faults);
        } finally {
            computing = false;
        }
    }

    private void rebuild(int version, SandboxBounds bounds, BlockGetter level, Map<BlockPos, BlockState> states,
            FaultRegistry faults) {
        builtVersion = version;
        int sizeX = bounds.size() + 2 * BORDER;
        int sizeZ = bounds.size() + 2 * BORDER;
        int sizeY = bounds.height() + 1;
        boolean sameBox = grid != null && grid.hasSize(sizeX, sizeY, sizeZ) && originX == bounds.minX() - BORDER
                && originY == bounds.minY() && originZ == bounds.minZ() - BORDER;
        if (sameBox) {
            int[] swap = lastEmission;
            lastEmission = emission;
            emission = swap;
            swap = lastOpacity;
            lastOpacity = opacity;
            opacity = swap;
            Arrays.fill(emission, 0);
            Arrays.fill(opacity, 0);
        } else {
            originX = bounds.minX() - BORDER;
            originY = bounds.minY();
            originZ = bounds.minZ() - BORDER;
            int cells = sizeX * sizeY * sizeZ;
            emission = new int[cells];
            opacity = new int[cells];
            lastEmission = new int[cells];
            lastOpacity = new int[cells];
        }
        try (SandboxGuard.Scope ignored = SandboxGuard.enter()) {
            for (Map.Entry<BlockPos, BlockState> entry : states.entrySet()) {
                BlockPos at = entry.getKey();
                int x = at.getX() - originX;
                int y = at.getY() - originY;
                int z = at.getZ() - originZ;
                if (x >= 0 && y >= 0 && z >= 0 && x < sizeX && y < sizeY && z < sizeZ) {
                    read(level, at, entry.getValue(), (y * sizeZ + z) * sizeX + x, faults);
                }
            }
        }
        if (!sameBox) {
            grid = LightGrid.compute(sizeX, sizeY, sizeZ, emission, opacity);
        } else if (!Arrays.equals(emission, lastEmission) || !Arrays.equals(opacity, lastOpacity)) {
            grid.update(emission, opacity);
        }
    }

    private void read(BlockGetter level, BlockPos at, BlockState state, int i, FaultRegistry faults) {
        if (faults.count() == 0) {
            try { // the usual case, without a key per block
                emission[i] = state.getLightEmission();
                opacity[i] = state.getLightBlock(level, at);
                return;
            } catch (RuntimeException | LinkageError | StackOverflowError e) {
                // once more below, where the failure is recorded
            }
        }
        String key = "light@" + at.getX() + "," + at.getY() + "," + at.getZ();
        emission[i] = Safe.get(faults, key, state::getLightEmission, 0);
        opacity[i] = Safe.get(faults, key, () -> state.getLightBlock(level, at), 15);
    }

    public int block(BlockPos pos) {
        return grid == null ? 0 : grid.block(pos.getX() - originX, pos.getY() - originY, pos.getZ() - originZ);
    }

    public int sky(BlockPos pos) {
        if (grid == null) {
            return LightGrid.MAX;
        }
        return grid.sky(pos.getX() - originX, pos.getY() - originY, pos.getZ() - originZ);
    }
}
