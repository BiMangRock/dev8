package changmin.changmin_villager_turret.feature.turret.golem;

import net.minecraft.world.damagesource.DamageTypes;
import changmin.changmin_villager_turret.api.ModSounds;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import javax.annotation.Nullable;
import changmin.changmin_villager_turret.ally.IAlly;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * ❄️ 수호 눈골렘 (눈골렘 터렛이 소환). 능력은 바닐라 눈골렘에서 시작합니다.
 * - 더운 곳·비·물에서 녹지 않고, 지나간 자리에 눈을 깔지 않음(GuardianEventHandler)
 * - 이동 속도·발사 간격·넉백·물약/서리 효과는 터렛 업그레이드로 결정
 */
public class GuardianSnowGolem extends SnowGolem implements IAlly, AnimatedUnit {

    private static final EntityDataAccessor<Integer> ANIMATION = SynchedEntityData.defineId(GuardianSnowGolem.class, EntityDataSerializers.INT);
    private static final UnitAction THROW = new UnitAction("throw", 1.1D, 0.5D);
    private static final UnitAction WALK_THROW = new UnitAction("walk_throw", 0.9D, 0.5D);
    private static final UnitAction BLIZZARD = new UnitAction("blizzard", 2D);
    private static final UnitAction HURT = new UnitAction("hurt", 0.7D);
    private static final UnitAction SPAWN = new UnitAction("spawn", 2.7D);
    private static final UnitAnimationSet ANIMATIONS = UnitAnimationSet.of(THROW, WALK_THROW, BLIZZARD, HURT, SPAWN);
    private static final int RISE_TICKS = 57;
    private static final int DEATH_TICKS = 48;

    private static final double BASE_SPEED = 0.2D;

    private CompoundTag stats = new CompoundTag();
    private int blizzardTimer = 0;
    private int appliedInterval = -1;
    private int riseTicks = 0;
    @Nullable
    private LivingEntity throwTarget;
    private final UnitAnimator animator = new UnitAnimator(this, ANIMATION);

    public GuardianSnowGolem(EntityType<? extends SnowGolem> type, Level level) {
        super(type, level);
    }

    public void applyStats(CompoundTag stats) {
        this.stats = stats.copy();
        var hp = this.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(Math.max(1.0D, stats.getDouble("hp")));
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.setBaseValue(BASE_SPEED * Math.max(1.0D, stats.getDouble("speed")));
        if (this.getHealth() > this.getMaxHealth()) this.setHealth(this.getMaxHealth());

        // 발사 간격 바꾸기: 기존 원거리 공격 목표를 새 간격으로 교체
        int interval = Math.max(4, stats.getInt("interval"));
        if (interval != this.appliedInterval) {
            this.appliedInterval = interval;
            List<Goal> old = this.goalSelector.getAvailableGoals().stream()
                    .map(WrappedGoal::getGoal).filter(g -> g instanceof RangedAttackGoal).toList();
            old.forEach(this.goalSelector::removeGoal);
            this.goalSelector.addGoal(1, new RangedAttackGoal(this, 1.25D, interval, interval, 10.0F));
        }
    }

    /** 던지기로 하면 먼저 팔을 휘두르고, 손을 떠나는 순간에 {@link #throwAt}이 눈덩이를 만듭니다. */
    @Override
    public void performRangedAttack(LivingEntity target, float pull) {
        if (this.animator.isWindingUp()) return;
        UnitAction action = this.getNavigation().isDone() ? THROW : WALK_THROW;
        this.throwTarget = target;
        this.animator.begin(action, UnitAnimator.speedFor(action, Math.max(4, this.appliedInterval)));
    }

    private void throwAt(LivingEntity target) {
        shoot(target);
        float dbl = stats.getFloat("doubleShot");
        if (dbl > 0 && this.random.nextFloat() < dbl) shoot(target);
        this.playSound(ModSounds.ENTITY_SNOW_GOLEM_THROW.get(), 1.0F, 0.9F + this.getRandom().nextFloat() * 0.2F);
    }

