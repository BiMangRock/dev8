package changmin.changmin_villager_turret.rewards;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** 승리의 깃발. 주인이 깬 웨이브가 늘면 세워 둔 깃발도 다음 단계로 바뀝니다. */
public class VictoryFlagBlock extends PropBlock {

    private final int stage;

    public VictoryFlagBlock(Properties properties, int stage) {
        super(properties.noCollission(), 10, 24);
        this.stage = stage;
    }

    public int stage() {
        return this.stage;
    }

    /** 깬 횟수에 맞는 단계 1~3 */
    static int stageFor(int clears) {
        return clears >= RewardsConfig.FLAG_THIRD.get() ? 3 : clears >= RewardsConfig.FLAG_SECOND.get() ? 2 : 1;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer != null && level.getBlockEntity(pos) instanceof VictoryFlagBlockEntity flag) flag.setOwner(placer.getUUID());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VictoryFlagBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || this.stage == 3 ? null : createTickerHelper(type, RewardsModule.FLAG_ENTITY.get(), VictoryFlagBlockEntity::serverTick);
    }
}
