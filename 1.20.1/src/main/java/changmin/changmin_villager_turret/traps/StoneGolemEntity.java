package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.golem.GuardianIronGolem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/** 신호탄을 보고 하늘에서 내려온 돌골렘. 시간이 지나도 사라지지 않고 쓰러질 때까지 내려온 자리를 지킵니다. */
public class StoneGolemEntity extends GuardianIronGolem {

    public static final int TIERS = 4;
    /** 지키는 자리에서 이만큼 멀어지면 돌아갑니다. */
    private static final double POST_RANGE = 14.0D;

    private final int tier;
    @Nullable
    private BlockPos post;
    private boolean falling;

    /** @param tier 1~4 */
    public StoneGolemEntity(EntityType<? extends IronGolem> type, Level level, int tier) {
        super(type, level);
        this.tier = tier;
        this.setPersistenceRequired();
        applyStats(stats(tier));
        this.setHealth(this.getMaxHealth());
    }

    private static CompoundTag stats(int tier) {
        CompoundTag stats = new CompoundTag();
        double damage = TrapsConfig.GOLEM_DAMAGE[tier - 1].get();
        stats.putDouble("hp", TrapsConfig.GOLEM_HEALTH[tier - 1].get());
        stats.putDouble("dmg", damage);
        stats.putDouble("kbRes", 1.0D);
        stats.putInt("resist", -1);
        stats.putInt("slamInterval", 140 - tier * 10);
        stats.putFloat("slamRadius", 2.0F + tier * 0.5F);
        stats.putFloat("slamDmg", (float) damage);
        return stats;
    }

    static void drop(ServerLevel level, int tier, Vec3 ground, double height, float yaw, UUID owner, String ownerName) {
        StoneGolemEntity golem = TrapsEntities.GOLEMS.get(tier - 1).get().create(level);
        golem.moveTo(ground.x, ground.y + height, ground.z, yaw, 0.0F);
        golem.setYBodyRot(yaw);
        golem.setYHeadRot(yaw);
        golem.setDeltaMovement(0.0D, -0.9D, 0.0D);
        golem.post = BlockPos.containing(ground);
        golem.falling = true;
        TurretOwnership.setOwner(golem, owner, ownerName);
        level.addFreshEntity(golem);
    }

    /** 이 사람이 부른 돌골렘이 이 세계에 몇이나 있는지. 아직 하늘에서 내려오지 않은 것도 셉니다. */
    static int count(ServerLevel level, UUID owner) {
        int count = 0;
        for (var entity : level.getAllEntities()) {
            if (entity instanceof StoneGolemEntity golem && golem.isAlive() && owner.equals(TurretOwnership.getOwner(golem))) count++;
            else if (entity instanceof FlareEntity flare && owner.equals(flare.owner)) count += flare.waiting();
        }
        return count;
    }

    public int tier() {
        return this.tier;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel server)) return;
        if (this.falling && this.onGround()) land(server);
        if (this.post == null) this.post = this.blockPosition();
        if (this.tickCount % 20 == 0 && this.post.distSqr(this.blockPosition()) > POST_RANGE * POST_RANGE
                && (this.getTarget() == null || this.post.distSqr(this.blockPosition()) > 4.0D * POST_RANGE * POST_RANGE)) {
            this.setTarget(null);
            this.getNavigation().moveTo(this.post.getX() + 0.5D, this.post.getY(), this.post.getZ() + 0.5D, 0.9D);
        }
    }

    private void land(ServerLevel level) {
        this.falling = false;
        BlockState ground = level.getBlockState(this.getOnPos());
        double wide = this.getBbWidth() * 0.6D;
        if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getX(), this.getY() + 0.1D, this.getZ(), 40, wide, 0.1D, wide, 0.15D);
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.1D, this.getZ(), 14, wide, 0.05D, wide, 0.05D);
        this.playSound(SoundEvents.GENERIC_EXPLODE, 0.5F, 1.5F - this.tier * 0.15F);
        this.playSound(SoundEvents.BASALT_BREAK, 1.6F, 0.8F - this.tier * 0.08F);
    }

    /** 돌골렘의 도안에는 달리는 동작이 없습니다. */
    @Override
    public String baseAnimation() {
        return this.walkAnimation.speed() < 0.1F ? "idle" : "walk";
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.post != null) tag.put("Post", NbtUtils.writeBlockPos(this.post));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Post")) this.post = NbtUtils.readBlockPos(tag.getCompound("Post"));
    }
}
