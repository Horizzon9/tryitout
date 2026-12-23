package com.ufuk.tryitout.testworld;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * Items and blocks the server admin banned from the test world ({@code bannedBlocks} / {@code bannedItems}). None by
 * default: blocks that share storage between worlds may be placed, they only reach their own kind in the test world
 * (see {@link TestBoundary} and {@link TestShadowData}).
 */
final class TestBans {
    private TestBans() {
    }

    static boolean blocked(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof BlockItem blockItem && blocked(blockItem.getBlock())) {
            return true;
        }
        return TestServerConfig.get().bannedItems.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    static boolean blocked(Block block) {
        return TestServerConfig.get().bannedBlocks.contains(BuiltInRegistries.BLOCK.getKey(block).toString());
    }

    static void tell(Player player) {
        if (!player.level().isClientSide()) {
            player.displayClientMessage(Component.translatable("tryitout.test.banned"), true);
        }
    }
}
