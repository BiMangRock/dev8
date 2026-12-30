package changmin.changmin_villager_turret.rewards;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** 황금 왕좌. 앉으면 하늘에서 황금 비와 보상이 쏟아집니다. 하루에 한 번입니다. */
public class GoldenThroneBlock extends SeatBlock {

    public GoldenThroneBlock(Properties properties) {
        super(properties, 16, 12, 0.52D);
    }

    @Override
    protected void onSeated(Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof GoldenThroneBlockEntity throne) throne.begin(server);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GoldenThroneBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, RewardsModule.THRONE_ENTITY.get(), GoldenThroneBlockEntity::tick);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof GoldenThroneBlockEntity throne) {
            throne.dropRewards();
        }
        super.onRemove(state, level, pos, newState, moving);
    }
}
