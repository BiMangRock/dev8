package changmin.changmin_villager_turret.allies.gold;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Material;

import javax.annotation.Nullable;

/** 어떤 블록이 어떤 황금 블록으로 바뀌는지 정합니다. */
final class Gilding {

    /** 이보다 단단하거나 부술 수 없는 블록(흑요석, 기반암 등)은 바뀌지 않습니다. */
    private static final float MAX_HARDNESS = 5.0F;

    private Gilding() {}

    /** 바뀔 수 없으면 null */
    @Nullable
    static BlockState goldFor(BlockGetter level, BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        if (state.isAir() || block instanceof Gilded) return null;
        if (state.is(BlockTags.LOGS)) {
            BlockState log = GoldBlocks.GILDED_LOG.get().defaultBlockState();
            return state.hasProperty(BlockStateProperties.AXIS) ? log.setValue(GildedLogBlock.AXIS, state.getValue(BlockStateProperties.AXIS)) : log;
        }
        if (block instanceof LeavesBlock) {
            return GoldBlocks.GILDED_LEAVES.get().defaultBlockState().setValue(LeavesBlock.DISTANCE, state.getValue(LeavesBlock.DISTANCE));
        }
        if (block instanceof ChestBlock) return chest(state.getValue(ChestBlock.FACING));
        if (block instanceof BarrelBlock) return chest(state.getValue(BarrelBlock.FACING));
        if (state.hasBlockEntity() || state.isSignalSource() || !state.isSolidRender(level, pos)) return null;
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0.0F || hardness > MAX_HARDNESS) return null;
        return groundFor(state).at(level, pos);
    }

    private static BlockState chest(Direction facing) {
        return GoldBlocks.GILDED_CHEST.get().defaultBlockState()
                .setValue(GildedChestBlock.FACING, facing.getAxis().isHorizontal() ? facing : Direction.SOUTH);
    }

    private static GildedGroundBlock groundFor(BlockState state) {
        Material material = state.getMaterial();
        if (material == Material.GRASS || state.is(Blocks.MYCELIUM)) return GoldBlocks.GILDED_GRASS.get();
        if (material == Material.SAND || state.is(BlockTags.SAND)) return GoldBlocks.GILDED_SAND.get();
        if (material == Material.DIRT || material == Material.CLAY || material == Material.MOSS || state.is(BlockTags.DIRT)) return GoldBlocks.GILDED_DIRT.get();
        if (material == Material.WOOD || material == Material.NETHER_WOOD) return GoldBlocks.GILDED_WOOD.get();
        return GoldBlocks.GILDED_STONE.get();
    }

    /** 저절로 생기는 땅인지. 자동으로 쏘는 브레스가 지은 건물을 바꾸지 않게 합니다. */
    static boolean isNaturalGround(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.SANDSTONE) || state.is(Blocks.END_STONE);
    }

    /** 땅과 함께 금으로 굳는 풀과 꽃. 농작물은 그대로 둡니다. */
    static boolean isPlant(BlockState state) {
        Block block = state.getBlock();
        return block instanceof BushBlock && !(block instanceof CropBlock) && !(block instanceof StemBlock);
    }

    /** 빈칸에 가끔 돋는 장식. 없으면 null */
    @Nullable
    static Block decoration(BlockState ground, float roll, double nearness) {
        if (ground.is(GoldBlocks.GILDED_GRASS.get())) {
            return roll < 0.10F ? GoldBlocks.GOLD_TUFT.get() : roll < 0.16F ? GoldBlocks.GOLD_FLOWER.get() : null;
        }
        if (ground.is(GoldBlocks.GILDED_STONE.get())) {
            if (roll < 0.06F) return GoldBlocks.GOLD_CLUSTER.get();
            if (roll < 0.09F) return nearness > 0.6D ? GoldBlocks.GOLD_CLUSTER.get() : GoldBlocks.GOLD_HEART.get();
            return roll < 0.12F ? GoldBlocks.GOLD_PEBBLES.get() : null;
        }
        if (ground.is(GoldBlocks.GILDED_DIRT.get())) return roll < 0.08F ? GoldBlocks.GOLD_PEBBLES.get() : null;
        if (ground.is(GoldBlocks.GILDED_SAND.get())) return roll < 0.05F ? GoldBlocks.GOLD_PEBBLES.get() : null;
        return null;
    }
}
