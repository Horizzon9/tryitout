package com.ufuk.tryitout.mixin;

import com.ufuk.tryitout.testworld.TestWorld;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nothing enters or leaves the test world through portals or other mods' teleports (items and mobs too). */
@Mixin(Entity.class)
public abstract class TestEntityRulesMixin {
    @Inject(method = "changeDimension", at = @At("HEAD"), cancellable = true)
    private void tryitout$testBorder(DimensionTransition transition, CallbackInfoReturnable<Entity> cir) {
        if (TestWorld.crossesTestBorder((Entity) (Object) this, transition.newLevel())) {
            cir.setReturnValue(null);
        }
    }

    /** /tp and mods that rebuild an entity in the other level themselves. */
    @Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z",
            at = @At("HEAD"), cancellable = true)
    private void tryitout$testBorder(ServerLevel level, double x, double y, double z, Set<RelativeMovement> relative,
            float yaw, float pitch, CallbackInfoReturnable<Boolean> cir) {
        if (TestWorld.crossesTestBorder((Entity) (Object) this, level)) {
            cir.setReturnValue(false);
        }
    }
}
