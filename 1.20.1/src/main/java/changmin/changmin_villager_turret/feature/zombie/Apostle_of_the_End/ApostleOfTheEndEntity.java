package changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End;

import net.minecraft.tags.DamageTypeTags;
import changmin.changmin_villager_turret.api.ModSounds;
import net.minecraft.sounds.SoundEvent;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;

import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.FoeBodyControl;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import changmin.changmin_villager_turret.feature.zombie.angel_zombie.AngelZombieArrow;
import changmin.changmin_villager_turret.feature.zombie.angel_zombie.AngelZombieEntity;
import changmin.changmin_villager_turret.feature.zombie.raged_angel_zombie.RagedAngelZombieEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import changmin.changmin_villager_turret.ally.IAlly;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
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

import java.util.ArrayList;
import java.util.List;

public class ApostleOfTheEndEntity extends Monster implements AnimatedUnit, IZombieTribe {
    private static final EntityDataAccessor<Integer> DATA_SUMMON_TIME = SynchedEntityData.defineId(ApostleOfTheEndEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANGEL_COUNT = SynchedEntityData.defineId(ApostleOfTheEndEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANIMATION = SynchedEntityData.defineId(ApostleOfTheEndEntity.class, EntityDataSerializers.INT);
    public static final int MAX_SUMMON_COOLDOWN = 600;

    /** 등 뒤 고리의 화살이 나가는 순간 */
    static final UnitAction ATTACK = new UnitAction("attack", 1.6D, 0.56D);
    /** 하늘로 올린 고리가 내려앉아 문이 열리는 순간에 천사가 나옵니다. */
    private static final UnitAction SUMMON = new UnitAction("summon", 2.6D, 1.5D);
    private static final UnitAction HURT = new UnitAction("hurt", 0.95D);
    private static final UnitAnimationSet ANIMATIONS = UnitAnimationSet.of(ATTACK, SUMMON, HURT);
    private static final int DEATH_TICKS = 130;
    private static final int HURT_REST_TICKS = 60;
    /** 고리에 박힌 화살의 자리: 옆으로, 위로 (블록) */
    private static final double[][] ARROW_SPOTS = {{0.28D, 2.25D}, {-0.28D, 2.25D}, {0.59D, 1.94D}, {-0.59D, 1.94D}};

    private final UnitAnimator animator = new UnitAnimator(this, DATA_ANIMATION);
    private int hurtRest = 0;
    /** 고리가 내려앉으면 부를 천사 수. 분노한 순간의 세 마리는 나올 때까지 무적이 이어집니다. */
    private int pendingAngels = 0;
    private boolean rageSummon = false;

    // 일반 천사와 분노한 천사를 공통으로 관리하기 위해 Generic 타입을 Monster로 변경합니다.
    // 메모리 목록은 저장되지 않으므로, 주기적으로 주변에서 "리더가 나인 천사"를 다시 찾아 채웁니다. (refreshAngels)
    // → 재접속·청크 재로드 후에도 기존 천사를 인식해서 무적이 유지되고 천사를 중복 소환하지 않습니다.
    private final List<Monster> summonedAngels = new ArrayList<>();
    private static final double ANGEL_SCAN_RANGE = 64.0D;
    private static final int ANGEL_SCAN_INTERVAL = 20;
    private long lastAngelScanTick = Long.MIN_VALUE;

    // 💡 체력이 처음으로 50% 이하가 되었는지 기록할 감지 플래그
    private boolean hasRaged = false;

    public ApostleOfTheEndEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 150; // 처치 경험치 (플레이어가 잡았을 때 드롭, 바닐라 몬스터 기본값 5)
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_SUMMON_TIME, MAX_SUMMON_COOLDOWN);
        this.entityData.define(DATA_ANGEL_COUNT, 0);
        this.entityData.define(DATA_ANIMATION, 0);
    }

