package com.ufuk.tryitout.neoforge.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.ufuk.tryitout.testworld.TestLinks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Entangled 1.3.21 (optional): a block that was bound across the border some other way than by hand (a schematic, item
 * data) finds nothing there. */
@Pseudo
@Mixin(targets = "com.supermartijn642.entangled.EntangledBlockEntity", remap = false)
public abstract class EntangledReachMixin {
    @ModifyReturnValue(method = "getBoundDimension", at = @At("RETURN"), require = 0)
    private Level tryitout$notAcrossBorder(Level bound) {
        return TestLinks.crosses(((BlockEntity) (Object) this).getLevel(), bound) ? null : bound;
    }
}
