package com.ufuk.tryitout.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.ufuk.tryitout.testworld.TestBoundary;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Code running for the test world cannot put an item into the inventory of a player who is in the real world, and
 * nobody takes items out of an inventory across the border (a machine linked to a player, wherever they are).
 */
@Mixin(Inventory.class)
public abstract class TestInventoryGuardMixin {
    @Shadow
    @Final
    public Player player;

    @Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void tryitout$noItemOut(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (TestBoundary.cutsWrite(this.player)) {
            TestBoundary.logRefused(this.player.level(), "item");
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "setItem", at = @At("HEAD"), cancellable = true)
    private void tryitout$noItemOut(int slot, ItemStack stack, CallbackInfo ci) {
        if (TestBoundary.cutsWrite(this.player)) {
            TestBoundary.logRefused(this.player.level(), "item");
            ci.cancel();
        }
    }

    // Hot path: no cancellable inject, so nothing is allocated per call.
    @ModifyReturnValue(method = "getItem", at = @At("RETURN"))
    private ItemStack tryitout$notSeen(ItemStack original) {
        return TestBoundary.cutsReach(this.player) ? ItemStack.EMPTY : original;
    }

    @Inject(method = "removeItem(II)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"), cancellable = true)
    private void tryitout$notTaken(int slot, int amount, CallbackInfoReturnable<ItemStack> cir) {
        if (TestBoundary.cutsReach(this.player)) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "removeItemNoUpdate", at = @At("HEAD"), cancellable = true)
    private void tryitout$notTaken(int slot, CallbackInfoReturnable<ItemStack> cir) {
        if (TestBoundary.cutsReach(this.player)) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }
}
