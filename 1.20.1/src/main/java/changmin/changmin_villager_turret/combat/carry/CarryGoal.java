package changmin.changmin_villager_turret.combat.carry;

import changmin.changmin_villager_turret.combat.CombatConfig;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretEntity;
import changmin.changmin_villager_turret.registry.ModEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * 캐리 모드로 움직이기. 쏘기, 소환, 치유는 터렛이 원래 하던 대로 하고, 여기서는 어디로 어떻게 갈지만 정합니다.
 * 탱커와 철골렘 터렛은 다가가서 때리기도 합니다.
 */
final class CarryGoal extends Goal {

    private static final int THINK_TICKS = 8;
    /** 적이 이보다 가까우면 거리를 벌립니다. */
    private static final double TOO_CLOSE = 4.5D;
    /** 제자리에 돌아온 것으로 보는 거리 */
    private static final double AT_POST = 0.25D;
    /** 이만큼 길을 못 찾으면 제자리로 옮깁니다. */
    private static final int LOST_TICKS = 300;
    private static final double REACH = 2.8D;

    private final PathfinderMob turret;
    private final CarryMotion.Gait gait;
    private final UnitAnimator animator;

    private int think;
    /** 지금 가는 속도(블록/초). 0이면 서 있음 */
    private double pace;
    private Vec3 last = Vec3.ZERO;
    private boolean moved;
    /** 제자리에서 쏘기 시작했으면 다 쏠 때까지 서 있습니다. */
    private boolean rooted;
    private boolean wasWinding;
    private int lost;
    private boolean away;
    private int strikeCooldown;
    private int chargeCooldown;
    private boolean charging;
    private int strollCooldown;
    /** 제자리에 거의 다 왔을 때 똑바로 맞춰 들어갈 자리 */
    @Nullable
    private Vec3 parking;

    CarryGoal(PathfinderMob turret, CarryMotion.Gait gait) {
        this.turret = turret;
        this.gait = gait;
        this.animator = ((AnimatedUnit) turret).getAnimator();
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    /** 고정으로 바꿨어도 제자리에 돌아갈 때까지는 걷습니다. */
    @Override
    public boolean canUse() {
        if (CarryMode.isOn(this.turret)) return true;
        Vec3 home = CarryMode.home(this.turret);
        return home != null && this.turret.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) > 0.0D
                && flat(home) > AT_POST;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        CarryMode.setWalking(this.turret, true);
        this.last = this.turret.position();
        this.think = 0;
    }

    @Override
    public void stop() {
        halt();
        CarryMode.setWalking(this.turret, false);
    }

    private void halt() {
        this.pace = 0.0D;
        this.charging = false;
        this.parking = null;
        this.turret.getNavigation().stop();
    }

    private double flat(Vec3 to) {
        return Math.hypot(to.x - this.turret.getX(), to.z - this.turret.getZ());
    }

    @Override
    public void tick() {
        this.moved = this.turret.position().distanceToSqr(this.last) > 1.0E-4D;
        this.last = this.turret.position();
        if (this.strikeCooldown > 0) this.strikeCooldown--;
        if (this.chargeCooldown > 0) this.chargeCooldown--;

        boolean winding = this.animator.isWindingUp();
        if (winding && !this.wasWinding) this.rooted = !this.moved;
        this.wasWinding = winding;

        this.strike();
        if (winding && this.rooted) {
            halt();
            return;
        }
        if (--this.think <= 0) {
            this.think = THINK_TICKS;
            this.decide();
        }
        if (this.charging) this.ram();
        if (this.parking != null) {
            this.turret.getMoveControl().setWantedPosition(this.parking.x, this.parking.y, this.parking.z, CarryMotion.modifier(this.gait.walk.speed()));
        } else if (this.turret.getNavigation().isDone()) {
            this.pace = 0.0D;
            this.charging = false;
        } else {
            // 걸으며 쏘는 동안에는 그 동작의 걸음에 맞춥니다
            this.turret.getNavigation().setSpeedModifier(CarryMotion.modifier(winding ? this.shootingPace() : this.pace));
        }
    }

    private double shootingPace() {
        for (var entry : this.gait.forward.entrySet()) {
            UnitAction standing = action(entry.getKey());
            if (standing != null && this.animator.isWindingUp(standing)) return entry.getValue().speed();
        }
        return Math.min(this.pace, this.gait.walk.speed());
    }

    @Nullable
    private UnitAction action(String name) {
        for (UnitAction action : ((AnimatedUnit) this.turret).animationSet().actions()) if (action.animation().equals(name)) return action;
        return null;
    }

    // ───────────────────── 어디로 갈지 ─────────────────────

