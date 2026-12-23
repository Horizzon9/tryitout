package com.ufuk.tryitout.neoforge.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.ufuk.tryitout.testworld.TestBoundary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** EnderDrives 1.5.23 (optional): ender disks share their contents by scope and frequency in a database of the mod. Disks
 * used in the test world have scopes of their own. */
@Pseudo
@Mixin(targets = "com.sts15.enderdrives.items.AbstractEnderDiskItem", remap = false)
public abstract class EnderDrivesScopeMixin {
    @ModifyReturnValue(method = "getSafeScopePrefix", at = @At("RETURN"), require = 0)
    private static String tryitout$testScope(String scope) {
        return TestBoundary.inTest() ? "tryitout_" + scope : scope;
    }
}
