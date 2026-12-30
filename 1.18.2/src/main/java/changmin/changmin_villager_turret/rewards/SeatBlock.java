package changmin.changmin_villager_turret.rewards;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** 우클릭하면 앉는 블록 */
public class SeatBlock extends PropBlock {

    private final double seatHeight;

    /** @param seatHeight 앉는 자리 엔티티의 높이(블록) */
    public SeatBlock(Properties properties, int width, int height, double seatHeight) {
        super(properties, width, height);
        this.seatHeight = seatHeight;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive() || player.isPassenger()) return InteractionResult.PASS;
        if (!level.isClientSide && SeatEntity.sit(level, pos, state.getValue(FACING), this.seatHeight, player)) {
            this.onSeated(level, pos, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    protected void onSeated(Level level, BlockPos pos, Player player) {}
}
