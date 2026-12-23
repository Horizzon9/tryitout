package com.ufuk.tryitout.neoforge.mixin;

import com.ufuk.tryitout.testworld.TestWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Compact Machines 7.0.81 (optional): a machine in the test world does not create a room in the real room dimension. */
@Pseudo
@Mixin(targets = "dev.compactmods.machines.machine.block.UnboundCompactMachineBlock", remap = false)
public abstract class CompactMachinesNewRoomMixin {
    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true, require = 0)
    private void tryitout$noRealRoom(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (TestWorld.isTestWorld(level)) {
            cir.setReturnValue(ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION);
        }
    }
}
