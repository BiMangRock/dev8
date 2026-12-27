package changmin.changmin_villager_turret.allies.gold;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootContext;

import java.util.List;

/** 황금이 된 나뭇잎. 곁에 남은 진짜 잎이 시들지 않도록 나뭇잎으로 취급하고, 스스로는 떨어지지 않습니다. */
public class GildedLeavesBlock extends LeavesBlock implements Gilded {

    public GildedLeavesBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(PERSISTENT, true));
    }

    @Override public BlockState fallback(BlockState state) { return Blocks.OAK_LEAVES.defaultBlockState(); }

    @Override public List<ItemStack> getDrops(BlockState state, LootContext.Builder context) { return Gilded.drops(state, context); }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return Gilded.digSpeed(state, player, level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        Gilded.removed(state, level, pos, next);
        super.onRemove(state, level, pos, next, moving);
    }

    @Override public PushReaction getPistonPushReaction(BlockState state) { return PushReaction.BLOCK; }
}
