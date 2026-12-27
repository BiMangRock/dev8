package changmin.changmin_villager_turret.feature.turret.goddess_of_flame;

import changmin.changmin_villager_turret.api.ModSounds;
import net.minecraft.sounds.SoundEvent;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

public class GoddessOfFlameEntity extends Monster implements AnimatedUnit, IAlly, IGoddessAttack {
    private static final EntityDataAccessor<Integer> ANIMATION =
            SynchedEntityData.defineId(GoddessOfFlameEntity.class, EntityDataSerializers.INT);

    private static final UnitAction ATTACK = new UnitAction("attack", 2.0D);
    private static final UnitAction HURT = new UnitAction("hurt", 0.6D);
    private static final UnitAnimationSet ANIMATIONS = UnitAnimationSet.of(ATTACK, HURT);

    /** 도안에서 두 손을 번갈아 내지르는 때: 0.116초에 오른손부터, 0.2225초마다 여덟 발 */
    private static final int SHOTS = 8;
    private static final double FIRST_SHOT = 0.116D;
    private static final double SHOT_GAP = 0.2225D;

    private final UnitAnimator animator = new UnitAnimator(this, ANIMATION);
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
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // 좀비 부족 진형만 탐색 및 선제 타겟 공격
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false,
                (entity) -> IZombieTribe.isZombieTribe(entity)));
    }

    @Override
    public void startAttackSequence(LivingEntity target) {
        if (!this.level.isClientSide) {
            this.animator.play(ATTACK);
            this.attackAge = 0;
            this.shotsFired = 0;
            this.aim = target;
        }
    }

    @Override
    public Monster asMonster() {
        return this;
    }

    /** 내지른 손에서 불덩이를 쏩니다. */
    private void spawnFireball(LivingEntity target, boolean rightHand) {
        GoddessFireballEntity fireball = new GoddessFireballEntity(this.level, this);
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        Vec3 side = Vec3.directionFromRotation(0.0F, this.yBodyRot + 90.0F).scale(rightHand ? 0.25D : -0.25D);
        Vec3 hand = this.position().add(0.0D, 1.45D, 0.0D).add(forward.scale(0.8D)).add(side);
        fireball.setPos(hand);
        // 직선 발사 (속도 1.0, 흩어짐 1.0)
        fireball.shoot(target.getX() - hand.x, target.getY(0.5D) - hand.y, target.getZ() - hand.z, 1.0F, 1.0F);
        this.level.addFreshEntity(fireball);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level.isClientSide) return;
        this.animator.tickServer();
        if (this.attackAge < 0) return;
        this.attackAge++;
        double due = UnitAnimator.TRANSITION_TICKS + (FIRST_SHOT + SHOT_GAP * this.shotsFired) * 20.0D;
        if (this.attackAge >= due) {
            LivingEntity target = this.getTarget() != null ? this.getTarget() : this.aim;
            if (target != null && target.isAlive()) spawnFireball(target, this.shotsFired % 2 == 0);
            if (++this.shotsFired >= SHOTS) this.attackAge = -1;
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
    public String baseAnimation() {
        return this.animationSpeed > 0.1F ? "walk" : "idle";
    }

    @Override
    public boolean hasDeathAnimation() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level.isClientSide && this.isAlive()) this.animator.playIfFree(HURT);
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
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.HERO_GODDESS_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.HERO_COMMON_DEATH.get(); }
}