    // 💡 게임 저장/로드 시 체력 50% 이하 달성 상태(hasRaged)가 보존되도록 NBT 입출력을 추가합니다.
    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putBoolean("HasRaged", this.hasRaged);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.hasRaged = compound.getBoolean("HasRaged");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 100.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.FOLLOW_RANGE, 40.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new ApostleCirclingAttackGoal(this));
        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, (entity) -> entity instanceof IAlly));
    }

    @Override
    public void aiStep() {
        // 목표 판단(goal)보다 먼저 세어야 놓는 순간이 어긋나지 않습니다
        if (!this.level().isClientSide && this.isAlive()) {
            this.animator.tickServer();
            if (this.hurtRest > 0) this.hurtRest--;
            if (this.animator.released(ATTACK)) this.shootArrows();
            if (this.animator.released(SUMMON)) this.openGates();
            if (this.pendingAngels > 0 && !this.animator.isWindingUp()) this.animator.begin(SUMMON, 1.0D);
        }
        super.aiStep();
        // 쓰러지는 동작이 길어졌으니, 쓰러지는 동안에는 부르지 않습니다
        if (!this.level().isClientSide && this.isAlive()) {
            if (this.tickCount % ANGEL_SCAN_INTERVAL == 0) {
                refreshAngels();
            } else {
                summonedAngels.removeIf(angel -> !angel.isAlive());
            }
            this.entityData.set(DATA_ANGEL_COUNT, summonedAngels.size());

            // 💡 1. 체력이 처음으로 50% 이하가 되었을 때의 특수 소환 기믹
            if (!this.hasRaged && this.getHealth() <= this.getMaxHealth() * 0.5F) {
                this.hasRaged = true;
                this.playSound(ModSounds.ZOMBIE_APOSTLE_RAGE.get(), 2.0F, 1.0F);

                // 기존 소환되어 있던 일반 천사들을 모두 안전하게 월드에서 지우고 리스트를 정리합니다.
                for (Monster angel : this.summonedAngels) {
                    if (angel.isAlive()) {
                        angel.discard();
                    }
                }
                this.summonedAngels.clear();

                // 최대 수치(3마리)만큼 분노한 천사(Raged Angel)를 부르기 시작합니다. 나올 때까지는 무적입니다.
                this.pendingAngels = 3;
                this.rageSummon = true;
                this.animator.begin(SUMMON, 1.0D);

                // 기믹 발동 후 소환 쿨타임을 초기화합니다.
                this.entityData.set(DATA_SUMMON_TIME, MAX_SUMMON_COOLDOWN);
            }

            // 2. 주기적인 소환 로직
            int currentTimer = this.entityData.get(DATA_SUMMON_TIME);
            if (currentTimer > 0) {
                this.entityData.set(DATA_SUMMON_TIME, currentTimer - 1);
            } else {
                if (this.getSummonedAngelsCount() < 3) {
                    this.pendingAngels = Math.max(this.pendingAngels, 1);
                }
                this.entityData.set(DATA_SUMMON_TIME, MAX_SUMMON_COOLDOWN);
            }
        }
    }

    /** 고리가 내려앉은 자리에서 천사가 나옵니다. 분노했다면 분노한 천사가 나옵니다. */
    private void openGates() {
        int count = this.pendingAngels;
        this.pendingAngels = 0;
        this.rageSummon = false;
        for (int i = 0; i < count; i++) {
            BlockPos gate = this.gate(count == 1 ? this.random.nextInt(3) : i);
            if (this.hasRaged) {
                summonRagedAngel(gate);
            } else {
                summonAngel(gate);
            }
        }
    }

    /** 고리 셋이 내려앉는 자리: 앞, 앞의 왼쪽과 오른쪽. 막혀 있으면 사도의 머리 위 */
    private BlockPos gate(int index) {
        double yaw = Math.toRadians(this.yBodyRot + (index - 1) * 68.0F);
        BlockPos pos = BlockPos.containing(this.getX() - Math.sin(yaw) * 1.4D, this.getY() + 0.5D, this.getZ() + Math.cos(yaw) * 1.4D);
        boolean open = this.level().getBlockState(pos).getCollisionShape(this.level(), pos).isEmpty()
                && this.level().getBlockState(pos.above()).getCollisionShape(this.level(), pos.above()).isEmpty();
        return open ? pos : this.blockPosition().above();
    }

    /** 화살 쏘기를 시작합니다. 부르는 중이면 false */
    boolean startAttack() {
        if (this.animator.isWindingUp()) return false;
        this.animator.begin(ATTACK, 1.0D);
        return true;
    }

    /** 살아 있는 천사 수 + 1발. 등 뒤 고리에 박힌 화살의 자리에서 나갑니다. */
    private void shootArrows() {
        LivingEntity target = this.getTarget();
        if (target == null) return;
        int arrowCount = this.getSummonedAngelsCount() + 1;
        for (int i = 0; i < arrowCount; i++) {
            double[] spot = ARROW_SPOTS[i % ARROW_SPOTS.length];
            Vec3 from = this.position().add(new Vec3(spot[0], spot[1], -0.5D).yRot(-this.yBodyRot * Mth.DEG_TO_RAD));
            AngelZombieArrow arrow = new AngelZombieArrow(this.level(), this);
            arrow.setPos(from.x, from.y, from.z);
            double dx = target.getX() - from.x;
            double dy = target.getY(0.33D) - from.y;
            double dz = target.getZ() - from.z;
            arrow.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.15D, dz, 1.6F, 3.0F); // 조금 더 퍼지게
            this.level().addFreshEntity(arrow);
        }
    }

    // 일반 천사 소환
    private void summonAngel(BlockPos pos) {
        if (this.level() instanceof ServerLevel serverLevel) {
            AngelZombieEntity angel = (AngelZombieEntity) ModEntityTypes.ANGEL_ZOMBIE.get().spawn(
                    serverLevel, (net.minecraft.nbt.CompoundTag) null, null, pos,
                    MobSpawnType.MOB_SUMMONED, true, false
            );

            if (angel != null) {
                angel.setLeader(this);
                summonedAngels.add(angel);
                this.playSound(ModSounds.ZOMBIE_APOSTLE_SUMMON.get(), 1.5F, 1.0F);
                this.entityData.set(DATA_ANGEL_COUNT, summonedAngels.size());
            }
        }
    }

    // 💡 분노한 천사(Raged Angel) 소환 신규 메서드
    private void summonRagedAngel(BlockPos pos) {
        if (this.level() instanceof ServerLevel serverLevel) {
            // ※ ModEntityTypes.RAGED_ANGEL_ZOMBIE 명칭이 모드 프로젝트 내 등록된 명칭과 일치하는지 확인해 주세요.
            RagedAngelZombieEntity ragedAngel = (RagedAngelZombieEntity) ModEntityTypes.RAGED_ANGEL_ZOMBIE.get().spawn(
                    serverLevel, (net.minecraft.nbt.CompoundTag) null, null, pos,
                    MobSpawnType.MOB_SUMMONED, true, false
            );

            if (ragedAngel != null) {
                ragedAngel.setLeader(this);
                summonedAngels.add(ragedAngel);
                this.entityData.set(DATA_ANGEL_COUNT, summonedAngels.size());
            }
        }
    }

    /** 주변에서 이 사도가 소환한(리더가 나인) 살아 있는 천사를 다시 찾아 목록을 채웁니다. */
    private void refreshAngels() {
        long now = this.level().getGameTime();
        if (now == this.lastAngelScanTick) return; // 같은 틱에 중복 검색 방지
        this.lastAngelScanTick = now;

        java.util.UUID myId = this.getUUID();
        this.summonedAngels.clear();
        this.summonedAngels.addAll(this.level().getEntitiesOfClass(Monster.class,
                this.getBoundingBox().inflate(ANGEL_SCAN_RANGE),
                m -> m.isAlive() && (
                        (m instanceof AngelZombieEntity a && myId.equals(a.getLeaderUUID()))
                        || (m instanceof RagedAngelZombieEntity r && myId.equals(r.getLeaderUUID())))));
        this.entityData.set(DATA_ANGEL_COUNT, this.summonedAngels.size());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // /kill·공허 등 무적을 무시하는 피해는 천사 보호와 상관없이 그대로 받습니다.
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (!this.level().isClientSide) {
            // 불러온 직후 등 목록이 비어 있으면 한 번 다시 찾아서 무적 판정이 정확하도록
            if (this.summonedAngels.isEmpty()) {
                refreshAngels();
            }
            // 사도가 공격받으면 모든 천사에게 공격자를 알림 (호위 모드)
            if (source.getEntity() instanceof LivingEntity attacker) {
                for (Monster angel : summonedAngels) {
                    if (angel.isAlive()) {
                        angel.setTarget(attacker);
                    }
                }
            }

            // 무적 상태 체크
            if (this.getSummonedAngelsCount() > 0 || this.rageSummon) {
                if (source.getEntity() instanceof Player player) {
                    player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.text.misc.7"), true);
                    this.level().playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.ZOMBIE_APOSTLE_IMMUNE.get(), this.getSoundSource(), 1.0F, 1.0F);
                }
                return false;
            }
        }
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide && this.isAlive() && this.hurtRest <= 0) {
            this.animator.playIfFree(HURT);
            this.hurtRest = HURT_REST_TICKS;
        }
        return damaged;
    }

    public int getSummonTimer() { return this.entityData.get(DATA_SUMMON_TIME); }
    public int getSummonedAngelsCount() { return this.entityData.get(DATA_ANGEL_COUNT); }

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

    // ── 목소리 ──
    @Override protected SoundEvent getAmbientSound() { return ModSounds.ZOMBIE_COMMON_IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.ZOMBIE_COMMON_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.ZOMBIE_COMMON_DEATH.get(); }
}
