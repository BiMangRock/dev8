package changmin.changmin_villager_turret.allies.gold;

import net.minecraft.util.RandomSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.IPlantable;

import java.util.List;
import java.util.function.Supplier;

/** 황금이 된 블록의 바탕. 원래 블록은 {@link GroundMemory}가 기억합니다. */
public abstract class GildedBlock extends Block implements Gilded {

    private final Supplier<BlockState> fallback;

    protected GildedBlock(Properties properties, Supplier<BlockState> fallback) {
        super(properties);
        this.fallback = fallback;
    }

    @Override public BlockState fallback(BlockState state) { return this.fallback.get(); }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder context) { return Gilded.drops(state, context); }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return Gilded.digSpeed(state, player, level, pos);
    }

    @Override
    public boolean canHarvestBlock(BlockState state, BlockGetter level, BlockPos pos, Player player) {
        return Gilded.canHarvest(state, level, pos, player);
    }

    @Override
    public int getExpDrop(BlockState state, LevelReader level, RandomSource random, BlockPos pos, int fortune, int silkTouch) {
        return Gilded.originalAt(level, pos, state).getExpDrop(level, random, pos, fortune, silkTouch);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(Gilded.originalAt(level, pos, state).getBlock());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        Gilded.removed(state, level, pos, next);
        super.onRemove(state, level, pos, next, moving);
    }

    /** 밀리면 기억한 자리와 어긋나므로 피스톤에 밀리지 않습니다. */
    @Override public PushReaction getPistonPushReaction(BlockState state) { return PushReaction.BLOCK; }

    /** 위에 심겨 있던 것이 뽑히지 않게 합니다. */
    @Override
    public boolean canSustainPlant(BlockState state, BlockGetter level, BlockPos pos, Direction facing, IPlantable plant) {
        return true;
    }
}
