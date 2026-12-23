package com.ufuk.tryitout.testworld;

import com.ufuk.tryitout.TryItOut;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;

/**
 * The border of the test world (mod independent). While server code runs, this knows which world it runs for: the
 * level that ticks, the world of the player whose packet, tick or command is handled, the world of the chunk being
 * loaded. From that follow the cuts:
 * <ul>
 * <li>block entities and capability lookups (item / fluid / energy handlers) across the border find nothing, in both
 * directions;</li>
 * <li>code of the test world cannot change blocks, add entities or fill player inventories in another world
 * ({@link #cutsWrite});</li>
 * <li>world-wide mod data is a separate copy for the test world ({@link TestShadowData}).</li>
 * </ul>
 * So blocks may be placed and work, but only among themselves. Work that belongs to no world (server tick events,
 * other threads) has no context and is never cut.
 *
 * <p>The contexts are set by mixins (packets, player tick, chunk tasks, commands) and, on NeoForge, by the level tick
 * events around {@code ServerLevel#tick} and the payload handlers.
 */
public final class TestBoundary {
    private static Level[] stack = new Level[8];
    private static int depth;
    private static Level current;
    /** {@code current} is the test world. Read first on every hot path: false almost always. */
    private static boolean test;
    private static Thread owner;
    private static int allowedDepth;
    /** The player whose profile is being exchanged right now. */
    private static Entity swapping;
    private static TickingBlockEntity ticking;

    private static final Set<String> LOGGED = new HashSet<>();
    private static Object lastLogCaller;
    private static Level lastLogTarget;

    private TestBoundary() {
    }