    private void decide() {
        Vec3 post = CarryMode.post(this.turret);
        double range = CarryMode.isOn(this.turret) ? CarryMode.range(this.turret) : 0.0D;
        LivingEntity foe = range > 0.0D ? this.foe(post, range) : null;

        boolean busy = switch (this.gait.role) {
            case RANGED -> foe != null && this.keepDistance(foe, post, range);
            case TANK, FIGHTER -> foe != null && this.closeIn(foe);
            case HEALER -> range > 0.0D && (this.tend(post, range) || foe != null && this.backOff(foe, post, range));
            case WORKER -> foe != null && this.backOff(foe, post, range);
        };
        if (busy) {
            this.away = true;
            this.lost = 0;
            return;
        }
        this.goBack(post);
    }

    /** 지키는 범위 안의 적. 터렛이 이미 노리는 적이 있으면 그 적 */
    @Nullable
    private LivingEntity foe(Vec3 post, double range) {
        LivingEntity target = this.turret.getTarget();
        if (target != null && Foes.isEnemy(target) && target.position().distanceTo(post) <= range + this.gait.distance && this.gait.role == CarryRole.RANGED) return target;
        return Foes.around(this.turret.level(), post, range, 5.0D, true).stream()
                .min(Comparator.comparingDouble(this.turret::distanceToSqr)).orElse(null);
    }

    private boolean keepDistance(LivingEntity foe, Vec3 post, double range) {
        double distance = this.turret.distanceTo(foe);
        if (distance < TOO_CLOSE) return this.backOff(foe, post, range);
        boolean sees = this.turret.getSensing().hasLineOfSight(foe);
        if (distance > this.gait.distance + 1.5D || !sees) {
            this.go(foe.position(), distance > this.gait.distance + 4.0D ? this.gait.run.speed() : this.gait.walk.speed());
            return true;
        }
        // 알맞은 거리면 서서 쏩니다
        if (!this.animator.isWindingUp()) halt();
        return true;
    }

    /** 적의 반대쪽으로 물러납니다. 막혔거나 범위 밖이면 옆으로 돕니다. */
    private boolean backOff(LivingEntity foe, Vec3 post, double range) {
        double distance = this.turret.distanceTo(foe);
        if (distance > TOO_CLOSE + 1.5D) return false;
        Vec3 away = new Vec3(this.turret.getX() - foe.getX(), 0.0D, this.turret.getZ() - foe.getZ());
        away = away.lengthSqr() < 1.0E-4D ? new Vec3(1.0D, 0.0D, 0.0D) : away.normalize();
        for (int turn : new int[]{0, 40, -40, 80, -80, 120, -120}) {
            Vec3 to = this.turret.position().add(away.yRot((float) Math.toRadians(turn)).scale(6.0D));
            if (to.distanceTo(post) > range) continue;
            if (this.go(to, this.gait.run.speed())) return true;
        }
        return distance < TOO_CLOSE;
    }

    private boolean closeIn(LivingEntity foe) {
        double distance = this.turret.distanceTo(foe);
        this.turret.getLookControl().setLookAt(foe, 30.0F, 30.0F);
        if (distance <= this.gait.distance + foe.getBbWidth() * 0.5D) {
            halt();
            return true;
        }
        boolean charge = this.gait.charge != null && (this.charging || this.chargeCooldown == 0 && distance > 4.0D && distance < 12.0D);
        double speed = charge ? this.gait.charge.speed() : distance > 3.5D ? this.gait.run.speed() : this.gait.walk.speed();
        this.charging = this.go(foe.position(), speed) && charge;
        return true;
    }

    /** 다친 아군 곁으로 갑니다. */
    private boolean tend(Vec3 post, double range) {
        LivingEntity hurt = Foes.around(this.turret.level(), post, range, 5.0D, false).stream()
                .filter(ally -> ally != this.turret && ally.getHealth() < ally.getMaxHealth() * 0.9F)
                .min(Comparator.comparingDouble(ally -> ally.getHealth() / ally.getMaxHealth())).orElse(null);
        if (hurt == null) return false;
        double distance = this.turret.distanceTo(hurt);
        if (distance > 4.0D) this.go(hurt.position(), distance > 7.0D ? this.gait.run.speed() : this.gait.walk.speed());
        else if (!this.animator.isWindingUp()) halt();
        return true;
    }

