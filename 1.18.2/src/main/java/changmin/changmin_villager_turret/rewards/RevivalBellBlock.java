package changmin.changmin_villager_turret.rewards;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/** 부활의 종. 한 번 울리면 쓰러진 터렛 하나가 되살아나고 종은 사라집니다. */
public class RevivalBellBlock extends PropBlock {

    public RevivalBellBlock(Properties properties) {
        super(properties, 14, 24);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RevivalBellBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, RewardsModule.BELL_ENTITY.get(), RevivalBellBlockEntity::serverTick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof RevivalBellBlockEntity bell && !bell.isRinging()) {
            CompoundTag fallen = FallenTurrets.take(server, player.getUUID());
            if (fallen == null) {
                player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.rewards.bell.nobody").withStyle(ChatFormatting.YELLOW), true);
            } else {
                bell.ring(fallen);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** 울리는 도중에 부수면 터렛은 다시 기억 속으로 돌아갑니다. */
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof RevivalBellBlockEntity bell) {
            bell.cancel(server);
        }
        super.onRemove(state, level, pos, newState, moving);
    }
}
