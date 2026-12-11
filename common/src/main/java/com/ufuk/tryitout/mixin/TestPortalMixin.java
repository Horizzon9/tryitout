package com.ufuk.tryitout.mixin;

import com.ufuk.tryitout.testworld.TestWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Portal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No portal works in the test world: nether and end portals, end gateways and modded portals built on vanilla's
 * {@link Portal} never take an entity in (no nausea, no portal generated on the other side). Leaving by any other
 * route is still refused at {@code changeDimension}.
 */
@Mixin(Entity.class)
public abstract class TestPortalMixin {
    @Inject(method = "setAsInsidePortal", at = @At("HEAD"), cancellable = true)
    private void tryitout$noPortal(Portal portal, BlockPos pos, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (TestWorld.isTestWorld(self.level())) {
            TestWorld.portalRefused(self);
            ci.cancel();
        }
    }

    @Inject(method = "canUsePortal", at = @At("HEAD"), cancellable = true)
    private void tryitout$cannotUsePortal(boolean allowPassengers, CallbackInfoReturnable<Boolean> cir) {
        if (TestWorld.isTestWorld(((Entity) (Object) this).level())) {
            cir.setReturnValue(false);
        }
    }
}
