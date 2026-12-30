package changmin.changmin_villager_turret.feature.zombie.raged_angel_zombie;

import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.sounds.SoundEvent;
import changmin.changmin_villager_turret.feature.zombie.angel_zombie.AngelHoverGoal;
import changmin.changmin_villager_turret.feature.zombie.angel_zombie.AngelMotion;
import changmin.changmin_villager_turret.feature.zombie.angel_zombie.AngelRangedAttackGoal;
import changmin.changmin_villager_turret.feature.zombie.angel_zombie.IAngelAttack;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import changmin.changmin_villager_turret.ally.IAlly;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;

public class RagedAngelZombieEntity extends Monster implements AnimatedUnit, IZombieTribe, IAngelAttack {
    private static final EntityDataAccessor<Integer> ANIMATION = SynchedEntityData.defineId(RagedAngelZombieEntity.class, EntityDataSerializers.INT);
    // 놓는 순간은 도안에서 손바닥을 내미는 때
    private static final UnitAction ATTACK = new UnitAction("attack", 2.7D, 0.7D);
    private static final UnitAction HURT = new UnitAction("hurt", 1.1D);
    private static final UnitAction RAGE = new UnitAction("rage", 2.3D);
    private static final UnitAnimationSet ANIMATIONS = UnitAnimationSet.of(ATTACK, HURT, RAGE);
    /** 쓰러지는 동작 길이. 더 길면 마지막에 벌떡 일어선 모습이 보입니다. */
    private static final int DEATH_TICKS = 96;

    private final UnitAnimator animator = new UnitAnimator(this, ANIMATION);
    private int nextFlinch = 0;
    private boolean flying = false; // 화면에서만 씁니다
    @Nullable private LivingEntity leader = null;

    // 3연발: 오른손, 왼손, 두 손. 손바닥 높이는 도안에서 잰 값
    private static final double[] PALM_HEIGHTS = {1.36D, 1.41D, 1.10D};
    private static final int SHOT_GAP = 10;
    private static final int RAGE_TICKS = 49;
    private int shotsLeft = 0;
    private int nextShotDelay = 0;
    @Nullable private LivingEntity currentTarget = null;
    private boolean raged = false;
    private int rageTicks = 0;
    private boolean attackWaiting = false;

