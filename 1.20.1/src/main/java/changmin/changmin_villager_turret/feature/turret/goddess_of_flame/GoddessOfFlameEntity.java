package changmin.changmin_villager_turret.feature.turret.goddess_of_flame;

import changmin.changmin_villager_turret.api.Shouter;
import changmin.changmin_villager_turret.api.UnitVoice;
import net.minecraft.sounds.SoundEvent;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import changmin.changmin_villager_turret.mounts.GuardKind;
import changmin.changmin_villager_turret.mounts.HeroEscort;
import changmin.changmin_villager_turret.mounts.HeroMount;
import changmin.changmin_villager_turret.mounts.MountKind;
import changmin.changmin_villager_turret.mounts.MountedHero;
import changmin.changmin_villager_turret.mounts.MountsConfig;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

public class GoddessOfFlameEntity extends Monster implements MountedHero, IAlly, IGoddessAttack {
    private static final EntityDataAccessor<Integer> ANIMATION =
            SynchedEntityData.defineId(GoddessOfFlameEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LEVEL =
            SynchedEntityData.defineId(GoddessOfFlameEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_XP =
            SynchedEntityData.defineId(GoddessOfFlameEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MOUNT =
            SynchedEntityData.defineId(GoddessOfFlameEntity.class, EntityDataSerializers.INT);

    private static final UUID GROWTH_ID = UUID.fromString("0d7c1e2a-4c7b-4b63-8f0c-2f5b8f6f3c21");

    private static final UnitAction ATTACK = new UnitAction("attack", 2.0D);
    private static final UnitAction HURT = new UnitAction("hurt", 0.6D);
    /** 같은 동작을 탈것에 앉아서 할 때 */
    private static final UnitAction RIDE_ATTACK = new UnitAction("ride_attack", 2.0D);
    private static final UnitAction RIDE_HURT = new UnitAction("ride_hurt", 0.6D);
    /** 타고 한가롭게 거닐 때의 길찾기 배율. 달리지 않고 걷습니다. */
    private static final double RIDE_STROLL = 0.5D;
    private static final UnitAnimationSet ANIMATIONS = UnitAnimationSet.of(ATTACK, HURT,
            RIDE_ATTACK, RIDE_HURT, MountKind.FLAME_HORSE.ram);

    /** 도안에서 두 손을 번갈아 내지르는 때: 0.116초에 오른손부터, 0.2225초마다 여덟 발 */
    private static final int SHOTS = 8;
    private static final double FIRST_SHOT = 0.116D;
    private static final double SHOT_GAP = 0.2225D;

    private final UnitAnimator animator = new UnitAnimator(this, ANIMATION);
    private final HeroMount mount = new HeroMount(this, DATA_MOUNT, MountKind.FLAME_HORSE);
    private final HeroEscort escort = new HeroEscort(this, GuardKind.EMBER_BLADE, GuardKind.EMBER_SHIELD);
    /** 공격 동작을 시작한 뒤 지난 틱. 공격 중이 아니면 -1 */
    private int attackAge = -1;
    private int shotsFired = 0;
    @Nullable
    private LivingEntity aim;

    public GoddessOfFlameEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ANIMATION, 0);
        this.entityData.define(DATA_LEVEL, 1);
        this.entityData.define(DATA_XP, 0);
        this.entityData.define(DATA_MOUNT, 0);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new GoddessRangedAttackGoal(this));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 1.0D) {
            @Override
            public void start() {
                this.mob.getNavigation().moveTo(this.wantedX, this.wantedY, this.wantedZ, GoddessOfFlameEntity.this.mount.isMounted() ? RIDE_STROLL : this.speedModifier);
            }
        });
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // 좀비 부족 진형만 탐색 및 선제 타겟 공격
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false,
                (entity) -> IZombieTribe.isZombieTribe(entity)));
    }

    @Override
    public void startAttackSequence(LivingEntity target) {
        if (!this.level().isClientSide) {
            this.animator.play(this.mount.isMounted() ? RIDE_ATTACK : ATTACK);
            this.attackAge = 0;
            this.shotsFired = 0;
            this.aim = target;
            this.shouter.shout();
        }
    }

    /** 들이받는 동안에는 불덩이를 쏘지 않습니다. */
    @Override
    public boolean canStartAttack() {
        return !this.mount.isRamming();
    }

    @Override
    public Monster asMonster() {
        return this;
    }

    /** 내지른 손에서 불덩이를 쏩니다. */
    private void spawnFireball(LivingEntity target, boolean rightHand) {
        GoddessFireballEntity fireball = new GoddessFireballEntity(this.level(), this, MountsConfig.GODDESS_DAMAGE.get().floatValue() * (getHeroLevel() - 1));
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        Vec3 side = Vec3.directionFromRotation(0.0F, this.yBodyRot + 90.0F).scale(rightHand ? 0.25D : -0.25D);
        Vec3 hand = this.position().add(0.0D, 1.45D + this.mount.rise(), 0.0D).add(forward.scale(0.8D)).add(side);
        fireball.setPos(hand);
        // 직선 발사 (속도 1.0, 흩어짐 1.0)
        fireball.shoot(target.getX() - hand.x, target.getY(0.5D) - hand.y, target.getZ() - hand.z, 1.0F, 1.0F);
        this.level().addFreshEntity(fireball);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) {
            this.mount.tickClient();
            return;
        }
        this.animator.tickServer();
        this.mount.tickServer();
        this.escort.tickServer();
        if (this.attackAge < 0) return;
        this.attackAge++;
        double due = UnitAnimator.TRANSITION_TICKS + (FIRST_SHOT + SHOT_GAP * this.shotsFired) * 20.0D;
        if (this.attackAge >= due) {
            LivingEntity target = this.getTarget() != null ? this.getTarget() : this.aim;
            if (target != null && target.isAlive()) spawnFireball(target, this.shotsFired % 2 == 0);
            if (++this.shotsFired >= SHOTS) this.attackAge = -1;
        }
    }

    // ── 레벨: 불덩이나 돌진이 적에게 맞을 때마다 경험치가 쌓입니다 ──
    @Override
    public int getHeroLevel() {
        return this.entityData.get(DATA_LEVEL);
    }

    public int getXp() {
        return this.entityData.get(DATA_XP);
    }

    public int getNeededXp() {
        return getHeroLevel() * MountsConfig.GODDESS_XP.get();
    }

    public void addXp(int amount) {
        int xp = getXp() + amount;
        while (xp >= getNeededXp()) {
            xp -= getNeededXp();
            this.entityData.set(DATA_LEVEL, getHeroLevel() + 1);
            onLevelUp();
        }
        this.entityData.set(DATA_XP, xp);
    }

    private void onLevelUp() {
        this.shouter.cry();
        applyGrowth();
        this.heal((float) MountsConfig.GODDESS_HEALTH.get().doubleValue());
        this.playSound(SoundEvents.PLAYER_LEVELUP, 1.0F, 0.8F);
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY(0.5D), this.getZ(), 40, 0.5D, 0.8D, 0.5D, 0.05D);
        }
    }

    private void applyGrowth() {
        AttributeInstance health = this.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) return;
        health.removeModifier(GROWTH_ID);
        health.addPermanentModifier(new AttributeModifier(GROWTH_ID, "Goddess Growth",
                (getHeroLevel() - 1) * MountsConfig.GODDESS_HEALTH.get(), AttributeModifier.Operation.ADDITION));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("HeroLevel", getHeroLevel());
        tag.putInt("HeroXp", getXp());
        this.escort.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("HeroLevel", 99)) this.entityData.set(DATA_LEVEL, Math.max(1, tag.getInt("HeroLevel")));
        if (tag.contains("HeroXp", 99)) this.entityData.set(DATA_XP, tag.getInt("HeroXp"));
        applyGrowth();
        this.escort.load(tag);
    }

    // ── 탈것과 호위무사 (mounts 묶음) ──
    @Override
    public HeroMount getMount() {
        return this.mount;
    }

    @Override
    public HeroEscort getEscort() {
        return this.escort;
    }

    /** 부모의 생성자가 크기를 물을 때는 아직 탈것이 없습니다. */
    @Override
    public EntityDimensions getDimensions(Pose pose) {
        EntityDimensions onFoot = super.getDimensions(pose);
        return this.mount == null ? onFoot : this.mount.size(onFoot);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        float onFoot = super.getStandingEyeHeight(pose, size);
        return this.mount == null ? onFoot : this.mount.eyeHeight(onFoot);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (this.mount != null && DATA_MOUNT.equals(key)) this.mount.onSynced();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.mount.isMounted() ? super.getBoundingBoxForCulling().inflate(1.0D, 0.5D, 1.0D) : super.getBoundingBoxForCulling();
    }

    @Override
    public void die(DamageSource source) {
        if (!this.level().isClientSide) this.mount.dismount();
        super.die(source);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (this.mount.isMounted()) this.playSound(SoundEvents.HORSE_STEP, 0.25F, 1.0F);
        else super.playStepSound(pos, state);
    }

    @Override
    public boolean isCasting() {
        return this.attackAge >= 0;
    }

    @Override
    public void onRamHit(int enemies) {
        addXp(enemies);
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
        String riding = this.mount.riderAnimation();
        return riding != null ? riding : this.walkAnimation.speed() > 0.1F ? "walk" : "idle";
    }

    @Override
    public boolean hasDeathAnimation() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide && this.isAlive()) this.animator.playIfFree(this.mount.isMounted() ? RIDE_HURT : HURT);
        return damaged;
    }

    // ── 아군 유닛은 플레이어가 멀리 가도 사라지지 않음 ──
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    // Monster를 상속하지만 아군이므로 평화로움 난이도에서도 사라지지 않음
    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    // ── 목소리 ──
    private final Shouter shouter = new Shouter(this, UnitVoice.GODDESS);

    @Override public int getAmbientSoundInterval() { return UnitVoice.HERO_IDLE_TICKS; }
    @Override protected SoundEvent getAmbientSound() { return UnitVoice.GODDESS.idle(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return UnitVoice.GODDESS.hurt(); }
    @Override protected SoundEvent getDeathSound() { return UnitVoice.GODDESS.death(); }
}
