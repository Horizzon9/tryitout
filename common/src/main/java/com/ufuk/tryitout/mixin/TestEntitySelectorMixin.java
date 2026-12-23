package com.ufuk.tryitout.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.ufuk.tryitout.testworld.TestBoundary;
import com.ufuk.tryitout.testworld.TestWorld;
import java.util.List;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Commands run from the test world find only entities of the test world (/item, /data, /tp, /enchant...). Commands
 * that take players only (/msg, /give) still find everybody; giving items there is refused by the inventory itself.
 */
@Mixin(EntitySelector.class)
public abstract class TestEntitySelectorMixin {
    @ModifyReturnValue(method = "findEntities(Lnet/minecraft/commands/CommandSourceStack;)Ljava/util/List;",
            at = @At("RETURN"))
    private List<? extends Entity> tryitout$testWorldOnly(List<? extends Entity> found) {
        if (found.isEmpty() || !TestBoundary.inTest()) {
            return found;
        }
        return found.stream().filter(entity -> TestWorld.isTestWorld(entity.level())).toList();
    }
}
