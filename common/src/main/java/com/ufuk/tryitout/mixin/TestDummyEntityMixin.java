package com.ufuk.tryitout.mixin;

import com.ufuk.tryitout.testworld.TestWorld;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Training dummies, entity side: an immortal one is never removed as killed or discarded except by TryItOut itself
 * (the lowest point every removal goes through), and every dummy is solid: players bump into it and can stand on it,
 * with a hitbox the size of its model (see {@code TestDummyMixin#getDimensions}).
 */
@Mixin(Entity.class)
public abstract class TestDummyEntityMixin {
    @Inject(method = "setRemoved", at = @At("HEAD"), cancellable = true)
    private void tryitout$keepDummy(Entity.RemovalReason reason, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if ((reason == Entity.RemovalReason.KILLED || reason == Entity.RemovalReason.DISCARDED)
                && !self.level().isClientSide() && !TestWorld.dummyRemovalAllowed() && TestWorld.isImmortalDummy(self)) {
            ci.cancel();
        }
    }

    @Inject(method = "canBeCollidedWith", at = @At("HEAD"), cancellable = true)
    private void tryitout$solidDummy(CallbackInfoReturnable<Boolean> cir) {
        if (TestWorld.looksLikeDummy((Entity) (Object) this)) {
            cir.setReturnValue(true);
        }
    }

    /** The name marks a dummy (on clients the only sign): its hitbox changes with it. */
    @Inject(method = "onSyncedDataUpdated(Lnet/minecraft/network/syncher/EntityDataAccessor;)V", at = @At("TAIL"))
    private void tryitout$dummyShape(EntityDataAccessor<?> key, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (TestWorld.looksLikeDummy(self)) {
            self.refreshDimensions();
        }
    }
}
