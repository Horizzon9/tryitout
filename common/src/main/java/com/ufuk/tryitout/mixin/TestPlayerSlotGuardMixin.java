package com.ufuk.tryitout.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Same as {@link TestInventoryGuardMixin} for hands and armour, which are written without the inventory's methods, and
 * for the ender chest: across the border there is only an empty one that nobody owns.
 */
@Mixin(Player.class)
public abstract class TestPlayerSlotGuardMixin {
    @Inject(method = "setItemSlot", at = @At("HEAD"), cancellable = true)
    private void tryitout$noItemOut(EquipmentSlot slot, ItemStack stack, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (TestBoundary.cutsWrite(self)) {
            TestBoundary.logRefused(self.level(), "item");
            ci.cancel();
        }
    }

    @ModifyReturnValue(method = "getEnderChestInventory", at = @At("RETURN"))
    private PlayerEnderChestContainer tryitout$notAcrossBorder(PlayerEnderChestContainer original) {
        return TestBoundary.cutsReach((Player) (Object) this) ? new PlayerEnderChestContainer() : original;
    }
}
