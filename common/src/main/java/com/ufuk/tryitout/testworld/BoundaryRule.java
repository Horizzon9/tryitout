package com.ufuk.tryitout.testworld;

/**
 * The plain decisions behind the test world border for storage links (no Minecraft types, so they can be tested
 * without the game). {@link TestBoundary} feeds them from the live levels; {@link ItemUuidGuard} from item data.
 */
public final class BoundaryRule {
    /** Id of the test dimension, as written in saved data. */
    public static final String TEST_DIMENSION = "tryitout:test";

    private BoundaryRule() {
    }

    /**
     * Whether a lookup made while {@code current} ticks must not reach a block or entity in another level.
     * {@code hasCurrent}: a level is ticking on the server thread right now. {@code sameLevel}: the target is that
     * very level. {@code allowed}: TryItOut's own code is running inside {@link TestBoundary#allowCrossing}.
     */
    public static boolean blocks(boolean hasCurrent, boolean sameLevel, boolean currentIsTest, boolean targetIsTest,
            boolean allowed) {
        return hasCurrent && !sameLevel && !allowed && currentIsTest != targetIsTest;
    }

    /**
     * Whether a mod's own link (a binding, a partner block, a player it reaches) from one dimension to another crosses
     * the test world border: exactly one end is the test dimension. Unknown ends ({@code null}) never count.
     */
    public static boolean linkCrosses(String from, String to) {
        return from != null && to != null && TEST_DIMENSION.equals(from) != TEST_DIMENSION.equals(to);
    }

    /**
     * True for a saved dimension id ({@code namespace:path}) other than the test dimension: a link to a place in the
     * real world (or in another mod's dimension), which a copy inside the test world must not keep.
     */
    public static boolean isRealDimension(String id) {
        if (id == null || id.equals(TEST_DIMENSION)) {
            return false;
        }
        int colon = id.indexOf(':');
        if (colon <= 0 || colon != id.lastIndexOf(':') || colon == id.length() - 1) {
            return false;
        }
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            boolean valid = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.'
                    || c == '/' || c == ':';
            if (!valid) {
                return false;
            }
        }
        return true;
    }
}
