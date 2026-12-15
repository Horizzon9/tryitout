package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestBoundary;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Layer 1 border for cached lookups: a {@code BlockCapabilityCache} keeps the handler it found and hands it out
 * again without asking {@code BlockCapability} (a cache filled outside a level tick, e.g. when a block was placed,
 * would otherwise keep reaching across). Signatures read from the
 * NeoForge 1.21.1 branch source (commit 2ffbdab): {@code getCapability()} returns the cached value or fills it
 * through {@code level.getCapability}, {@code level()} returns the ServerLevel. Not yet checked with javap
 * against the 21.1.251 jar.
 */
@Mixin(value = BlockCapabilityCache.class, remap = false)
public abstract class BlockCapabilityCacheBorderMixin {
    // Hot path (pipes ask their cache every tick): RETURN, no CallbackInfoReturnable allocation per call.
    @ModifyReturnValue(method = "getCapability()Ljava/lang/Object;", at = @At("RETURN"))
    private Object tryitout$border(Object original) {
        return original != null && TestBoundary.cutsBlock(((BlockCapabilityCache<?, ?>) (Object) this).level())
                ? null : original;
    }
}
