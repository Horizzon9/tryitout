package com.ufuk.tryitout.screen;

import com.ufuk.tryitout.scene.SandboxCamera;
import com.ufuk.tryitout.scene.SandboxScene;
import com.ufuk.tryitout.scene.SceneMath;
import com.ufuk.tryitout.world.SandboxBounds;
import com.ufuk.tryitout.world.SandboxWorld;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Block light (0-15) written on the top surface of every column. Overworld monster rule (1.18+): block
 * light must be 0, and sky light minus the time-of-day darkening must be at most 7. So 0 is red only where a
 * monster really could spawn at the chosen time; grey 0 = no block light, but daylight still prevents
 * spawning. Yellow / green = lit, nothing spawns. Labels hidden behind blocks are skipped.
 *
 * <p>What a column shows is kept until the scene changes, what hides it until the camera moves. On floors bigger
 * than 25x25 only the columns around the point the camera turns around are labelled: further away the numbers
 * would run into each other.
 */
final class LightOverlay {
    private static final int SPAWNABLE = 0xFF5555;
    private static final int DAYLIT = 0xAAAAAA;
    /** Highest sky-derived light a monster still spawns in (vanilla upper bound of the 0..7 roll). */
    private static final int MONSTER_SKY_LIMIT = 7;
    private static final int DIM = 0xFFDD55;
    private static final int BRIGHT = 0x55FF55;
    private static final int BRIGHT_FROM = 11;
    private static final int RADIUS = 12;
    private static final float EYE_TOLERANCE = 1.0E-4F;

    private static final byte UNKNOWN = 0;
    private static final byte VISIBLE = 1;
    private static final byte HIDDEN = 2;

    /** The label of one column: where, and the light there. */
    private record Spot(BlockPos pos, int block, int sky) {
    }

    private SandboxWorld world;
    private int version;
    private Spot[] spots = {};
    /** Per column, as seen from {@link #eye}. */
    private byte[] seen = {};
    private final Vector3f eye = new Vector3f();

    /** @param skyDarken vanilla sky darkening of the chosen time: 0 at noon, 11 at midnight */
    void render(GuiGraphics graphics, Font font, SandboxScene scene, SandboxCamera camera, Matrix4f view,
            Matrix4f projection, int left, int top, int width, int height, int skyDarken) {
        SandboxBounds bounds = scene.world().bounds();
        refresh(scene, bounds, SceneMath.eye(view));
        int centerX = Mth.floor(0.5F + camera.pivotX());
        int centerZ = Mth.floor(0.5F + camera.pivotZ());
        int radius = bounds.size() <= 2 * RADIUS + 1 ? 2 * bounds.size() + Math.abs(centerX) + Math.abs(centerZ)
                : RADIUS;
        Matrix4f viewProjection = new Matrix4f(projection).mul(view);
        graphics.enableScissor(left, top, left + width, top + height);
        try {
            for (int x = Math.max(bounds.minX(), centerX - radius); x <= Math.min(bounds.maxX(), centerX + radius);
                    x++) {
                for (int z = Math.max(bounds.minZ(), centerZ - radius);
                        z <= Math.min(bounds.maxZ(), centerZ + radius); z++) {
                    int column = (x - bounds.minX()) * bounds.size() + z - bounds.minZ();
                    if (spots[column] != null) {
                        label(graphics, font, scene, column, viewProjection, left, top, width, height, skyDarken);
                    }
                }
            }
        } finally {
            graphics.disableScissor();
        }
    }

    private void refresh(SandboxScene scene, SandboxBounds bounds, Vector3f newEye) {
        if (world != scene.world() || version != world.version()) {
            world = scene.world();
            version = world.version();
            spots = new Spot[bounds.size() * bounds.size()];
            seen = new byte[spots.length];
            for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    BlockPos pos = surface(scene, bounds, x, z);
                    if (pos != null) {
                        spots[(x - bounds.minX()) * bounds.size() + z - bounds.minZ()] = new Spot(pos,
                                scene.level().getBrightness(LightLayer.BLOCK, pos),
                                scene.level().getBrightness(LightLayer.SKY, pos));
                    }
                }
            }
        } else if (eye.distanceSquared(newEye) > EYE_TOLERANCE * EYE_TOLERANCE) {
            Arrays.fill(seen, UNKNOWN);
        }
        eye.set(newEye);
    }

    /** First position above the highest block with a solid top in this column. */
    private static BlockPos surface(SandboxScene scene, SandboxBounds bounds, int x, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = bounds.maxY(); y >= bounds.minY(); y--) {
            BlockState state = scene.level().getBlockState(pos.set(x, y, z));
            if (!state.isAir() && state.isFaceSturdy(scene.level(), pos.immutable(), Direction.UP)) {
                return y + 1 <= bounds.maxY() ? pos.above() : null;
            }
        }
        return null;
    }

    private void label(GuiGraphics graphics, Font font, SandboxScene scene, int column, Matrix4f viewProjection,
            int left, int top, int width, int height, int skyDarken) {
        Spot spot = spots[column];
        BlockPos pos = spot.pos();
        Vector3f point = new Vector3f(pos.getX() + 0.5F, pos.getY() + 0.02F, pos.getZ() + 0.5F);
        Vector4f clip = viewProjection.transform(new Vector4f(point, 1.0F));
        if (clip.w <= 0.0F || Math.abs(clip.x) > clip.w || Math.abs(clip.y) > clip.w) {
            return; // outside the picture: no need to ask what hides it
        }
        if (seen[column] == UNKNOWN) {
            seen[column] = visible(scene, point, pos) ? VISIBLE : HIDDEN;
        }
        if (seen[column] == HIDDEN) {
            return;
        }
        float sx = left + (clip.x / clip.w * 0.5F + 0.5F) * width;
        float sy = top + (0.5F - clip.y / clip.w * 0.5F) * height;
        int light = spot.block();
        int color;
        if (light > 0) {
            color = light < BRIGHT_FROM ? DIM : BRIGHT;
        } else {
            color = spot.sky() - skyDarken <= MONSTER_SKY_LIMIT ? SPAWNABLE : DAYLIT;
        }
        String text = String.valueOf(light);
        graphics.drawString(font, text, Math.round(sx - font.width(text) / 2.0F), Math.round(sy - 4), color, true);
    }

    /** True when nothing but the surface itself stands between the camera and the label point. */
    private boolean visible(SandboxScene scene, Vector3f point, BlockPos labelPos) {
        Vector3f towards = new Vector3f(point).sub(eye);
        float distance = towards.length();
        if (distance < 0.01F) {
            return false;
        }
        Vector3f end = new Vector3f(eye).add(towards.mul((distance - 0.05F) / distance));
        Optional<BlockHitResult> hit = scene.editor().pick(eye, end);
        return hit.isEmpty() || hit.get().getBlockPos().equals(labelPos)
                || hit.get().getBlockPos().equals(labelPos.below());
    }
}
