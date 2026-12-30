package changmin.changmin_villager_turret.feature.zombie.assassin2;

import changmin.changmin_villager_turret.effects.ModParticles;
import changmin.changmin_villager_turret.api.ModSounds;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.sounds.SoundEvent;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.FoeBodyControl;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.nbt.CompoundTag; // 🆕 추가
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class Assassin2Entity extends Monster implements AnimatedUnit, IZombieTribe {
    private static final EntityDataAccessor<Integer> DATA_ANIMATION = SynchedEntityData.defineId(Assassin2Entity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ASSASSIN_LEVEL = SynchedEntityData.defineId(Assassin2Entity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CURRENT_XP = SynchedEntityData.defineId(Assassin2Entity.class, EntityDataSerializers.INT);

    /** 두 번째 칼을 휘두르는 순간에 검귀가 나갑니다. */
    static final UnitAction ATTACK = new UnitAction("attack", 1.15D, 0.56D);
    /** 웅크렸다가 0.2초에 뛰어오릅니다. */
    static final UnitAction JUMP = new UnitAction("jump", 1.75D, 0.2D);
    private static final UnitAction HURT = new UnitAction("hurt", 0.8D);
    private static final UnitAnimationSet ANIMATIONS = UnitAnimationSet.of(ATTACK, JUMP, HURT);
    private static final int DEATH_TICKS = 106;
    private static final int HURT_REST_TICKS = 50;
    /** 이어지는 자세 3틱 + 착지(1.33초)까지 */
    private static final int FLIP_TICKS = 30;
    private static final int AIR_JUMP_DELAY = 7;

    private final UnitAnimator animator = new UnitAnimator(this, DATA_ANIMATION);
    private int hurtRest = 0;
    /** 공중제비가 끝날 때까지 남은 틱 */
    private int flipTicks = 0;
    /** 공중에서 한 번 더 뛸 때까지 남은 틱 */
    private int airJumpDelay = 0;

    public Assassin2Entity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 15; // 처치 경험치 (플레이어가 잡았을 때 드롭, 바닐라 몬스터 기본값 5)
        this.setMaxUpStep(1.0F);
    }

    @Override
    public void jumpFromGround() { super.jumpFromGround(); }

    public void performAssassinJump() { this.jumpFromGround(); }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0D)
                .add(Attributes.ATTACK_DAMAGE, 4.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.35D)
                .add(Attributes.FOLLOW_RANGE, 40.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ANIMATION, 0);
        this.entityData.define(DATA_ASSASSIN_LEVEL, 1);
        this.entityData.define(DATA_CURRENT_XP, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));

        // 💡 통합된 AI 하나만 등록 (이동과 공격을 동시에 수행)
        this.goalSelector.addGoal(1, new Assassin2IntegratedGoal(this));

        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, IAlly::isAllyEntity));
    }

    // 💡 암살자 저장 데이터를 NBT 파일에 기록하는 메서드
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("AssassinLevel", this.getAssassinLevel());
        tag.putInt("CurrentXp", this.getCurrentXp());
    }

    // 💡 세이브파일로부터 암살자 레벨/경험치 복구 및 속성 재설정 메서드
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("AssassinLevel", 99)) {
            this.setAssassinLevel(tag.getInt("AssassinLevel"));
        }
        if (tag.contains("CurrentXp", 99)) {
            this.setCurrentXp(tag.getInt("CurrentXp"));
        }

        // 💡 [속성 동기화] 저장된 레벨 값에 맞게 최대 체력과 공격력을 파일 로딩 시점에 올바르게 주입합니다.
        int loadedLevel = this.getAssassinLevel();

        double newMaxHealth = 30.0D + (loadedLevel - 1) * 5.0D;
        if (this.getAttribute(Attributes.MAX_HEALTH) != null) {
            this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(newMaxHealth);
        }

        double d = 4.0D + (loadedLevel - 1) * 1.0D;
        if (this.getAttribute(Attributes.ATTACK_DAMAGE) != null) {
            this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(d);
        }
    }

    @Override
    public void aiStep() {
        // 목표 판단(goal)보다 먼저 세어야 놓는 순간이 어긋나지 않습니다
        if (!this.level().isClientSide && this.isAlive()) {
            this.animator.tickServer();
            if (this.hurtRest > 0) this.hurtRest--;
            if (this.animator.released(ATTACK)) this.shootSwordGhoul();
            this.tickFlip();
        }
        super.aiStep();
    }

    // 레벨업 로직 (기존 유지)
    public int getNeededXp() { return this.getAssassinLevel() * 3; }
    public void recordKill() {
        int nextXp = this.getCurrentXp() + 1;
        this.setCurrentXp(nextXp);
        if (nextXp >= getNeededXp()) levelUp();
    }
    private void levelUp() {
        this.setCurrentXp(0);
        int nextLevel = this.getAssassinLevel() + 1;
        this.setAssassinLevel(nextLevel);
        double newMaxHealth = 30.0D + (nextLevel - 1) * 5.0D;
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(newMaxHealth);
        this.setHealth((float) newMaxHealth);
        double d = 4.0D + (nextLevel - 1) * 1.0D;
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(d);
    }

    public int getAssassinLevel() { return this.entityData.get(DATA_ASSASSIN_LEVEL); }
    public void setAssassinLevel(int level) { this.entityData.set(DATA_ASSASSIN_LEVEL, level); }
    public int getCurrentXp() { return this.entityData.get(DATA_CURRENT_XP); }
    public void setCurrentXp(int xp) { this.entityData.set(DATA_CURRENT_XP, xp); }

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
        return this.walkAnimation.speed() > 0.1F ? "walk" : "idle";
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new FoeBodyControl(this, () -> this.animator.isShowingAction());
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= DEATH_TICKS && !this.level().isClientSide) {
            this.level().broadcastEntityEvent(this, (byte) 60); // 연기
            this.remove(RemovalReason.KILLED);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide && this.isAlive() && this.hurtRest <= 0) {
            this.animator.playIfFree(HURT);
            this.hurtRest = HURT_REST_TICKS;
        }
        return damaged;
    }

    // ── 공격과 점프 ──
    /** 베기를 시작합니다. 공중제비를 도는 중이면 베는 동작 없이 바로 날립니다. 이미 베는 중이면 false */
    boolean startAttack() {
        if (this.isFlipping()) {
            this.shootSwordGhoul();
            return true;
        }
        if (this.animator.isWindingUp()) return false;
        this.animator.begin(ATTACK, 1.0D);
        return true;
    }

    private void shootSwordGhoul() {
        LivingEntity target = this.getTarget();
        if (target == null) return;
        // 3D 조준 벡터 계산 (눈 높이 기준)
        Vec3 start = this.position().add(0, this.getEyeHeight(), 0);
        Vec3 end = target.position().add(0, target.getEyeHeight() * 0.8, 0);
        Vec3 move = end.subtract(start).normalize().scale(0.9D);
        this.level().addFreshEntity(new SwordGhoulEntity(this.level(), this, move.x, move.y, move.z));
    }

    boolean isFlipping() {
        return this.flipTicks > 0;
    }

    /** 웅크렸다가 두 번 뛰며 공중제비를 돕니다. 베는 중이면 false */
    boolean startFlip() {
        if (this.animator.isWindingUp()) return false;
        this.animator.begin(JUMP, 1.0D);
        this.flipTicks = FLIP_TICKS;
        return true;
    }

    private void tickFlip() {
        if (this.flipTicks > 0) this.flipTicks--;
        if (this.animator.released(JUMP)) {
            this.leap();
            this.airJumpDelay = AIR_JUMP_DELAY;
        } else if (this.airJumpDelay > 0 && --this.airJumpDelay == 0 && !this.onGround()) {
            this.performAirJump();
            // 이단 점프 시 더 강력한 공중 대쉬 효과
            Vec3 dash = this.getLookAngle().scale(0.8);
            this.setDeltaMovement(this.getDeltaMovement().add(dash.x, 0.1, dash.z));
        }
    }

    /** 보는 쪽으로 살짝 나아가며 뛰어오릅니다. */
    void leap() {
        this.performAssassinJump();
        Vec3 dash = this.getLookAngle().scale(0.5);
        this.setDeltaMovement(this.getDeltaMovement().add(dash.x, 0.2, dash.z));
    }

    public void performAirJump() {
        // 현재 속도를 가져와서 Y값(높이)만 위로 다시 설정 (0.5D 정도가 적당함)
        Vec3 currentMove = this.getDeltaMovement();
        this.setDeltaMovement(currentMove.x, 0.5D, currentMove.z);

        // 이단 점프 시 소리와 파티클 효과 (닌자 느낌)
        if (!this.level().isClientSide) {
            ((ServerLevel)this.level()).sendParticles(ModParticles.SHADOW_PUFF.get(), this.getX(), this.getY() + 0.2, this.getZ(), 3, 0.3, 0.05, 0.3, 0.03);
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.ZOMBIE_ASSASSIN_JUMP.get(), this.getSoundSource(), 1.0F, 1.0F);
        }
    }

    // ── 목소리 ──
    @Override protected SoundEvent getAmbientSound() { return ModSounds.ZOMBIE_COMMON_IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.ZOMBIE_COMMON_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.ZOMBIE_COMMON_DEATH.get(); }
}
