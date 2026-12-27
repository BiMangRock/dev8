package changmin.changmin_villager_turret.rewards;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** 세워 두면 효과가 있는 조각상. 효과는 {@link StatueEffects}에 있습니다. */
public class StatueBlock extends PropBlock {

    private final StatueKind kind;

    public StatueBlock(Properties properties, StatueKind kind) {
        super(properties, 15, 24);
        this.kind = kind;
    }

    public StatueKind kind() {
        return this.kind;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StatueBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || this.kind != StatueKind.CREEPER) return null;
        return createTickerHelper(type, RewardsModule.STATUE_ENTITY.get(), StatueEffects::tickCreeper);
    }
}
