package com.ufuk.tryitout.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProgressListener;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Code running for the test world cannot add an entity (a dropped item, a mob, a package) to another world, and nobody
 * finds an entity across the border by its id (items linked to a player or a minecart).
 */
@Mixin(ServerLevel.class)
public abstract class TestWriteGuardMixin {
    @Inject(method = "addEntity", at = @At("HEAD"), cancellable = true)
    private void tryitout$noEntityOut(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        ServerLevel self = (ServerLevel) (Object) this;
        if (TestBoundary.cutsWrite(self)) {
            TestBoundary.logRefused(self, "entity");
            cir.setReturnValue(false);
        }
    }

    @ModifyReturnValue(method = "getEntity(Ljava/util/UUID;)Lnet/minecraft/world/entity/Entity;", at = @At("RETURN"))
    private Entity tryitout$notAcrossBorder(Entity original) {
        return original != null && TestBoundary.cutsReach((ServerLevel) (Object) this) ? null : original;
    }

    /** Block entities that write to their mod's storage while being saved use their own world's copy. */
    @WrapMethod(method = "save")
    private void tryitout$saveInOwnWorld(ProgressListener progress, boolean flush, boolean skip,
            Operation<Void> original) {
        ServerLevel self = (ServerLevel) (Object) this;
        TestBoundary.enter(self);
        try {
            original.call(progress, flush, skip);
        } finally {
            TestBoundary.leave(self);
        }
    }
}
