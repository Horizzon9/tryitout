package com.ufuk.tryitout.mixin;

import com.ufuk.tryitout.screen.SandboxMenus;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Esc / E in a block GUI opened from the scene leads back to the scene. The game closes the container and then the
 * screen that is up, which by then is the scene itself: it must stop after the first step.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class SceneMenuCloseMixin {
    @Inject(method = "onClose", at = @At("HEAD"), cancellable = true)
    private void tryitout$backToScene(CallbackInfo ci) {
        if (SandboxMenus.closeOwn((Screen) (Object) this)) {
            ci.cancel();
        }
    }
}
