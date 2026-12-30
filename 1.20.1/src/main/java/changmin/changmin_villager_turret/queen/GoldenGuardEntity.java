package changmin.changmin_villager_turret.queen;

import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;

/** 황금 근위대. 여왕 곁에 서 있다가 다가오는 적을 도끼창으로 내려치고, 방패로 공격을 막습니다. */
public class GoldenGuardEntity extends PathfinderMob implements IAlly, AnimatedUnit {

    private static final EntityDataAccessor<Integer> ANIMATION = SynchedEntityData.defineId(GoldenGuardEntity.class, EntityDataSerializers.INT);

    private static final UnitAction APPEAR = new UnitAction("appear", 1.0D);
    private static final UnitAction ATTACK = new UnitAction("attack", 0.9D, 0.42D);
    private static final UnitAction GUARD = new UnitAction("guard", 0.9D);
    private static final UnitAnimationSet ACTIONS = UnitAnimationSet.of(APPEAR, ATTACK, GUARD);

    private static final double REACH = 2.1D;
    /** 여왕에게서 이보다 멀어진 적은 쫓지 않습니다. */
    private static final double LEASH = 10.0D;
    private static final double SPEED = 0.33D;

    private final UnitAnimator animator = new UnitAnimator(this, ANIMATION);
    @Nullable
    private GoldenQueenEntity queen;
    private int slot;
    private int attackIn;
    private int guardIn;
    private int appearTicks = 22;