    /** Server code starts running for {@code level} (nested calls restore the previous one in {@link #leave}). */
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
        become(level);
    }

    /** The work that {@link #enter} started is done; {@code level} is the one given there. */
    public static void leave(Level level) {
        if (level == null || level.isClientSide() || depth == 0) {
            return;
        }
        depth--;
        Level previous = stack[depth];
        stack[depth] = null;
        become(previous);
    }

    private static void become(Level level) {
        current = level;
        boolean nowTest = TestWorld.isTestWorld(level);
        if (nowTest != test) {
            if (nowTest) {
                test = true;
                TestShadowData.switched(true);
                TestSwaps.switched(true);
            } else {
                // Opposite order: a field both take care of must end up with the real value.
                TestSwaps.switched(false);
                TestShadowData.switched(false);
                test = false;
            }
        }
    }

    /** Runs {@code work} for {@code level}. */
    public static void run(Level level, Runnable work) {
        enter(level);
        try {
            work.run();
        } finally {
            leave(level);
        }
    }

    /**
     * Runs a profile swap of {@code player} for {@code level}: the player may still stand on the other side of the
     * border, but their own inventory and capabilities stay reachable.
     */
    static void swap(Level level, Entity player, Runnable work) {
        Entity before = swapping;
        swapping = player;
        try {
            run(level, work);
        } finally {
            swapping = before;
        }
    }

    /** Runs {@code work} for {@code level} if that is the test world, else as it is. */
    public static void follow(Level level, Runnable work) {
        if (TestWorld.isTestWorld(level)) {
            run(level, work);
        } else {
            work.run();
        }
    }

    /** {@link #enter} for the test world only; {@link #leaveTest} with the same level ends it. */
    public static void enterTest(Level level) {
        if (TestWorld.isTestWorld(level) && onServerThread()) {
            enter(level);
        }
    }

    public static void leaveTest(Level level) {
        if (TestWorld.isTestWorld(level) && onServerThread()) {
            leave(level);
        }
    }

    /** {@code work}, to be run later for the world {@code player} is in at that moment. */
    public static Runnable forPlayer(net.minecraft.world.entity.player.Player player, Runnable work) {
        return player == null ? work : () -> run(player.level(), work);
    }

    /** The same for work with a result. */
    public static <T> java.util.function.Supplier<T> forPlayer(net.minecraft.world.entity.player.Player player,
            java.util.function.Supplier<T> work) {
        return player == null ? work : () -> {
            Level level = player.level();
            enter(level);
            try {
                return work.get();
            } finally {
                leave(level);
            }
        };
    }

    /** {@code work}, to be run later for the world the code runs for now. */
    public static Runnable keepContext(Runnable work) {
        Level level = current;
        return level == null ? work : () -> run(level, work);
    }

    /** True while the code on the server thread runs for the test world. */
    public static boolean inTest() {
        return test && allowedDepth == 0 && Thread.currentThread() == owner;
    }

    /** True while the test world's data is in place, also inside {@link #allowCrossing}. */
    static boolean isTest() {
        return test;
    }

    /** Between two ticks nothing runs: a context a crashing mod left open ends here, not in the next tick's work. */
    public static void closeAll() {
        if (depth == 0) {
            return;
        }
        TryItOut.LOGGER.error("TryItOut: {} world context(s) were left open (last: {}); closed", depth,
                current == null ? "none" : current.dimension().location());
        while (depth > 0) {
            stack[--depth] = null;
        }
        become(null);
    }

    static boolean onServerThread() {
        return Thread.currentThread() == owner;
    }

    /**
     * True when code running for the test world is about to change {@code target}, a level of the real world. Hot
     * path: one field read while nothing runs for the test world.
     */
    public static boolean cutsWrite(Level target) {
        return test && target != null && !target.isClientSide() && !TestWorld.isTestWorld(target) && inTest();
    }

    /** True when code running for the test world is about to put an item on {@code holder}, who is not there. */
    public static boolean cutsWrite(Entity holder) {
        return test && holder != swapping && cutsWrite(holder.level());
    }

    public static void logRefused(Level target, String what) {
        logOnce(current, target, what);
    }

    /** A server is about to start on this thread: nothing runs yet. */
    static void start() {
        reset();
        owner = Thread.currentThread();
    }

    /** Server stopped: nothing runs, nothing is remembered. */
    static void reset() {
        for (int i = 0; i < depth; i++) {
            stack[i] = null;
        }
        depth = 0;
        become(null);
        owner = null;
        allowedDepth = 0;
        swapping = null;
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
        return cuts(target, "capability");
    }

    /** True when a block entity of {@code target} is on the other side of the border. Hot path: no allocation. */
    public static boolean cutsReach(Level target) {
        return cuts(target, "block entity");
    }

    private static boolean cuts(Level target, String what) {
        Level from = current;
        if (from == null || target == from || target == null || allowedDepth > 0
                || Thread.currentThread() != owner) {
            return false;
        }
        if (!BoundaryRule.blocks(true, false, TestWorld.isTestWorld(from), TestWorld.isTestWorld(target), false)) {
            return false;
        }
        logOnce(from, target, what);
        return true;
    }

    /** True when {@code holder}'s belongings are on the other side of the border from the running code. */
    public static boolean cutsReach(Entity holder) {
        return holder != swapping && cuts(holder.level(), "player inventory");
    }

    /** True when an entity capability lookup on {@code entity} must find nothing. */
    public static boolean cutsEntity(Entity entity) {
        return entity != null && entity != swapping && cutsBlock(entity.level());
    }

    private static void logOnce(Level from, Level target, String what) {
        TickingBlockEntity caller = ticking;
        Object key = caller != null ? caller : from;
        if (key == lastLogCaller && target == lastLogTarget) {
            return;
        }
        lastLogCaller = key;
        lastLogTarget = target;
        String callerName = caller != null ? caller.getType() : "a player, entity or tick";
        String line = what + "|" + callerName + "|" + from.dimension().location() + "|" + target.dimension().location();
        if (LOGGED.size() < 1024 && LOGGED.add(line)) {
            TryItOut.LOGGER.info("TryItOut: blocked cross-boundary {} from {} in {} to {}", what, callerName,
                    from.dimension().location(), target.dimension().location());
        }
    }
}
