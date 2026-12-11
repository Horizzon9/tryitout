package com.ufuk.tryitout.testworld;

import com.ufuk.tryitout.TryItOut;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;

/**
 * Layer 1 of the test world border (mod independent): while a level ticks on the server thread, capability
 * lookups (item / fluid / energy handlers of blocks and entities) that would reach from the test world into
 * another level, or from another level into the test world, find nothing. Pipes, cables, wireless nodes and the
 * like that hold a position in the other world simply see an empty spot; inside one world everything works.
 *
 * <p>The ticking level is set by the loader (NeoForge: level tick events around {@code ServerLevel#tick}); the
 * lookups are cut by loader mixins (NeoForge: {@code BlockCapability}, {@code BlockCapabilityCache},
 * {@code EntityCapability}). Fabric has no such lookups and sets nothing: everything here stays a no-op there.
 *
 * <p>Not covered (layer 2, per mod): lookups outside a level tick (a player's GUI, packets, server tick events),
 * storage shared by frequency or channel instead of a block, mods that keep their own network objects, links kept
 * inside items. Direct {@code Level#getBlockEntity} calls are deliberately not cut (see AI_MEMORY).
 */
public final class TestBoundary {
    private static Level[] stack = new Level[8];
    private static int depth;
    private static Level current;
    private static Thread owner;
    private static int allowedDepth;
    private static TickingBlockEntity ticking;

    private static final Set<String> LOGGED = new HashSet<>();
    private static Object lastLogCaller;
    private static Level lastLogTarget;

    private TestBoundary() {
    }

    /** A server level starts ticking (nested calls restore the previous one in {@link #leave}). */
    public static void enter(Level level) {
        if (level == null || level.isClientSide()) {
            return;
        }
        if (depth == stack.length) {
            Level[] bigger = new Level[stack.length * 2];
            System.arraycopy(stack, 0, bigger, 0, stack.length);
            stack = bigger;
        }
        stack[depth++] = current;
        current = level;
        owner = Thread.currentThread();
    }

    /** The level that {@link #enter} started is done ticking. */
    public static void leave(Level level) {
        if (level == null || level.isClientSide() || depth == 0) {
            return;
        }
        depth--;
        current = stack[depth];
        stack[depth] = null;
    }

    /** Server stopped (or started): nothing is ticking, nothing is remembered. */
    public static void reset() {
        for (int i = 0; i < depth; i++) {
            stack[i] = null;
        }
        depth = 0;
        current = null;
        owner = null;
        allowedDepth = 0;
        ticking = null;
        LOGGED.clear();
        lastLogCaller = null;
        lastLogTarget = null;
    }

    /** The block entity that ticks right now (only used to name the caller in the log). */
    public static void ticking(TickingBlockEntity blockEntity) {
        ticking = blockEntity;
    }

    /** Runs TryItOut's own code that may reach across the border while a level ticks. */
    public static void allowCrossing(Runnable work) {
        allowedDepth++;
        try {
            work.run();
        } finally {
            allowedDepth--;
        }
    }

    /** True when a block capability lookup in {@code target} must find nothing. Hot path: no allocation. */
    public static boolean cutsBlock(Level target) {
        Level from = current;
        if (from == null || target == from || target == null || allowedDepth > 0
                || Thread.currentThread() != owner) {
            return false;
        }
        if (!BoundaryRule.blocks(true, false, TestWorld.isTestWorld(from), TestWorld.isTestWorld(target), false)) {
            return false;
        }
        logOnce(from, target, "capability");
        return true;
    }

    /** True when an entity capability lookup on {@code entity} must find nothing. */
    public static boolean cutsEntity(Entity entity) {
        return entity != null && cutsBlock(entity.level());
    }

    private static void logOnce(Level from, Level target, String what) {
        TickingBlockEntity caller = ticking;
        Object key = caller != null ? caller : from;
        if (key == lastLogCaller && target == lastLogTarget) {
            return;
        }
        lastLogCaller = key;
        lastLogTarget = target;
        String callerName = caller != null ? caller.getType() : "level tick";
        String line = callerName + "|" + from.dimension().location() + "|" + target.dimension().location();
        if (LOGGED.size() < 1024 && LOGGED.add(line)) {
            TryItOut.LOGGER.info("TryItOut: blocked cross-boundary {} from {} in {} to {}", what, callerName,
                    from.dimension().location(), target.dimension().location());
        }
    }
}
