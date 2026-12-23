package com.ufuk.tryitout.mixin;

import com.ufuk.tryitout.testworld.TestShadowData;
import java.io.File;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Code running for the test world gets the test world's copy of world-wide mod data ({@link TestShadowData}). */
@Mixin(DimensionDataStorage.class)
public abstract class TestDataStorageMixin {
    @Shadow
    @Final
    private File dataFolder;

    @Inject(method = "computeIfAbsent", at = @At("HEAD"), cancellable = true)
    private <T extends SavedData> void tryitout$testCopy(SavedData.Factory<T> factory, String name,
            CallbackInfoReturnable<T> cir) {
        DimensionDataStorage self = (DimensionDataStorage) (Object) this;
        TestShadowData.seen(self, factory, name, true);
        DimensionDataStorage copy = TestShadowData.redirect(self, name);
        if (copy != null) {
            cir.setReturnValue(copy.computeIfAbsent(factory, TestShadowData.shadowName(name)));
        }
    }

    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    private <T extends SavedData> void tryitout$testCopyIfPresent(SavedData.Factory<T> factory, String name,
            CallbackInfoReturnable<T> cir) {
        DimensionDataStorage self = (DimensionDataStorage) (Object) this;
        TestShadowData.seen(self, factory, name, false);
        DimensionDataStorage copy = TestShadowData.redirect(self, name);
        if (copy != null) {
            cir.setReturnValue(copy.get(factory, TestShadowData.shadowName(name)));
        }
    }

    @Inject(method = "set", at = @At("HEAD"), cancellable = true)
    private void tryitout$setTestCopy(String name, SavedData data, CallbackInfo ci) {
        DimensionDataStorage copy = TestShadowData.redirect((DimensionDataStorage) (Object) this, name);
        if (copy != null) {
            copy.set(TestShadowData.shadowName(name), data);
            ci.cancel();
        } else if (name.startsWith(TestShadowData.PREFIX)) {
            TestShadowData.makeFolder(this.dataFolder, name);
        }
    }
}
