package changmin.changmin_villager_turret.feature.zombie.zombie1;

import changmin.changmin_villager_turret.api.ModSounds;
import net.minecraft.sounds.SoundEvent;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.FoeBodyControl;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import changmin.changmin_villager_turret.registry.ModItems;
import net.minecraft.nbt.CompoundTag; // 🆕 추가
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.syncher.EntityDataAccessor;            // 동기화 변수 관리 클래스
import net.minecraft.network.syncher.EntityDataSerializers;        // 동기화 변수 직렬화 클래스
import net.minecraft.network.syncher.SynchedEntityData;            // 데이터 와처 클래스

public class ZombieBossEntity extends Monster implements AnimatedUnit, IZombieTribe {
    // 렌더러와 서버 연산을 실시간으로 강제 동기화하는 데이터 감시자 변수(EntityDataAccessor) 선언 [1]
    private static final EntityDataAccessor<Integer> DATA_BOSS_LEVEL = SynchedEntityData.defineId(ZombieBossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CURRENT_XP = SynchedEntityData.defineId(ZombieBossEntity.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Integer> DATA_ANIMATION = SynchedEntityData.defineId(ZombieBossEntity.class, EntityDataSerializers.INT);
    /** 레벨이 올라 다섯 발보다 많이 던지는 동안 true. 던지는 동작을 되풀이합니다. */
    private static final EntityDataAccessor<Boolean> DATA_VOLLEY = SynchedEntityData.defineId(ZombieBossEntity.class, EntityDataSerializers.BOOLEAN);

    static final UnitAction ATTACK2 = new UnitAction("attack2", 3.4D);
    static final UnitAction ATTACK3 = new UnitAction("attack3", 3.3D);
    static final UnitAction ATTACK5 = new UnitAction("attack5", 3.2D);
    /** 땅에 닿을 때까지 떨어지는 자세를 유지하므로 길이는 넉넉합니다. */
    static final UnitAction FALL = new UnitAction("attack2_fall", 4.0D);
    static final UnitAction LAND = new UnitAction("attack2_land", 1.05D);
    private static final UnitAction HURT = new UnitAction("hurt", 1.2D);
    private static final UnitAnimationSet ANIMATIONS = UnitAnimationSet.of(ATTACK2, ATTACK3, ATTACK5, FALL, LAND, HURT);
    private static final int DEATH_TICKS = 134;
    private static final double RECOIL_DRAG = 0.6D;
    /** 연달아 맞을 때 움찔거리기만 하지 않도록 두는 간격 */
    private static final int HURT_REST_TICKS = 60;

    private int activeAttack = 0;
    private int attackTick = 0;
    private int hurtRest = 0;
    private boolean falling = false;
    /** 화살을 던진 반동으로 밀려나는 속도 */
    private Vec3 recoil = Vec3.ZERO;

    private final UnitAnimator animator = new UnitAnimator(this, DATA_ANIMATION);

    public ZombieBossEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 100; // 처치 경험치 (플레이어가 잡았을 때 드롭, 바닐라 몬스터 기본값 5)
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 50.0D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.23D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6D);
    }

