package changmin.changmin_villager_turret.feature.turret.golem;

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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 🛡️ 수호 철골렘 (철골렘 터렛이 소환). 능력은 바닐라 철골렘에서 시작합니다.
 * 능력치는 터렛 업그레이드에서 계산한 stats 태그로 받습니다.
 */
public class GuardianIronGolem extends IronGolem implements IAlly, AnimatedUnit {

    private static final EntityDataAccessor<Integer> ANIMATION = SynchedEntityData.defineId(GuardianIronGolem.class, EntityDataSerializers.INT);
    private static final UnitAction ATTACK = new UnitAction("attack", 1.2D, 0.46D);
    private static final UnitAction SLAM = new UnitAction("slam", 2D, 0.86D);
    private static final UnitAction HURT = new UnitAction("hurt", 1D);
    private static final UnitAction RISE = new UnitAction("rise", 3D);
    private static final UnitAction TAUNT = new UnitAction("taunt", 3D);
    private static final UnitAnimationSet ANIMATIONS = UnitAnimationSet.of(ATTACK, SLAM, HURT, RISE, TAUNT);
    private static final double STRIKE_REACH = 3.5D;
    private static final int RISE_TICKS = 63;
    private static final int DEATH_TICKS = 64;
    /** 바닐라 근접 공격 간격(틱). 휘두르는 동작을 이 안에 끝냅니다. */
    private static final int ATTACK_INTERVAL = 20;

    private CompoundTag stats = new CompoundTag();
    private int slamTimer = 0;
    private int riseTicks = 0;
    @Nullable
    private Entity strikeTarget;
    private final UnitAnimator animator = new UnitAnimator(this, ANIMATION);

    public GuardianIronGolem(EntityType<? extends IronGolem> type, Level level) {
        super(type, level);
        this.setPlayerCreated(true); // 플레이어를 적대하지 않음
    }

    public void applyStats(CompoundTag stats) {
        this.stats = stats.copy();
        set(Attributes.MAX_HEALTH, stats.getDouble("hp"));
        set(Attributes.ATTACK_DAMAGE, stats.getDouble("dmg"));
        set(Attributes.KNOCKBACK_RESISTANCE, stats.getDouble("kbRes"));
        int resist = stats.getInt("resist");
        if (resist >= 0) {
            this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, Integer.MAX_VALUE, resist, false, false));
        }
        if (this.getHealth() > this.getMaxHealth()) this.setHealth(this.getMaxHealth());
    }

    private void set(net.minecraft.world.entity.ai.attributes.Attribute attr, double value) {
        var inst = this.getAttribute(attr);
        if (inst != null && value > 0) inst.setBaseValue(value);
    }

    /** 때리기로 하면 먼저 주먹을 휘두르고, 닿는 순간에 {@link #strike}가 피해를 줍니다. */
    @Override
    public boolean doHurtTarget(Entity target) {
        if (this.animator.isWindingUp()) return false;
        this.strikeTarget = target;
        this.animator.begin(ATTACK, UnitAnimator.speedFor(ATTACK, ATTACK_INTERVAL));
        return true;
    }

    private boolean strike(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) this.playSound(ModSounds.ENTITY_IRON_GOLEM_PUNCH.get(), 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
        if (hit && target instanceof LivingEntity living) {
            if (stats.getBoolean("fire")) living.setSecondsOnFire(4);
            double kb = stats.getDouble("extraKb");
            if (kb > 0) {
                if (GolemCombat.isBoss(living)) kb *= 0.5D;
                living.knockback(kb, this.getX() - living.getX(), this.getZ() - living.getZ());
            }
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        double protect = stats.getDouble("protect");
        if (protect > 0) amount *= (float) (1.0D - protect);
        boolean result = super.hurt(source, amount);
        if (result && !this.level().isClientSide && this.isAlive()) this.animator.playIfFree(HURT);
        double thorns = stats.getDouble("thorns");
        if (result && thorns > 0 && !GolemCombat.isSecondary() && source.getDirectEntity() instanceof LivingEntity attacker
                && source.getEntity() == attacker && GolemCombat.isEnemy(attacker)) {
            GolemCombat.hurtSecondary(attacker, this.damageSources().thorns(this), (float) (amount * thorns));
        }
        return result;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.level() instanceof ServerLevel sl)) return;
        if (this.riseTicks > 0) this.riseTicks--;
        this.animator.tickServer();
        if (this.animator.released(ATTACK) && this.strikeTarget != null && this.strikeTarget.isAlive()
                && this.distanceToSqr(this.strikeTarget) <= STRIKE_REACH * STRIKE_REACH) {
            strike(this.strikeTarget);
        }

        // 💥 지면 강타 (파괴 루트 Ⅳ+)
        int interval = stats.getInt("slamInterval");
        if (interval > 0 && this.getTarget() != null && ++this.slamTimer >= interval && !this.animator.isWindingUp()) {
            this.slamTimer = 0;
            this.animator.begin(SLAM, UnitAnimator.speedFor(SLAM, interval));
        }
        if (this.animator.released(SLAM)) {
            float radius = stats.getFloat("slamRadius");
            Vec3 c = this.position();
            sl.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.2D, c.z, 3, radius * 0.4D, 0.1D, radius * 0.4D, 0.0D);
            this.playSound(ModSounds.ENTITY_IRON_GOLEM_SLAM.get(), 1.5F, 1.0F);
            for (LivingEntity e : GolemCombat.enemiesNear(sl, c, radius)) {
                GolemCombat.hurtSecondary(e, this.damageSources().mobAttack(this), stats.getFloat("slamDmg"));
                e.setDeltaMovement(e.getDeltaMovement().add(0.0D, 0.5D, 0.0D));
            }
        }

        if (this.tickCount % 40 == 0) {
            // 🗣️ 수호 거인 (방패 루트 Ⅴ): 주변 좀비 도발
            if (stats.getBoolean("taunt")) {
                if (this.getTarget() != null && this.tickCount % 200 == 0) this.animator.playIfFree(TAUNT);
                for (LivingEntity e : GolemCombat.enemiesNear(sl, this.position(), 10.0D)) {
                    if (e instanceof Mob mob) mob.setTarget(this);
                }
            }
            GuardianCommon.returnHome(this, sl);
        }
        if (stats.getBoolean("glint") && this.tickCount % 10 == 0) {
            sl.sendParticles(ParticleTypes.ENCHANT, this.getX(), this.getY() + 1.5D, this.getZ(), 4, 0.5D, 0.8D, 0.5D, 0.5D);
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
    public void beginRise() {
        this.riseTicks = RISE_TICKS;
        this.animator.play(RISE);
    }

    /** 이 시간(틱)이 지나면 사라집니다. */
    public void fightFor(int ticks) {
        this.getPersistentData().putInt(GuardianEventHandler.K_LIFETIME, ticks);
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