    private void shoot(LivingEntity target) {
        GuardianSnowball ball = GuardianSnowball.create(this, stats);
        double dx = target.getX() - this.getX();
        double dy = target.getEyeY() - 1.1D - ball.getY();
        double dz = target.getZ() - this.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz) * 0.2D;
        ball.shoot(dx, dy + horiz, dz, 1.6F, 6.0F);
        this.level().addFreshEntity(ball);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // 더운 바이옴에서 녹는 피해 무시 (진짜 불은 그대로)
        if (source.is(DamageTypes.ON_FIRE) && !this.isOnFire()) return false;
        double protect = stats.getDouble("protect");
        if (protect > 0) amount *= (float) (1.0D - protect);
        boolean result = super.hurt(source, amount);
        if (result && !this.level().isClientSide && this.isAlive()) this.animator.playIfFree(HURT);
        if (result && stats.getBoolean("speedBurst")) {
            this.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1, false, false)); // 회피 기동
        }
        return result;
    }

    @Override
    public boolean isSensitiveToWater() {
        return false;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel sl)) return;
        if (this.riseTicks > 0) this.riseTicks--;
        this.animator.tickServer();
        if ((this.animator.released(THROW) || this.animator.released(WALK_THROW)) && this.throwTarget != null && this.throwTarget.isAlive()) {
            throwAt(this.throwTarget);
        }

        // 🌨️ 눈보라 (서리 루트 Ⅴ): 5초마다 주변 감속 + 동상
        if (stats.getInt("frost") >= 5 && this.getTarget() != null && ++this.blizzardTimer >= 100) {
            this.blizzardTimer = 0;
            this.animator.play(BLIZZARD);
            sl.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 1.0D, this.getZ(), 60, 3.0D, 1.0D, 3.0D, 0.05D);
            this.playSound(ModSounds.ENTITY_SNOW_GOLEM_BLIZZARD.get(), 1.5F, 1.0F);
            for (LivingEntity e : GolemCombat.enemiesNear(sl, this.position(), 4.0D)) {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
                e.setTicksFrozen(Math.max(e.getTicksFrozen(), 160));
                GolemCombat.hurtSecondary(e, e.damageSources().freeze(), 2.0F);
            }
        }
        if (this.tickCount % 40 == 0) GuardianCommon.returnHome(this, sl);
        if (stats.getBoolean("glint") && this.tickCount % 10 == 0) {
            sl.sendParticles(ParticleTypes.ENCHANT, this.getX(), this.getY() + 1.2D, this.getZ(), 3, 0.3D, 0.6D, 0.3D, 0.5D);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("GuardianStats", this.stats.copy());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("GuardianStats")) {
            float hp = this.getHealth();
            applyStats(tag.getCompound("GuardianStats"));
            this.setHealth(Math.min(hp, this.getMaxHealth()));
        }
    }

    // ── 새 모습의 동작 ──
    @Override
    public UnitAnimator getAnimator() {
        return this.animator;
    }

    @Override
    public UnitAnimationSet animationSet() {
        return ANIMATIONS;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ANIMATION, 0);
    }

    @Override
    public String baseAnimation() {
        if (this.walkAnimation.speed() < 0.1F) return "idle";
        return this.isAggressive() ? "run" : "walk";
    }

    /** 땅에서 솟아나기 시작합니다. 다 나올 때까지 움직이지 않습니다. */
    void beginRise() {
        this.riseTicks = RISE_TICKS;
        this.animator.play(SPAWN);
    }

    @Override
    protected boolean isImmobile() {
        return this.riseTicks > 0 || super.isImmobile();
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= DEATH_TICKS && !this.level().isClientSide) {
            this.level().broadcastEntityEvent(this, (byte) 60); // 연기
            this.remove(RemovalReason.KILLED);
        }
    }
}