    /** 할 일이 없으면 제자리로 돌아가 자세를 잡습니다. */
    private void goBack(Vec3 post) {
        double distance = this.flat(post);
        if (distance <= AT_POST && Math.abs(post.y - this.turret.getY()) < 2.0D) {
            this.lost = 0;
            if (this.pace > 0.0D) halt();
            if (this.away) {
                this.away = false;
                this.animator.playIfFree(this.gait.settle);
                this.strollCooldown = 100;
            } else if (this.gait.role == CarryRole.WORKER) {
                this.stroll(post);
            }
            return;
        }
        // 거닐러 나온 길이면 다 간 다음 둘러보고 돌아갑니다
        if (this.gait.role == CarryRole.WORKER && !this.away) {
            if (!this.turret.getNavigation().isDone()) return;
            this.away = true;
            this.animator.playIfFree(this.gait.scout);
            this.think = (int) (this.gait.scout.seconds() * 20.0D);
            return;
        }
        this.away = true;
        if (distance < 1.8D && Math.abs(post.y - this.turret.getY()) < 0.6D) {
            this.turret.getNavigation().stop();
            this.pace = this.gait.walk.speed();
            this.parking = post;
            this.lost += THINK_TICKS;
            if (this.lost > 80) { // 무언가 서 있어 못 들어가면 여기서 멈춥니다
                this.parking = null;
                this.lost = 80;
            }
            return;
        }
        this.go(post, distance > 5.0D ? this.gait.run.speed() : this.gait.walk.speed());
        this.lost += THINK_TICKS;
        if (this.moved && this.lost > THINK_TICKS * 2 && !this.turret.getNavigation().isStuck()) this.lost -= THINK_TICKS / 2;
        if (this.lost > LOST_TICKS) {
            this.lost = 0;
            this.turret.teleportTo(post.x, post.y, post.z);
            if (this.turret.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.POOF, post.x, post.y + 1.0D, post.z, 12, 0.3D, 0.5D, 0.3D, 0.02D);
        }
    }

    private void stroll(Vec3 post) {
        this.strollCooldown -= THINK_TICKS;
        if (this.strollCooldown > 0 || this.animator.isWindingUp()) return;
        this.strollCooldown = 200 + this.turret.getRandom().nextInt(200);
        Vec3 to = DefaultRandomPos.getPos(this.turret, 6, 2);
        if (to != null && to.distanceTo(post) < 7.0D) this.go(to, this.gait.walk.speed());
    }

    private boolean go(Vec3 to, double speed) {
        this.pace = speed;
        this.parking = null;
        return this.turret.getNavigation().moveTo(to.x, to.y, to.z, CarryMotion.modifier(speed));
    }

    // ───────────────────── 다가가 때리기 ─────────────────────

    private void strike() {
        UnitAction swing = this.gait.role == CarryRole.TANK ? CarryMotion.ADVANCE : this.gait.role == CarryRole.FIGHTER ? CarryMotion.SWING : null;
        if (swing == null) return;
        if (this.animator.released(swing)) {
            boolean tank = this.gait.role == CarryRole.TANK;
            this.hitFront(tank ? CombatConfig.CARRY_TANK_DAMAGE.get() : CombatConfig.CARRY_HAMMER_DAMAGE.get(), tank ? 0.35D : 0.7D, 0);
            this.turret.playSound(tank ? SoundEvents.SHIELD_BLOCK : SoundEvents.IRON_GOLEM_ATTACK, 1.0F, 0.8F);
            return;
        }
        if (this.strikeCooldown > 0 || this.animator.isWindingUp() || !CarryMode.isOn(this.turret)) return;
        if (this.turret instanceof TankerTurretEntity tanker && tanker.getIsTaunting()) return; // 도발 중에는 방패로 버팁니다
        if (this.front(REACH).isEmpty()) return;
        this.strikeCooldown = 45;
        this.animator.begin(swing, 1.0D);
    }

    /** 돌진하다 적에 닿으면 들이받습니다. */
    private void ram() {
        if (this.front(2.0D).isEmpty()) return;
        this.charging = false;
        this.chargeCooldown = 160;
        this.strikeCooldown = 25;
        this.animator.play(CarryMotion.RAM);
        this.hitFront(CombatConfig.CARRY_TANK_DAMAGE.get() * 1.5D, 0.9D, 25);
        this.turret.playSound(SoundEvents.ANVIL_LAND, 0.7F, 0.9F);
        this.pace = 0.0D;
        this.turret.getNavigation().stop();
        this.think = 14;
    }

    private List<LivingEntity> front(double reach) {
        Vec3 look = Vec3.directionFromRotation(0.0F, this.turret.yHeadRot);
        return Foes.around(this.turret.level(), this.turret.position(), reach, 3.0D, true).stream().filter(foe -> {
            Vec3 to = new Vec3(foe.getX() - this.turret.getX(), 0.0D, foe.getZ() - this.turret.getZ());
            return to.lengthSqr() < 0.5D || to.normalize().dot(look) > 0.2D;
        }).toList();
    }

    private void hitFront(double damage, double push, int stunTicks) {
        for (LivingEntity foe : this.front(REACH)) {
            foe.hurt(this.turret.damageSources().mobAttack(this.turret), (float) damage);
            if (Foes.isBoss(foe)) continue;
            foe.knockback(push, this.turret.getX() - foe.getX(), this.turret.getZ() - foe.getZ());
            if (stunTicks > 0) foe.addEffect(new MobEffectInstance(ModEffects.STUN.get(), stunTicks));
        }
    }
}