    // 자바 기본 메모리에만 상주하던 동기화용 메모리를 마인크래프트 데이터 와처 시스템에 등재합니다 [1].
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_BOSS_LEVEL, 1); // 기본 보스 레벨 1 등록
        this.entityData.define(DATA_CURRENT_XP, 0); // 기본 처치 경험치 0 등록
        this.entityData.define(DATA_ANIMATION, 0);
        this.entityData.define(DATA_VOLLEY, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));

        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<LivingEntity>(
                this,
                LivingEntity.class,
                10,
                true,
                false,
                IAlly.class::isInstance
        ));

        this.goalSelector.addGoal(1, new BossPatternGoal(this));

        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    // 💡 좀비 보스의 데이터(레벨 및 경험치)를 월드 세이브파일에 기록하는 메서드
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BossLevel", this.getBossLevel());
        tag.putInt("CurrentXp", this.getCurrentXp());
    }

    // 💡 세이브파일로부터 보스 레벨 및 처치 경험치를 로드하고 최대 체력 속성을 올바르게 업데이트하는 메서드
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BossLevel", 99)) {
            this.setBossLevel(tag.getInt("BossLevel"));
        }
        if (tag.contains("CurrentXp", 99)) {
            this.setCurrentXp(tag.getInt("CurrentXp"));
        }

        // 💡 [속성 주입 동기화] 저장된 보스 레벨 값에 맞춰 최대 체력을 로딩 시점에 올바르게 동기화합니다.
        int loadedLevel = this.getBossLevel();
        double newMaxHealth = 50.0D + (loadedLevel - 1) * 10.0D;
        if (this.getAttribute(Attributes.MAX_HEALTH) != null) {
            this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(newMaxHealth);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();

        // 쓰러지는 동작이 길어졌으니, 쓰러지는 동안에는 쏘지 않습니다
        if (!this.level().isClientSide && this.isAlive()) {
            this.animator.tickServer();
            if (this.hurtRest > 0) this.hurtRest--;
            this.tickRecoil();
            if (this.falling && this.onGround()) {
                this.falling = false;
                this.animator.play(LAND);
            }
            ZombieBossAttackHelper.handleAttackPatterns(this);
            ZombieBossAttackHelper.handlePassiveGimmick(this);
        }
    }

    public int getNeededXp() {
        return this.getBossLevel() * 5; // 동기화 게터 활용
    }

    // 경험치 누적 및 연산을 동기화 변수(EntityData) 기반으로 가동합니다 [1].
    public void recordKill() {
        int nextXp = this.getCurrentXp() + 1;
        this.setCurrentXp(nextXp);
        if (nextXp >= getNeededXp()) {
            levelUp();
        }
    }

    /** 처음부터 이 레벨로 나옵니다. */
    public void startAtLevel(int level) {
        this.setBossLevel(level);
        double health = 50.0D + (level - 1) * 10.0D;
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        this.setHealth((float) health);
    }

    // 레벨업 시 내부 데이터 동기화와 속성 수치를 정확하게 갱신합니다 [1].
    private void levelUp() {
        this.setCurrentXp(0);
        int nextLevel = this.getBossLevel() + 1;
        this.setBossLevel(nextLevel);

        double newMaxHealth = 50.0D + (nextLevel - 1) * 10.0D;
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(newMaxHealth);
        this.setHealth((float) newMaxHealth);
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean hitByPlayer) {
        super.dropCustomDeathLoot(source, looting, hitByPlayer);

        float rewardMultiplier = 1.0F + (this.getBossLevel() - 1) * 0.50F;

        int baseDiamond = this.random.nextInt(5) + 1;
        int finalDiamond = Math.round(baseDiamond * rewardMultiplier);
        this.spawnAtLocation(new ItemStack(Blocks.DIAMOND_BLOCK, finalDiamond));

        int baseTokens = this.random.nextInt(5) + 1;
        int finalTokens = Math.round(baseTokens * rewardMultiplier);

        if (this.getBossLevel() % 5 == 0) {
            finalTokens += 1;
        }

        // 🆕 [수정] TURRET_POINT_TOKEN 대신 TURRET_POINT_TOKEN_MID (중급 토큰)을 드롭하도록 변경
        this.spawnAtLocation(new ItemStack(ModItems.TURRET_POINT_TOKEN_MID.get(), finalTokens));
    }

    public void triggerAttack2() {
        if (this.activeAttack == 0) {
            this.activeAttack = 2;
            this.attackTick = -UnitAnimator.TRANSITION_TICKS; // 동작이 시작 자세로 이어지는 동안 기다립니다
            if (this.getBossLevel() > 1) {
                this.entityData.set(DATA_VOLLEY, true);
            } else {
                this.animator.play(ATTACK2);
            }
        }
    }

    public void triggerAttack3() {
        if (this.activeAttack == 0) {
            this.activeAttack = 3;
            this.attackTick = -UnitAnimator.TRANSITION_TICKS - 2; // 웅크렸다가 솟구칩니다
            this.animator.play(ATTACK3);
        }
    }

    public void triggerAttack5() {
        if (this.activeAttack == 0) {
            this.activeAttack = 5;
            this.attackTick = -UnitAnimator.TRANSITION_TICKS;
            this.animator.play(ATTACK5);
        }
    }

    public boolean isVolleying() { return this.entityData.get(DATA_VOLLEY); }

    /** 많이 던지기가 끝나면 땅에 닿을 때까지 떨어지는 자세를 합니다. */
    void endVolley() {
        if (!this.isVolleying()) return;
        this.entityData.set(DATA_VOLLEY, false);
        this.falling = true;
        this.animator.play(FALL);
    }

    /** 던진 쪽의 반대로 distance 블록만큼 밀려납니다. */
    void kickBack(double dx, double dz, double distance) {
        double length = Math.hypot(dx, dz);
        if (length < 1.0E-4D) return;
        this.recoil = this.recoil.add(new Vec3(-dx / length, 0.0D, -dz / length).scale(distance * (1.0D - RECOIL_DRAG)));
    }

    private void tickRecoil() {
        if (this.recoil.lengthSqr() < 1.0E-5D) return;
        this.move(MoverType.SELF, this.recoil);
        this.recoil = this.recoil.scale(RECOIL_DRAG);
    }

    // 렌더러가 접근하는 Getter와 Setter를 와처(EntityData) 기반으로 고쳐 실시간 반영을 이끌어냅니다.
    public int getBossLevel() { return this.entityData.get(DATA_BOSS_LEVEL); }
    public void setBossLevel(int level) { this.entityData.set(DATA_BOSS_LEVEL, level); }
    public int getCurrentXp() { return this.entityData.get(DATA_CURRENT_XP); }
    public void setCurrentXp(int xp) { this.entityData.set(DATA_CURRENT_XP, xp); }

    public int getActiveAttack() { return this.activeAttack; }
    public void setActiveAttack(int activeAttack) { this.activeAttack = activeAttack; }
    public int getAttackTick() { return this.attackTick; }
    public void setAttackTick(int attackTick) { this.attackTick = attackTick; }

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
        if (this.isVolleying()) return "attack2_loop";
        return this.walkAnimation.speed() > 0.1F ? "walk" : "idle";
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new FoeBodyControl(this, () -> this.isVolleying() || this.animator.isShowingAction());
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
        if (damaged && !this.level().isClientSide && this.isAlive() && this.activeAttack == 0 && this.onGround() && this.hurtRest <= 0) {
            this.animator.playIfFree(HURT);
            this.hurtRest = HURT_REST_TICKS;
        }
        return damaged;
    }

    // ── 목소리 ──
    @Override protected SoundEvent getAmbientSound() { return ModSounds.ZOMBIE_COMMON_IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.ZOMBIE_COMMON_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.ZOMBIE_COMMON_DEATH.get(); }
}
