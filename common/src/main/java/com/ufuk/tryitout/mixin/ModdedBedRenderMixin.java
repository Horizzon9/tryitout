package com.ufuk.tryitout.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BedRenderer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BedBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Modded beds built on the vanilla bed (Tensura's thatch bed, sleeping bags, futons...) that draw themselves as a
 * normal block model but keep the vanilla bed block entity: vanilla's bed renderer would draw a full vanilla bed
 * over them, a "ghost" bed you can walk through. Such a bed's own model is enough, in the world and in the pocket
 * scene. Vanilla beds (and mods that make every bed a model on purpose) are left alone.
 */
@Mixin(BedRenderer.class)
public abstract class ModdedBedRenderMixin {
    @Inject(method = "render(Lnet/minecraft/world/level/block/entity/BedBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("HEAD"), cancellable = true)
    private void tryitout$noGhostBed(BedBlockEntity bed, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay, CallbackInfo ci) {
        BlockState state = bed.getBlockState();
        if (state.getBlock() instanceof BedBlock && state.getBlock().getClass() != BedBlock.class
                && state.getRenderShape() == RenderShape.MODEL) {
            ci.cancel();
        }
    }
}
