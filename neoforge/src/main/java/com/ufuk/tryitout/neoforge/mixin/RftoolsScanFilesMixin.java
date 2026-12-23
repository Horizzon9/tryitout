package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestBoundary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** RFTools Builder 7.0.11 (optional): scans are files with running numbers. The test world has its own folder, so a test scan
 * never overwrites a real one. */
@Pseudo
@Mixin(targets = "mcjty.rftoolsbuilder.shapes.ScanDataManager", remap = false)
public abstract class RftoolsScanFilesMixin {
    @ModifyConstant(method = {"save(Lnet/minecraft/world/level/Level;I)V", "loadScan"},
            constant = @Constant(stringValue = "rftoolsscans"), require = 0)
    private String tryitout$testFolder(String folder) {
        return TestBoundary.inTest() ? "tryitout_" + folder : folder;
    }
}
