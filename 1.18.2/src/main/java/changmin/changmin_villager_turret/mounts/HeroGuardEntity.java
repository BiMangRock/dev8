package changmin.changmin_villager_turret.mounts;

import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.EnumSet;

/** 영웅 곁을 지키는 호위무사. 영웅에게 다가오는 적을 먼저 막고, 멀리 떨어지지 않습니다. */
public class HeroGuardEntity extends PathfinderMob implements IAlly, AnimatedUnit {

    private static final EntityDataAccessor<Integer> ANIMATION = SynchedEntityData.defineId(HeroGuardEntity.class, EntityDataSerializers.INT);

    private static final UnitAction BLOCK = new UnitAction("guard", 1.0D);
    private static final UnitAction APPEAR = new UnitAction("appear", 1.1D);
    /** 쓰러지는 동작 1.35초와 이어지는 3틱 */
    private static final int DEATH_TICKS = 30;
    /** 영웅에게서 이 거리 안의 적만 쫓습니다. */
    private static final double WATCH_RANGE = 12.0D;
    private static final double RETURN_RANGE = 16.0D;
    private static final double TELEPORT_RANGE = 28.0D;
    private static final double REACH = 2.6D;
    private static final float FLYING_SPEED = 0.035F;

    public final GuardKind kind;
    private final UnitAnimationSet animations;
    private final UnitAnimator animator = new UnitAnimator(this, ANIMATION);
    @Nullable
    private PathfinderMob hero;
    /** 영웅의 오른쪽이면 1, 왼쪽이면 -1 */
    private int side = 1;
    private int grownTo;
    private int blockCooldown;
    @Nullable
    private Entity struck;

    HeroGuardEntity(EntityType<HeroGuardEntity> type, Level level, GuardKind kind) {
        super(type, level);
        this.kind = kind;
        this.animations = UnitAnimationSet.of(kind.attack, BLOCK, APPEAR);
        this.xpReward = 0;
        this.maxUpStep = 1.0F;
        if (kind.flies) {
            this.moveControl = new FlyingMoveControl(this, 20, true);
            this.flyingSpeed = FLYING_SPEED;
            this.setNoGravity(true);
        }
        // 부모의 생성자에서는 아직 종류를 모르므로 길찾기를 여기서 다시 정합니다.
        this.navigation = createNavigation(level);
    }

