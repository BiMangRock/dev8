package changmin.changmin_villager_turret.rewards;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

public class RevivalBellBlockEntity extends PropBlockEntity {

    private static final int RING_TICKS = 60;

    /** 되살릴 터렛. 울리는 동안만 있습니다. */
    @Nullable
    private CompoundTag fallen;
    private int ticks;

    public RevivalBellBlockEntity(BlockPos pos, BlockState state) {
        super(RewardsModule.BELL_ENTITY.get(), pos, state);
    }

    boolean isRinging() {
        return this.fallen != null;
    }

    void ring(CompoundTag fallen) {
        this.fallen = fallen;
        this.ticks = 0;
        this.setChanged();
        this.play(CLIP_GET);
    }

    void cancel(ServerLevel level) {
        if (this.fallen != null) FallenTurrets.putBack(level, this.fallen);
        this.fallen = null;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, RevivalBellBlockEntity bell) {
        if (bell.fallen == null || !(level instanceof ServerLevel server)) return;
        if (bell.ticks % 20 == 0) level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.5F, 1.0F);
        bell.setChanged();
        if (++bell.ticks < RING_TICKS) return;
        CompoundTag fallen = bell.fallen;
        bell.fallen = null;
        level.removeBlock(pos, false); // 종이 있던 자리에 세울 수도 있으니 먼저 치움
        if (!FallenTurrets.revive(server, fallen, pos)) FallenTurrets.putBack(server, fallen);
        server.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.getX() + 0.5D, pos.getY() + 0.8D, pos.getZ() + 0.5D, 60, 0.4D, 0.6D, 0.4D, 0.3D);
        level.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1.5F, 1.2F);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.fallen != null) {
            tag.put("Fallen", this.fallen);
            tag.putInt("Ticks", this.ticks);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.fallen = tag.contains("Fallen") ? tag.getCompound("Fallen") : null;
        this.ticks = tag.getInt("Ticks");
    }
}