    public GoldenGuardEntity(EntityType<? extends GoldenGuardEntity> type, Level level) {
        super(type, level);
        this.setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 50.0D).add(Attributes.MOVEMENT_SPEED, SPEED)
                .add(Attributes.FOLLOW_RANGE, 20.0D).add(Attributes.KNOCKBACK_RESISTANCE, 0.8D);
    }

    static GoldenGuardEntity call(ServerLevel level, GoldenQueenEntity queen, int slot) {
        GoldenGuardEntity guard = new GoldenGuardEntity(QueenEntities.GOLDEN_GUARD.get(), level);
        guard.queen = queen;
        guard.slot = slot;
        guard.getAttribute(Attributes.MAX_HEALTH).setBaseValue(QueenConfig.GUARD_HEALTH.get() + queen.getTurretLevel() * 2.0D + queen.upgrade(QueenUpgrade.GUARD) * 10.0D);
        guard.setHealth(guard.getMaxHealth());
        Vec3 at = Foes.ground(level, guard.post().add(0.0D, 1.0D, 0.0D), guard);
        if (!level.noCollision(guard, guard.getDimensions(guard.getPose()).makeBoundingBox(at))) at = Foes.ground(level, queen.position(), queen);
        guard.moveTo(at.x, at.y, at.z, queen.yBodyRot, 0.0F);
        guard.setYBodyRot(queen.yBodyRot);
        guard.setYHeadRot(queen.yBodyRot);
        level.addFreshEntity(guard);
        guard.animator.play(APPEAR);
        guard.flecks(24);
        guard.playSound(SoundEvents.ARMOR_EQUIP_GOLD, 1.2F, 0.8F);
        return guard;
    }

    /** 여왕의 양옆 자리. 탈것에 타면 더 벌려 섭니다. */
    private Vec3 post() {
        double wide = this.queen.isRiding() ? 2.7D : 2.0D;
        float yaw = this.queen.yBodyRot * Mth.DEG_TO_RAD;
        double side = this.slot == 0 ? wide : -wide;
        double ahead = 0.8D;
        Vec3 center = this.queen.isFlying() ? this.queen.post() : this.queen.position();
        return center.add(Mth.cos(yaw) * side - Mth.sin(yaw) * ahead, 0.0D, Mth.sin(yaw) * side + Mth.cos(yaw) * ahead);
    }

    /** 여왕이 사라지면 함께 떠납니다. */
    void leave() {
        if (this.isRemoved()) return;
        flecks(24);
        this.discard();
    }

    // ── 매 틱 ──

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.queen == null || this.queen.isRemoved()) {
            this.discard();
            return;
        }
        if (this.appearTicks > 0) {
            this.appearTicks--;
            return;
        }
        this.attackIn--;
        this.guardIn--;
        if (this.tickCount % 60 == 0 && this.getTarget() == null) this.heal(1.0F);
        LivingEntity prey = this.getTarget();
        if (this.tickCount % 8 == 0 || prey == null || !prey.isAlive()) this.setTarget(prey = pick());
        if (prey == null) {
            this.animator.released(ATTACK);
            stand();
            return;
        }
        this.getLookControl().setLookAt(prey, 40.0F, 40.0F);
        double distance = this.distanceTo(prey) - prey.getBbWidth() * 0.5D;
        if (this.animator.released(ATTACK)) strike(prey);
        if (distance > REACH) {
            if (this.tickCount % 5 == 0) this.getNavigation().moveTo(prey, 1.0D);
        } else {
            this.getNavigation().stop();
            if (this.attackIn <= 0 && !this.animator.isWindingUp()) {
                this.animator.begin(ATTACK, 1.0D);
                this.attackIn = 26;
            }
        }
    }

    /** 둘이 되도록 다른 적을 맡습니다. */
    @Nullable
    private LivingEntity pick() {
        Vec3 center = this.queen.isFlying() ? this.queen.post() : this.queen.position();
        return Foes.around(this.level(), center.add(0.0D, -2.0D, 0.0D), LEASH, 6.0D, true).stream()
                .min(Comparator.comparingDouble(foe -> foe.distanceToSqr(this) + (taken(foe) ? 36.0D : 0.0D))).orElse(null);
    }

    private boolean taken(LivingEntity foe) {
        return !this.level().getEntitiesOfClass(GoldenGuardEntity.class, this.getBoundingBox().inflate(16.0D), other -> other != this && other.getTarget() == foe).isEmpty();
    }

    private void strike(LivingEntity prey) {
        this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 0.8F);
        if (this.distanceTo(prey) - prey.getBbWidth() * 0.5D > REACH + 0.9D) return;
        for (LivingEntity foe : Foes.around(this.level(), prey.position(), 1.0D, 2.5D, true)) {
            Foes.hurt(foe, this, this.queen, foe == prey ? this.queen.guardDamage() : this.queen.guardDamage() * 0.5D);
            foe.knockback(0.35D, this.getX() - foe.getX(), this.getZ() - foe.getZ());
        }
    }

    private void stand() {
        if (this.tickCount % 10 != 0) return;
        Vec3 post = post();
        double distance = QueenBrain.horizontal(post.subtract(this.position()));
        if (distance > 24.0D) {
            BlockPos at = BlockPos.containing(Foes.ground(this.level(), post, this));
            this.teleportTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D);
        } else if (distance > 1.0D) {
            this.getNavigation().moveTo(post.x, post.y, post.z, distance > 5.0D ? 1.0D : 0.8D);
        } else {
            this.getNavigation().stop();
            Vec3 look = this.position().add(Vec3.directionFromRotation(0.0F, this.queen.yBodyRot).scale(6.0D));
            this.getLookControl().setLookAt(look.x, this.getEyeY(), look.z, 10.0F, 10.0F);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide) this.animator.tickServer();
    }

    /** 정면에서 오는 공격은 가끔 방패로 막아 절반만 다칩니다. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!this.level().isClientSide && this.guardIn <= 0 && source.getEntity() != null && !this.animator.isWindingUp() && this.appearTicks <= 0) {
            this.guardIn = 60;
            this.animator.play(GUARD);
            this.playSound(SoundEvents.SHIELD_BLOCK, 0.9F, 0.9F);
            amount *= 0.5F;
        }
        return super.hurt(source, amount);
    }

    private void flecks(int count) {
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()),
                    this.getX(), this.getY(0.5D), this.getZ(), count, 0.3D, 0.6D, 0.3D, 0.15D);
        }
    }

    @Override
    protected void tickDeath() {
        if (++this.deathTime < 26 || this.level().isClientSide) return;
        flecks(40);
        this.remove(RemovalReason.KILLED);
    }

    // ── 동작 ──

    @Override public UnitAnimator getAnimator() { return this.animator; }
    @Override public UnitAnimationSet animationSet() { return ACTIONS; }

    @Override
    public String baseAnimation() {
        return this.walkAnimation.speed() > 0.12F ? "walk" : "idle";
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ANIMATION, 0);
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ARMOR_EQUIP_CHAIN; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.CHAIN_BREAK; }
    @Override protected boolean shouldDropLoot() { return false; }
}
