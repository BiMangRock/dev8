package changmin.changmin_villager_turret.rewards;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/** 서 있는 조각상 하나. 월드에 올라오면 효과 목록에 들어가고, 치우거나 멀어져 꺼지면 빠집니다. */
public class StatueBlockEntity extends PropBlockEntity {

    /** 다이아 심장: 이번 웨이브에 이미 썼는지 */
    private boolean spent;
    /** 크리퍼: 다시 터질 수 있는 때 */
    private long readyAt;

    public StatueBlockEntity(BlockPos pos, BlockState state) {
        super(RewardsModule.STATUE_ENTITY.get(), pos, state);
    }

    public StatueKind kind() {
        return ((StatueBlock) this.getBlockState().getBlock()).kind();
    }

    boolean isSpent() {
        return this.spent;
    }

    void setSpent(boolean spent) {
        if (this.spent == spent) return;
        this.spent = spent;
        this.setChanged();
    }

    long readyAt() {
        return this.readyAt;
    }

    void setReadyAt(long time) {
        this.readyAt = time;
        this.setChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        StatueEffects.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        StatueEffects.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        StatueEffects.remove(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("Spent", this.spent);
        tag.putLong("ReadyAt", this.readyAt);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.spent = tag.getBoolean("Spent");
        this.readyAt = tag.getLong("ReadyAt");
    }
}
