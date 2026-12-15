package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.capabilities.EntityCapability;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Layer 1 border for entity capabilities (a minecart, a player's inventory...) in the other world during a level
 * tick. Signature read from the NeoForge 1.21.1 branch source (commit 2ffbdab);
 * not yet checked with javap against the 21.1.251 jar.
 */
@Mixin(value = EntityCapability.class, remap = false)
public abstract class EntityCapabilityBorderMixin {
    // RETURN instead of a cancellable HEAD inject: no CallbackInfoReturnable allocation per lookup.
    @ModifyReturnValue(method = "getCapability(Lnet/minecraft/world/entity/Entity;Ljava/lang/Object;)Ljava/lang/Object;",
            at = @At("RETURN"))
    private Object tryitout$border(Object original, @Local(argsOnly = true) Entity entity) {
        return original != null && TestBoundary.cutsEntity(entity) ? null : original;
    }
}
