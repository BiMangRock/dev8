package changmin.changmin_villager_turret.rewards;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.UUID;

public class VictoryFlagBlockEntity extends PropBlockEntity {

    private static final int CHECK_TICKS = 100;

    @Nullable
    private UUID owner;

    public VictoryFlagBlockEntity(BlockPos pos, BlockState state) {
        super(RewardsModule.FLAG_ENTITY.get(), pos, state);
    }

    void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        this.setChanged();
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, VictoryFlagBlockEntity flag) {
        if (flag.owner == null || level.getGameTime() % CHECK_TICKS != 0) return;
        int stage = VictoryFlagBlock.stageFor(RewardProgress.get((ServerLevel) level).clears(flag.owner));
        if (stage <= ((VictoryFlagBlock) state.getBlock()).stage()) return;
        UUID owner = flag.owner;
        level.setBlockAndUpdate(pos, RewardsModule.VICTORY_FLAGS.get(stage - 1).get().defaultBlockState()
                .setValue(PropBlock.FACING, state.getValue(PropBlock.FACING)));
        if (level.getBlockEntity(pos) instanceof VictoryFlagBlockEntity next) {
            next.setOwner(owner);
            next.play(CLIP_GET);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.owner != null) tag.putUUID("Owner", this.owner);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
    }
}
