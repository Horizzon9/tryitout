package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestWorld;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** AE2 19.2.20 (optional): quantum bridges find each other by the id of their singularity, in any dimension. The test
 * world has a list of its own, so a copied singularity never joins a real network. */
@Pseudo
@Mixin(targets = "appeng.api.features.Locatables$Type", remap = false)
public abstract class Ae2QuantumBridgeMixin {
    @Unique
    private final Map<Long, Object> tryitout$testObjects = new HashMap<>();

    @Inject(method = "get", at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$getInTest(Level level, long key, CallbackInfoReturnable<Object> cir) {
        if (TestWorld.isTestWorld(level) && !level.isClientSide()) {
            cir.setReturnValue(this.tryitout$testObjects.get(key));
        }
    }

    @Inject(method = "register", at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$registerInTest(Level level, long key, @Coerce Object locatable, CallbackInfo ci) {
        if (TestWorld.isTestWorld(level) && !level.isClientSide()) {
            this.tryitout$testObjects.put(key, locatable);
            ci.cancel();
        }
    }

    @Inject(method = "unregister", at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$unregisterInTest(Level level, long key, CallbackInfo ci) {
        if (TestWorld.isTestWorld(level) && !level.isClientSide()) {
            this.tryitout$testObjects.remove(key);
            ci.cancel();
        }
    }
}
