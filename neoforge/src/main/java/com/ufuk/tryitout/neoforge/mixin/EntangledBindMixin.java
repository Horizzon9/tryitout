package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestLinks;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Entangled (optional, no compile dependency), layer 2 type B: an entangled block can never be bound across the
 * test world border. {@code EntangledBlock#canBindTo} is the one check for both binding with the binder and placing
 * an already bound block (Entangled neoforge-1.21 branch, commit 803bf3d, version 1.3.21: called from
 * {@code interact} and {@code getStateForPlacement}). Cross-dimension binding is otherwise on by default
 * ({@code allowDimensional}). The bound block's capability lookups are also cut by layer 1 during level ticks.
 * Not yet checked with javap against a jar or tried in game.
 */
@Pseudo
@Mixin(targets = "com.supermartijn642.entangled.EntangledBlock", remap = false)
public abstract class EntangledBindMixin {
    @Inject(method = "canBindTo", at = @At("HEAD"), cancellable = true, require = 0)
    private static void tryitout$noBorderBind(ResourceLocation blockDimension, BlockPos blockPosition,
            ResourceLocation targetDimension, BlockPos targetPosition, CallbackInfoReturnable<Boolean> cir) {
        if (TestLinks.crosses(blockDimension, targetDimension)) {
            cir.setReturnValue(false);
        }
    }
}
