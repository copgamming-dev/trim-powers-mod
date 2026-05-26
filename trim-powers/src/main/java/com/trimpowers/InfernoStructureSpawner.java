package com.trimpowers;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CustomData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

public class InfernoStructureSpawner {

    public static void spawnIfNeeded(ServerLevel level) {
        TrimWorldData data = TrimWorldData.get(level);
        if (data.isInfernoStructureSpawned()) return;
        data.markInfernoStructureSpawned();

        Random rng = new Random(level.getSeed() ^ 0xDEADF1REL);
        int x = rng.nextInt(4000) - 2000;
        int z = rng.nextInt(4000) - 2000;
        int y = -40;

        BlockPos center = new BlockPos(x, y, z);
        buildShrine(level, center);

        TrimPowersMod.LOGGER.info("[TrimPowers] Inferno Shrine (Phoenix Temple) spawned at {}", center);
        level.players().forEach(p -> p.displayClientMessage(
            Component.literal("\u00a76\uD83D\uDD25 A Phoenix Temple has risen somewhere in this world..."), false));
    }

    private static void buildShrine(ServerLevel level, BlockPos c) {
        // Clear out a space
        for (int dx = -6; dx <= 6; dx++)
            for (int dy = -1; dy <= 8; dy++)
                for (int dz = -6; dz <= 6; dz++)
                    forceBlock(level, c.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());

        // Floor
        for (int dx = -5; dx <= 5; dx++)
            for (int dz = -5; dz <= 5; dz++) {
                forceBlock(level, c.offset(dx, -1, dz), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                forceBlock(level, c.offset(dx,  0, dz), Blocks.NETHERRACK.defaultBlockState());
            }

        // Lava corner pools
        for (int[] pos : new int[][]{{-4,-4},{4,-4},{-4,4},{4,4}}) {
            for (int dx2 = -1; dx2 <= 1; dx2++)
                for (int dz2 = -1; dz2 <= 1; dz2++)
                    forceBlock(level, c.offset(pos[0]+dx2, 0, pos[1]+dz2), Blocks.LAVA.defaultBlockState());
        }

        // Outer walls
        for (int dx = -5; dx <= 5; dx++)
            for (int h = 1; h <= 6; h++) {
                forceBlock(level, c.offset(dx, h, -5), Blocks.GILDED_BLACKSTONE.defaultBlockState());
                forceBlock(level, c.offset(dx, h,  5), Blocks.GILDED_BLACKSTONE.defaultBlockState());
            }
        for (int dz = -4; dz <= 4; dz++)
            for (int h = 1; h <= 6; h++) {
                forceBlock(level, c.offset(-5, h, dz), Blocks.GILDED_BLACKSTONE.defaultBlockState());
                forceBlock(level, c.offset( 5, h, dz), Blocks.GILDED_BLACKSTONE.defaultBlockState());
            }

        // Doorways N+S
        for (int h = 1; h <= 3; h++)
            for (int side = -1; side <= 1; side++) {
                forceBlock(level, c.offset(side, h, -5), Blocks.AIR.defaultBlockState());
                forceBlock(level, c.offset(side, h,  5), Blocks.AIR.defaultBlockState());
            }

        // Ceiling
        for (int dx = -5; dx <= 5; dx++)
            for (int dz = -5; dz <= 5; dz++)
                forceBlock(level, c.offset(dx, 7, dz), Blocks.BLACKSTONE.defaultBlockState());

        // Fire pillars at wall corners
        for (int[] pos : new int[][]{{-5,-5},{5,-5},{-5,5},{5,5}}) {
            forceBlock(level, c.offset(pos[0], 7, pos[1]), Blocks.SOUL_SAND.defaultBlockState());
            forceBlock(level, c.offset(pos[0], 8, pos[1]), Blocks.SOUL_FIRE.defaultBlockState());
        }

        // Central altar — where the Phoenix God spawns
        forceBlock(level, c.offset(0,  0, 0), Blocks.SOUL_SAND.defaultBlockState());
        forceBlock(level, c.offset(0,  1, 0), Blocks.SOUL_SAND.defaultBlockState());
        forceBlock(level, c.offset(0,  2, 0), Blocks.SOUL_SAND.defaultBlockState());
        forceBlock(level, c.offset(0,  3, 0), Blocks.SOUL_FIRE.defaultBlockState());

        // Altar ring
        for (int[] off : new int[][]{{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}}) {
            forceBlock(level, c.offset(off[0], 0, off[1]), Blocks.MAGMA_BLOCK.defaultBlockState());
            forceBlock(level, c.offset(off[0], 1, off[1]), Blocks.GILDED_BLACKSTONE.defaultBlockState());
        }

        // Sign above altar doorway (north)
        forceBlock(level, c.offset(0, 4, -4), Blocks.SOUL_SAND.defaultBlockState());

        // Phoenix spawner plate — pressure plate triggers boss spawn via mixin
        forceBlock(level, c.offset(0, 4, 0), Blocks.GOLD_BLOCK.defaultBlockState());  // altar top

        // Skeleton spawner guards
        BlockPos sp1 = c.offset(-3, 1, 0);
        BlockPos sp2 = c.offset( 3, 1, 0);
        forceBlock(level, sp1, Blocks.SPAWNER.defaultBlockState());
        forceBlock(level, sp2, Blocks.SPAWNER.defaultBlockState());

        // Loot chest (no trim — trim drops from boss)
        BlockPos chestPos = c.offset(0, 1, -3);
        forceBlock(level, chestPos, Blocks.CHEST.defaultBlockState());
        level.getBlockEntity(chestPos, BlockEntityType.CHEST).ifPresent(chest -> {
            chest.setItem(13, new ItemStack(Items.NETHER_STAR));
            chest.setItem(4,  new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 3));
            chest.setItem(22, new ItemStack(Items.BLAZE_ROD, 32));
            chest.setItem(0,  new ItemStack(Items.MAGMA_CREAM, 32));
            chest.setItem(8,  new ItemStack(Items.FIRE_CHARGE, 16));
            chest.setItem(17, signItem());
        });

        // Tag the gold block so the mixin knows it's the altar
        // We store coords in world data instead
        TrimWorldData.get(level).setAltarPos(c);
    }

    public static ItemStack createInfernoTrimItem() {
        ItemStack stack = new ItemStack(Items.NETHER_STAR);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
            Component.literal("\u00a76\uD83D\uDD25 Inferno Trim Template")
                .withStyle(s -> s.withItalic(false).withBold(true)));
        var customData = CustomData.of(tag -> tag.putString("TrimPowersTrimName", "inferno"));
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, customData);
        return stack;
    }

    private static ItemStack signItem() {
        ItemStack sign = new ItemStack(Items.OAK_SIGN);
        sign.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
            Component.literal("\u00a76Approach the altar to summon the Phoenix God"));
        return sign;
    }

    private static void forceBlock(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, 3);
    }
}