    public RagedAngelZombieEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 15; // 처치 경험치 (플레이어가 잡았을 때 드롭, 바닐라 몬스터 기본값 5)
        this.moveControl = new FlyingMoveControl(this, 20, true);
    }

    @Override public Monster asMonster() { return this; }
    /** 이 천사를 소환한 사도의 UUID (사도가 재접속 후에도 자기 천사를 찾을 수 있도록) */
    @Nullable
    public java.util.UUID getLeaderUUID() {
        return this.leaderUUID;
    }

    public void setLeader(@Nullable LivingEntity leader) {
        this.leader = leader;
        this.leaderUUID = leader == null ? null : leader.getUUID();
    }

    // 💾 리더 UUID 저장: 월드 재접속 후에도 리더(종말의 사도 등)와의 연결을 복원합니다.
    @Nullable private java.util.UUID leaderUUID = null;
    private int leaderLookupCooldown = 0;

    /** 리더 참조가 끊겼으면(재접속 등) 1초마다 UUID로 다시 찾아 연결합니다. */
    @Nullable
    LivingEntity resolveLeader() {
        // (AI 목표는 2틱마다 호출될 수 있어 tickCount % N 대신 호출 횟수 카운터 사용)
        if (this.leader == null && this.leaderUUID != null && --this.leaderLookupCooldown <= 0
                && this.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            this.leaderLookupCooldown = 10;
            net.minecraft.world.entity.Entity found = serverLevel.getEntity(this.leaderUUID);
            if (found instanceof LivingEntity living) this.leader = living;
        }
        return this.leader;
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.leaderUUID != null) tag.putUUID("LeaderUUID", this.leaderUUID);
        tag.putBoolean("Raged", this.raged);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("LeaderUUID")) this.leaderUUID = tag.getUUID("LeaderUUID");
        this.raged = tag.getBoolean("Raged");
    }


    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ANIMATION, 0);
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new AngelMotion.Body(this);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);
        // 계속 맞아도 몸을 가리는 동작만 되풀이하지 않게 사이를 둡니다
        if (damaged && !this.level().isClientSide && this.isAlive() && this.tickCount >= this.nextFlinch) {
            this.nextFlinch = this.tickCount + 60;
            this.animator.playIfFree(HURT);
        }
        return damaged;
    }

    /** 공격하기로 하면 먼저 힘을 모으고, 0.7초부터 0.5초마다 손을 내밀 때 한 발씩 나갑니다. */
    @Override
    public void startAttackSequence(LivingEntity target) {
        this.currentTarget = target;
        this.attackWaiting = true; // 울부짖는 중이면 끝난 뒤에 쏩니다
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide || !this.isAlive()) return;
        this.setAggressive(this.getTarget() != null);
        this.animator.tickServer();
        if (this.rageTicks > 0) this.rageTicks--;

        // 체력이 처음 절반 아래로 내려가면 한 번 울부짖습니다
        boolean attacking = this.animator.isWindingUp() || this.shotsLeft > 0;
        if (!this.raged && !attacking && this.getHealth() < this.getMaxHealth() * 0.5F) {
            this.raged = true;
            this.rageTicks = RAGE_TICKS;
            this.animator.play(RAGE);
        }
        if (this.attackWaiting && this.rageTicks <= 0 && !attacking) {
            this.attackWaiting = false;
            this.animator.begin(ATTACK, 1.0D);
        }
        if (this.animator.released(ATTACK)) {
            this.shotsLeft = PALM_HEIGHTS.length;
            this.nextShotDelay = 0;
        }
        if (this.shotsLeft <= 0) return;
        if (this.nextShotDelay-- > 0) return;
        if (this.currentTarget != null && this.currentTarget.isAlive()) {
            new RagedShockwaveEntity(this.level()).launch(this, this.currentTarget, PALM_HEIGHTS[PALM_HEIGHTS.length - this.shotsLeft]);
        }
        this.shotsLeft--;
        this.nextShotDelay = SHOT_GAP - 1;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.FLYING_SPEED, 0.7D)
                .add(Attributes.MOVEMENT_SPEED, 0.35D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new ReturnToLeaderGoal(this));
        this.goalSelector.addGoal(2, new AngelRangedAttackGoal(this));
        this.goalSelector.addGoal(3, new AngelHoverGoal(this, this::resolveLeader));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, (entity) -> entity instanceof IAlly));
    }

    // --- 주인 귀환 및 이동 로직 ---
    @Override public void travel(Vec3 p_21280_) {
        if (AngelMotion.fallDead(this)) return;
        if (this.isEffectiveAi() || this.isControlledByLocalInstance()) {
            this.moveRelative(0.02F, p_21280_);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.91F));
        }
        this.calculateEntityAnimation(false);
    }
    @Override protected PathNavigation createNavigation(Level level) { return new FlyingPathNavigation(this, level); }

    static class ReturnToLeaderGoal extends Goal {
        private final RagedAngelZombieEntity angel;
        public ReturnToLeaderGoal(RagedAngelZombieEntity angel) { this.angel = angel; this.setFlags(EnumSet.of(Goal.Flag.MOVE)); }
        @Override public boolean canUse() { return angel.resolveLeader() != null && angel.leader.isAlive() && angel.distanceToSqr(angel.leader) > 400.0D; }
        @Override public void tick() { if (angel.leader != null) angel.getNavigation().moveTo(angel.leader.getX(), angel.leader.getY() + 6, angel.leader.getZ(), 1.6D); }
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
    public String baseAnimation() {
        this.flying = AngelMotion.isTravelling(this, this.flying);
        return this.flying ? "fly" : "idle";
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= DEATH_TICKS && !this.level().isClientSide) {
            this.level().broadcastEntityEvent(this, (byte) 60); // 연기
            this.remove(RemovalReason.KILLED);
        }
    }

    // ── 목소리 ──
    @Override protected SoundEvent getAmbientSound() { return ModSounds.ZOMBIE_COMMON_IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.ZOMBIE_COMMON_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.ZOMBIE_COMMON_DEATH.get(); }
}
