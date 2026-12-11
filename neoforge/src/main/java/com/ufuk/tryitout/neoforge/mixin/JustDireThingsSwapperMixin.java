package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestLinks;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Just Dire Things (optional, no compile dependency), layer 2 type B: a block swapper never pairs with, or swaps
 * blocks and entities with, a partner on the other side of the test world border. Without this a swapper could move
 * blocks built in the test world into the real world. Read from the JustDireThings 1.21.1 branch (commit 506416a):
 * {@code BlockSwapperT1BE} (tier 2 extends it without overriding these) finds its partner only through
 * {@code getPartnerLevel()} (used by {@code getPartnerBE} and {@code doSwap}) and pairs through
 * {@code handleConnection(GlobalPos)} (the Ferricore wrench). Not yet checked with javap or tried in game.
 */
@Pseudo
@Mixin(targets = "com.direwolf20.justdirethings.common.blockentities.BlockSwapperT1BE", remap = false)
public abstract class JustDireThingsSwapperMixin {
    @Inject(method = "getPartnerLevel", at = @At("RETURN"), cancellable = true, require = 0)
    private void tryitout$noBorderPartner(CallbackInfoReturnable<ServerLevel> cir) {
        if (TestLinks.crosses(((BlockEntity) (Object) this).getLevel(), cir.getReturnValue())) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "handleConnection", at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$noBorderPairing(GlobalPos partner, CallbackInfoReturnable<Boolean> cir) {
        if (partner != null && TestLinks.crosses(((BlockEntity) (Object) this).getLevel(), partner.dimension())) {
            cir.setReturnValue(false);
        }
    }
}
