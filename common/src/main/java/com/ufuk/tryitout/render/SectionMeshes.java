package com.ufuk.tryitout.render;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.ufuk.tryitout.platform.SandboxPlatform;
import com.ufuk.tryitout.safety.FaultRegistry;
import com.ufuk.tryitout.safety.Safe;
import com.ufuk.tryitout.scene.SandboxScene;
import com.ufuk.tryitout.world.SandboxLevel;
import com.ufuk.tryitout.world.SandboxWorld;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

/**
 * The scene's block meshes in 16x16x16 sections, like the real world: a change rebuilds only the sections the
 * world reports as dirty (see {@link SandboxWorld#takeDirtySections}), not the whole floor (a 101x101 scene used to
 * re-mesh every block on each click). Moving the camera re-sorts translucent quads by rewriting only their index
 * buffers (vanilla's {@code SortState}), never re-meshing. Owns its vertex buffers (rule 4: {@link #close()}).
 */
final class SectionMeshes implements AutoCloseable {
    private static final float RESORT_DISTANCE = 0.5F;
    /** Start size of a section's vertex memory; it grows when needed (the render types' own sizes are megabytes). */
    private static final int START_BYTES = 1 << 14;

    private static final class Section implements AutoCloseable {
        final Map<RenderType, VertexBuffer> layers = new HashMap<>();
        final Vector3f centre;
        @Nullable
        MeshData.SortState sortState;

        Section(long key) {
            centre = new Vector3f(SectionPos.x(key) * 16 + 8, SectionPos.y(key) * 16 + 8, SectionPos.z(key) * 16 + 8);
        }

        @Override
        public void close() {
            layers.values().forEach(VertexBuffer::close);
            layers.clear();
        }
    }

    private final Long2ObjectOpenHashMap<Section> sections = new Long2ObjectOpenHashMap<>();
    private final RandomSource random = RandomSource.create();
    @Nullable
    private ByteBufferBuilder sortMemory;
    private int builtVersion = -1;
    private boolean built;
    @Nullable
    private Vector3f sortEye;
    /** Blocks meshed by the last rebuild (for the slow-rebuild log). */
    private int lastMeshed;

    /** Rebuilds the dirty sections or re-sorts translucency. Returns the milliseconds a rebuild took, or -1. */
    long update(SandboxScene scene, Vector3f eye) {
        SandboxWorld world = scene.world();
        if (world.version() != builtVersion || !built) {
            builtVersion = world.version();
            long[] dirty = world.takeDirtySections();
            if (!built) {
                dirty = null; // a new renderer for an existing world: everything
                built = true;
            }
            if (dirty != null && dirty.length == 0) {
                return -1L;
            }
            long start = System.nanoTime();
            rebuild(scene, dirty, eye);
            sortEye = new Vector3f(eye);
            return (System.nanoTime() - start) / 1_000_000L;
        }
        if (sortEye == null || sortEye.distance(eye) > RESORT_DISTANCE) {
            sortEye = new Vector3f(eye);
            resortTranslucent(eye);
        }
        return -1L;
    }

    int lastMeshed() {
        return lastMeshed;
    }