    static AttributeSupplier.Builder createAttributes(GuardKind kind) {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 50.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.33D)
                .add(Attributes.FLYING_SPEED, 0.7D)
                .add(Attributes.ATTACK_DAMAGE, 7.0D)
                .add(Attributes.ARMOR, kind.shield ? 8.0D : 2.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, kind.shield ? 0.7D : 0.3D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ANIMATION, 0);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        if (this.kind == null || !this.kind.flies) {
            GroundPathNavigation ground = new GroundPathNavigation(this, level);
            ground.setCanOpenDoors(true);
            return ground;
        }
        FlyingPathNavigation flying = new FlyingPathNavigation(this, level);
        flying.setCanOpenDoors(false);
        flying.setCanFloat(true);
        flying.setCanPassDoors(true);
        return flying;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new StayCloseGoal());
        this.goalSelector.addGoal(2, new StrikeGoal());
        this.goalSelector.addGoal(3, new PostGoal());
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    // ───────────────────── 영웅과의 사이 ─────────────────────

    void follow(PathfinderMob hero, int side) {
        this.hero = hero;
        this.side = side;
    }

    /** 영웅의 레벨에 맞춰 튼튼해집니다. */
    void growWith(int heroLevel) {
        if (heroLevel == this.grownTo) return;
        this.grownTo = heroLevel;
        int extra = Math.max(0, heroLevel - MountsConfig.GUARD_LEVEL.get());
        double before = this.getMaxHealth();
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MountsConfig.GUARD_HEALTH.get() + extra * 3.0D);
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(MountsConfig.GUARD_DAMAGE.get() * (this.kind.shield ? 0.6D : 1.0D));
        if (this.getMaxHealth() > before) this.heal((float) (this.getMaxHealth() - before));
    }

    /** 영웅 옆 조금 앞의 제자리 */
    Vec3 post() {
        if (this.hero == null) return this.position();
        Vec3 ahead = Vec3.directionFromRotation(0.0F, this.hero.yBodyRot);
        Vec3 right = Vec3.directionFromRotation(0.0F, this.hero.yBodyRot + 90.0F);
        return this.hero.position().add(right.scale(1.9D * this.side)).add(ahead.scale(0.5D)).add(0.0D, this.kind.flies ? 0.3D : 0.0D, 0.0D);
    }

    void arrive() {
        this.animator.play(APPEAR);
        sparkle(this.kind.flies ? ParticleTypes.END_ROD : ParticleTypes.FLAME, 14);
        this.playSound(this.kind.flies ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.FIRECHARGE_USE, 0.6F, this.kind.flies ? 1.4F : 1.2F);
    }

    /** 영웅이 돌아가거나 쓰러지면 함께 사라집니다. */
    private void leave() {
        sparkle(ParticleTypes.POOF, 10);
        this.discard();
    }

    private void sparkle(ParticleOptions particle, int count) {
        if (this.level instanceof ServerLevel server) server.sendParticles(particle, this.getX(), this.getY(0.5D), this.getZ(), count, 0.35D, 0.5D, 0.35D, 0.03D);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level.isClientSide) return;
        this.animator.tickServer();
        if (this.blockCooldown > 0) this.blockCooldown--;
        if (this.hero != null) {
            if (!this.hero.isAlive() || this.hero.level != this.level) {
                if (this.isAlive()) leave();
                return;
            }
            if (this.tickCount % 10 == 0) this.setTarget(threat());
            if (this.distanceToSqr(this.hero) > TELEPORT_RANGE * TELEPORT_RANGE) teleportToHero();
        }
        if (this.animator.released(this.kind.attack) && this.struck != null) strike(this.struck);
    }

    /** 영웅에게 가장 가까운 적. 영웅을 노리는 적이 먼저입니다. */
    @Nullable
    private LivingEntity threat() {
        return Foes.around(this.level, this.hero.position().add(0.0D, -2.0D, 0.0D), WATCH_RANGE, 7.0D, true).stream()
                .filter(this::hasLineOfSight)
                .min(Comparator.comparingDouble(enemy -> this.hero.distanceToSqr(enemy) * 0.5D + this.distanceToSqr(enemy) * 0.5D
                        - (enemy instanceof Mob mob && mob.getTarget() == this.hero ? 64.0D : 0.0D)))
                .orElse(null);
    }

    private void teleportToHero() {
        Vec3 spot = post();
        if (!this.level.noCollision(this, this.getBoundingBox().move(spot.subtract(this.position())))) spot = this.hero.position();
        this.getNavigation().stop();
        this.moveTo(spot.x, spot.y, spot.z, this.hero.yBodyRot, 0.0F);
        sparkle(this.kind.flies ? ParticleTypes.END_ROD : ParticleTypes.FLAME, 8);
    }

    // ───────────────────── 싸움 ─────────────────────

    /** 때리기로 하면 먼저 무기를 치켜들고, 닿는 순간에 {@link #strike}가 피해를 줍니다. */
    @Override
    public boolean doHurtTarget(Entity target) {
        if (this.animator.isWindingUp()) return false;
        this.struck = target;
        this.animator.begin(this.kind.attack, 1.0D);
        return true;
    }

    private void strike(Entity target) {
        this.struck = null;
        if (!target.isAlive() || reachTo(target) > REACH + 0.8D) return;
        if (!target.hurt(DamageSource.mobAttack(this), (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE))) return;
        if (!this.kind.flies) target.setSecondsOnFire(3);
        if (target instanceof LivingEntity victim && !Foes.isBoss(victim)) {
            victim.knockback(this.kind.shield ? 0.7D : 0.35D, this.getX() - victim.getX(), this.getZ() - victim.getZ());
        }
        this.playSound(this.kind.flies ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F, this.kind.flies ? 1.4F : 0.8F);
    }

    /** 몸 가장자리까지의 거리 */
    private double reachTo(Entity target) {
        double flat = Math.hypot(target.getX() - this.getX(), target.getZ() - this.getZ()) - target.getBbWidth() * 0.5D;
        double high = Math.max(0.0D, Math.max(target.getY() - this.getY(1.0D), this.getY() - target.getY(1.0D)));
        return Math.hypot(Math.max(0.0D, flat), high);
    }

    /** 막을 수 있으면 공격이 온 쪽으로 돌아 막습니다. */
    boolean tryBlock(@Nullable Vec3 from) {
        if (!this.isAlive() || this.blockCooldown > 0 || this.animator.isWindingUp()) return false;
        this.blockCooldown = MountsConfig.GUARD_BLOCK_SECONDS.get() * 20;
        if (from != null) {
            float yaw = (float) (Mth.atan2(from.z - this.getZ(), from.x - this.getX()) * Mth.RAD_TO_DEG) - 90.0F;
            this.setYRot(yaw);
            this.setYBodyRot(yaw);
            this.setYHeadRot(yaw);
        }
        this.animator.play(BLOCK);
        this.playSound(SoundEvents.SHIELD_BLOCK, 0.8F, this.kind.flies ? 1.4F : 0.9F);
        return true;
    }

    /** 다친 뒤 적이 없으면 천천히 낫습니다. */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.tickCount % 40 == 0 && this.getTarget() == null && this.getHealth() < this.getMaxHealth()) this.heal(2.0F);
    }

    @Override
    protected void tickDeath() {
        if (++this.deathTime >= DEATH_TICKS && !this.level.isClientSide) this.remove(RemovalReason.KILLED);
    }

    // ───────────────────── 날기 ─────────────────────

    @Override
    public void travel(Vec3 input) {
        if (!this.kind.flies || this.isDeadOrDying()) {
            super.travel(input);
            return;
        }
        this.moveRelative(this.isInWater() || this.isInLava() ? 0.02F : this.flyingSpeed, input);
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.86D));
        this.calculateEntityAnimation(this, false);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return !this.kind.flies && super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        if (!this.kind.flies) super.checkFallDamage(y, onGround, state, pos);
    }

    /** 영웅과 다른 아군은 밀어내지 않고, 호위무사끼리는 겹쳐 서지 않습니다. */
    @Override
    protected void doPush(Entity entity) {
        if (!(entity instanceof IAlly) || entity instanceof HeroGuardEntity) super.doPush(entity);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    // ───────────────────── 동작과 소리 ─────────────────────

    @Override
    public UnitAnimator getAnimator() {
        return this.animator;
    }

    @Override
    public UnitAnimationSet animationSet() {
        return this.animations;
    }

    @Override
    public String baseAnimation() {
        return this.animationSpeed > 0.12F ? "walk" : "idle";
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return this.kind.flies ? SoundEvents.AMETHYST_BLOCK_HIT : SoundEvents.ARMOR_EQUIP_NETHERITE;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return this.kind.flies ? SoundEvents.AMETHYST_CLUSTER_BREAK : SoundEvents.FIRE_EXTINGUISH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (!this.kind.flies) this.playSound(SoundEvents.ARMOR_EQUIP_CHAIN, 0.12F, 0.8F);
    }

    // ───────────────────── 행동 ─────────────────────

    /** 너무 멀어지면 싸움을 그만두고 영웅에게 돌아갑니다. */
    private final class StayCloseGoal extends Goal {

        StayCloseGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return hero != null && distanceToSqr(hero) > RETURN_RANGE * RETURN_RANGE;
        }

        @Override
        public boolean canContinueToUse() {
            return hero != null && distanceToSqr(hero) > 25.0D;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (tickCount % 10 == 0 || getNavigation().isDone()) getNavigation().moveTo(hero, 1.35D);
        }
    }

    private final class StrikeGoal extends MeleeAttackGoal {

        StrikeGoal() {
            super(HeroGuardEntity.this, 1.15D, true);
        }

        @Override
        protected double getAttackReachSqr(LivingEntity target) {
            double reach = REACH + target.getBbWidth() * 0.5D;
            return reach * reach;
        }
    }

    /** 적이 없으면 영웅 옆의 제자리를 지킵니다. */
    private final class PostGoal extends Goal {

        PostGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return hero != null && getTarget() == null && position().distanceToSqr(post()) > 4.0D;
        }

        @Override
        public boolean canContinueToUse() {
            return hero != null && getTarget() == null && position().distanceToSqr(post()) > 0.6D;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Vec3 post = post();
            double distance = position().distanceTo(post);
            double speed = distance > 5.0D ? 1.25D : distance > 2.0D ? 0.95D : 0.6D;
            if (kind.flies && distance < 6.0D && hasLineOfSight(hero)) {
                getNavigation().stop();
                getMoveControl().setWantedPosition(post.x, post.y, post.z, speed);
            } else if (tickCount % 5 == 0 || getNavigation().isDone()) {
                getNavigation().moveTo(post.x, post.y, post.z, speed);
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }
}
