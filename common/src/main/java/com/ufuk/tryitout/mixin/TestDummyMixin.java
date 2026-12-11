package com.ufuk.tryitout.mixin;

import com.ufuk.tryitout.testworld.TestWorld;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An immortal training dummy cannot die by any route: some weapons (e.g. an "infinity" sword) ignore a cancelled
 * death event, set the health to 0 or NaN, mark the entity dead and run their own death. Here a lower health is
 * only recorded (the dummy reports it as damage) and never applied; death, the death animation and removal as
 * "killed" are refused, and a dummy found dead anyway is brought back before it ticks.
 */
@Mixin(LivingEntity.class)
public abstract class TestDummyMixin {
    @Shadow
    protected boolean dead;

    @Shadow
    public int deathTime;

    private boolean tryitout$immortal() {
        LivingEntity self = (LivingEntity) (Object) this;
        return !self.level().isClientSide() && TestWorld.isImmortalDummy(self);
    }

    @Inject(method = "setHealth", at = @At("HEAD"), cancellable = true)
    private void tryitout$keepHealth(float health, CallbackInfo ci) {
        if (!tryitout$immortal()) {
            return;
        }
        LivingEntity self = (LivingEntity) (Object) this;
        float current = self.getHealth();
        if (Float.isNaN(health) || health < current) {
            float left = Float.isNaN(health) ? 0.0F : Math.max(0.0F, health);
            TestWorld.dummyDamaged(self, Float.isNaN(current) ? self.getMaxHealth() : current - left);
            ci.cancel();
        }
    }

    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void tryitout$noDeath(DamageSource source, CallbackInfo ci) {
        if (tryitout$immortal()) {
            tryitout$revive();
            ci.cancel();
        }
    }

    @Inject(method = "tickDeath", at = @At("HEAD"), cancellable = true)
    private void tryitout$noDying(CallbackInfo ci) {
        if (tryitout$immortal()) {
            tryitout$revive();
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void tryitout$reviveBeforeTick(CallbackInfo ci) {
        if (tryitout$immortal()) {
            LivingEntity self = (LivingEntity) (Object) this;
            float health = self.getHealth();
            if (dead || deathTime > 0 || Float.isNaN(health) || health <= 0.0F) {
                tryitout$revive();
            }
        }
    }

    @Inject(method = "remove", at = @At("HEAD"), cancellable = true)
    private void tryitout$noKilledRemoval(Entity.RemovalReason reason, CallbackInfo ci) {
        if (reason == Entity.RemovalReason.KILLED && tryitout$immortal()) {
            tryitout$revive();
            ci.cancel();
        }
    }

    /** Hitbox of the dummy model (about 1 block wide, as tall as it is drawn) instead of the husk's. */
    @Inject(method = "getDimensions", at = @At("RETURN"), cancellable = true)
    private void tryitout$dummySize(net.minecraft.world.entity.Pose pose,
            CallbackInfoReturnable<net.minecraft.world.entity.EntityDimensions> cir) {
        if (TestWorld.looksLikeDummy((LivingEntity) (Object) this)) {
            cir.setReturnValue(net.minecraft.world.entity.EntityDimensions.fixed(1.0F, 1.95F).withEyeHeight(1.6F));
        }
    }

    /** Solid, so nothing pushes it around. */
    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private void tryitout$notPushable(CallbackInfoReturnable<Boolean> cir) {
        if (TestWorld.looksLikeDummy((LivingEntity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    private void tryitout$revive() {
        LivingEntity self = (LivingEntity) (Object) this;
        dead = false;
        deathTime = 0;
        float health = self.getHealth();
        if (Float.isNaN(health) || health < self.getMaxHealth()) {
            TestWorld.dummyDamaged(self, Float.isNaN(health) ? self.getMaxHealth() : self.getMaxHealth() - health);
            self.setHealth(self.getMaxHealth());
        }
    }
}