    private void rebuild(SandboxScene scene, @Nullable long[] dirty, Vector3f eye) {
        LongOpenHashSet wanted = null;
        if (dirty == null) {
            sections.values().forEach(Section::close);
            sections.clear();
        } else {
            wanted = new LongOpenHashSet(dirty);
        }
        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
        SandboxLevel level = scene.level();
        FaultRegistry faults = scene.faults();
        Long2ObjectOpenHashMap<Map<RenderType, BufferBuilder>> builders = new Long2ObjectOpenHashMap<>();
        List<ByteBufferBuilder> memory = new ArrayList<>();
        int meshed = 0;
        try {
            for (Map.Entry<BlockPos, BlockState> entry : scene.world().states().entrySet()) {
                BlockPos pos = entry.getKey();
                long key = SectionPos.asLong(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
                if (wanted != null && !wanted.contains(key)) {
                    continue;
                }
                Map<RenderType, BufferBuilder> layerBuilders = builders.computeIfAbsent(key, k -> new HashMap<>());
                meshed++;
                meshBlock(dispatcher, level, faults, pos, entry.getValue(), layerBuilders, memory);
            }
            lastMeshed = meshed;
            if (wanted != null) {
                for (long key : wanted) {
                    Section old = sections.remove(key);
                    if (old != null) {
                        old.close();
                    }
                }
            }
            for (Long2ObjectOpenHashMap.Entry<Map<RenderType, BufferBuilder>> entry
                    : builders.long2ObjectEntrySet()) {
                upload(entry.getLongKey(), entry.getValue(), eye);
            }
        } finally {
            memory.forEach(ByteBufferBuilder::close);
        }
    }

    private void meshBlock(BlockRenderDispatcher dispatcher, SandboxLevel level, FaultRegistry faults, BlockPos pos,
            BlockState state, Map<RenderType, BufferBuilder> layers, List<ByteBufferBuilder> memory) {
        FluidState fluid = state.getFluidState();
        if (!fluid.isEmpty()) {
            Safe.run(faults, "fluid@" + SandboxLevel.posKey(pos), () -> {
                // The liquid renderer writes section-relative positions (pos & 15): shift them back.
                VertexConsumer target = new OffsetVertexConsumer(
                        builder(ItemBlockRenderTypes.getRenderLayer(fluid), layers, memory),
                        pos.getX() & ~15, pos.getY() & ~15, pos.getZ() & ~15);
                dispatcher.renderLiquid(pos, level, target, state, fluid);
            });
        }
        if (state.getRenderShape() != RenderShape.MODEL) {
            return;
        }
        BlockEntity be = level.getBlockEntity(pos);
        Safe.run(faults, "mesh@" + SandboxLevel.posKey(pos), () -> {
            PoseStack pose = new PoseStack();
            pose.translate(pos.getX(), pos.getY(), pos.getZ());
            SandboxPlatform.mesher().mesh(dispatcher, state, pos, level, be, pose,
                    type -> builder(type, layers, memory), random);
        });
    }

    private static VertexConsumer builder(RenderType requested, Map<RenderType, BufferBuilder> layers,
            List<ByteBufferBuilder> memory) {
        RenderType type = requested.format() == DefaultVertexFormat.BLOCK ? requested : RenderType.translucent();
        return layers.computeIfAbsent(type, key -> {
            ByteBufferBuilder bytes = new ByteBufferBuilder(Math.min(key.bufferSize(), START_BYTES));
            memory.add(bytes);
            return new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        });
    }

    private void upload(long key, Map<RenderType, BufferBuilder> layers, Vector3f eye) {
        Section section = new Section(key);
        for (Map.Entry<RenderType, BufferBuilder> entry : layers.entrySet()) {
            RenderType type = entry.getKey();
            MeshData mesh = entry.getValue().build();
            if (mesh == null) {
                continue;
            }
            if (type.sortOnUpload()) {
                MeshData.SortState state = mesh.sortQuads(sortMemory(),
                        VertexSorting.byDistance(eye.x, eye.y, eye.z));
                if (type == RenderType.translucent()) { // the only layer sorted again; tripwire has its own quads
                    section.sortState = state;
                }
            }
            VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
            buffer.bind();
            buffer.upload(mesh);
            VertexBuffer.unbind();
            section.layers.put(type, buffer);
        }
        if (section.layers.isEmpty()) {
            return;
        }
        Section previous = sections.put(key, section);
        if (previous != null) {
            previous.close();
        }
    }

    private ByteBufferBuilder sortMemory() {
        if (sortMemory == null) {
            sortMemory = new ByteBufferBuilder(START_BYTES);
        }
        return sortMemory;
    }

    private void resortTranslucent(Vector3f eye) {
        VertexSorting sorting = VertexSorting.byDistance(eye.x, eye.y, eye.z);
        for (Section section : sections.values()) {
            VertexBuffer buffer = section.layers.get(RenderType.translucent());
            if (buffer == null || section.sortState == null) {
                continue;
            }
            ByteBufferBuilder.Result indices = section.sortState.buildSortedIndexBuffer(sortMemory(), sorting);
            if (indices != null) {
                buffer.bind();
                buffer.uploadIndexBuffer(indices);
                VertexBuffer.unbind();
            }
        }
    }

    /** Draws one layer of every section; translucent sections far to near. */
    void draw(RenderType type, Matrix4f view, Matrix4f projection, Vector3f eye, TextureTarget fbo) {
        List<Section> withLayer = new ArrayList<>();
        for (Section section : sections.values()) {
            if (section.layers.containsKey(type)) {
                withLayer.add(section);
            }
        }
        if (withLayer.isEmpty()) {
            return;
        }
        if (type.sortOnUpload()) {
            withLayer.sort((a, b) -> Float.compare(b.centre.distanceSquared(eye), a.centre.distanceSquared(eye)));
        }
        type.setupRenderState();
        // Fabulous graphics: translucent layers bind the level's own targets; draw into ours instead.
        fbo.bindWrite(false);
        ShaderInstance shader = RenderSystem.getShader();
        if (shader != null) {
            if (shader.CHUNK_OFFSET != null) {
                shader.CHUNK_OFFSET.set(0.0F, 0.0F, 0.0F);
            }
            for (Section section : withLayer) {
                VertexBuffer buffer = section.layers.get(type);
                buffer.bind();
                buffer.drawWithShader(view, projection, shader);
            }
            VertexBuffer.unbind();
        }
        type.clearRenderState();
        fbo.bindWrite(false);
    }

    @Override
    public void close() {
        sections.values().forEach(Section::close);
        sections.clear();
        if (sortMemory != null) {
            sortMemory.close();
            sortMemory = null;
        }
        built = false;
    }
}
