package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** AE2 19.2.20 (optional): a spatial cell swaps blocks with a plot in a dimension of its own, which counts as the real
 * world. The test world cannot use it: a real cell would carry test blocks out. */
@Pseudo
@Mixin(targets = "appeng.items.storage.SpatialStorageCellItem", remap = false)
public abstract class Ae2SpatialCellMixin {
    @Inject(method = "doSpatialTransition", at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$notInTest(ItemStack cell, ServerLevel level, BlockPos min, BlockPos max, int playerId,
            CallbackInfoReturnable<Boolean> cir) {
        if (TestWorld.isTestWorld(level)) {
            cir.setReturnValue(false);
        }
    }
}
