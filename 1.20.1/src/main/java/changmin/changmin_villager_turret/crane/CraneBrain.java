package changmin.changmin_villager_turret.crane;

import changmin.changmin_villager_turret.api.Ultimate;
import net.minecraft.tags.DamageTypeTags;
import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 구름학이 무엇을 할지 정합니다. 서버에서만 움직입니다. */
final class CraneBrain {

    private static final double RUN_SPEED = 5.6D;
    /** 이보다 가까우면(적의 몸 끝까지) 찌릅니다. */
    private static final double THRUST_REACH = 3.4D;
    /** 검끝이 꿰뚫는 길이와 너비 */
    private static final double LANCE_LENGTH = 4.2D;
    private static final double LANCE_WIDTH = 0.9D;
    /** 이보다 먼 곳에서 온 공격은 막지 않고 피합니다. */
    private static final double MELEE = 4.5D;
    private static final double FALL_RADIUS = 3.4D;
    private static final double FALL_REACH = 9.0D;
    private static final int FEATHERS = 3;
    private static final int FEATHER_TICKS = 160;
    /** 약점 하나를 찌르고 다음 약점으로 떠나는 틱 */
    private static final int PIERCE_TICKS = 10;

    /** 적 하나에게 남긴 것 */
    private static final class Mark {
        int feathers;
        int left;
        /** 깃털 셋이 모인 뒤 터질 때까지 남은 틱 */
        int fuse;
        int stunned;
    }

    private final CloudCraneEntity hero;

    @Nullable
    private CraneMove move;
    private int moveTick;
    private int restTicks;

    private int thrustIn;
    private int dashIn = 30;
    private int riposteIn = 20;
    private int fallIn = 60;
    private int evadeIn = 20;
    private int vitalIn = 100;

    @Nullable
    private LivingEntity prey;
    private final Map<LivingEntity, Mark> marks = new LinkedHashMap<>();
    private final Set<LivingEntity> pierced = new HashSet<>();

    @Nullable
    private LivingEntity boss;
    private float vitalYaw;
    private int vitalsLeft;

    @Nullable
    private Vec3 bloom;
    private int bloomLeft;

    CraneBrain(CloudCraneEntity hero) {
        this.hero = hero;
    }

    Ultimate ultimate() { return new Ultimate(this.vitalIn, CraneConfig.VITAL_COOLDOWN.get() * 20, CraneConfig.VITAL_LEVEL.get(), "cloud_crane"); }

    boolean isFree() { return this.move == null; }

    boolean isUntouchable() {
        if (this.move == null) return false;
        return switch (this.move) {
            case EVADE -> this.moveTick >= 1 && this.moveTick <= CraneMove.tick(1.45D);
            case FALL -> this.moveTick >= this.move.firstBeat() && this.moveTick <= CraneMove.tick(1.0D);
            case MARK, PIERCE1, PIERCE2 -> true;
            default -> false;
        };
    }

    /** 다른 일을 멈추고 막거나 피할 수 있는지 */
    private boolean canReact() {
        return this.move == null || this.move == CraneMove.HURT || this.move.isThrust();
    }

    // ── 매 틱 ──

    void tick(ServerLevel level) {
        this.thrustIn--;
        this.dashIn--;
        this.riposteIn--;
        this.fallIn--;
        this.evadeIn--;
        this.vitalIn--;
        LivingEntity target = this.hero.getTarget();
        if (target != null && !target.isAlive()) target = null;
        if (target != null && !this.hero.isRunning() && this.hero.leap() == null) this.hero.getLookControl().setLookAt(target, 40.0F, 40.0F);
        tickMarks(level);
        tickBloom(level);
        if (this.evadeIn <= 0 && canReact() && this.hero.getTurretLevel() >= CraneConfig.EVADE_LEVEL.get() ) {
            Projectile shot = incoming(level);
            if (shot != null) evade(level, shot.position());
        }

        if (this.move != null) act(level, target);
        else if (this.hero.isRunning()) run(level, target);
        else if (--this.restTicks <= 0) choose(level, target);
        showMarks();
    }

    private void begin(CraneMove move) {
        this.move = move;
        this.moveTick = 0;
        this.hero.getAnimator().play(move.action);
        switch (move) {
            case FALL, MARK -> this.hero.cry();
            case EVADE, PIERCE1, PIERCE2, HURT, DEATH -> {}
            default -> this.hero.shout();
        }
    }

    private void act(ServerLevel level, @Nullable LivingEntity target) {
        int beat = this.move.beat(++this.moveTick);
        if (beat >= 0) release(level, beat);
        switch (this.move) {
            case THRUST1, THRUST2 -> {
                if (this.moveTick < this.move.ticks() - 3) return;
                LivingEntity next = this.prey != null && this.prey.isAlive() ? this.prey : target;
                if (next != null && reaches(next)) thrust(level, next, this.move == CraneMove.THRUST1 ? CraneMove.THRUST2 : CraneMove.THRUST3);
                else finish();
            }
            case DASH -> {
                pierceAlong(level);
                finish();
            }
            case MARK -> {
                slow(this.boss);
                if (this.moveTick >= this.move.ticks() - 2) nextVital(level);
            }
            case PIERCE1, PIERCE2 -> {
                slow(this.boss);
                if (this.moveTick >= PIERCE_TICKS) nextVital(level);
            }
            default -> finish();
        }
    }

    private void finish() {
        if (this.moveTick < this.move.ticks()) return;
        if (this.move == CraneMove.THRUST3) this.thrustIn = CraneConfig.THRUST_TICKS.get();
        this.move = null;
        this.restTicks = 2;
    }

    private void release(ServerLevel level, int beat) {
        switch (this.move) {
            case THRUST1, THRUST2, THRUST3 -> stab(level, this.hero.thrustDamage() * (this.move == CraneMove.THRUST3 ? 1.5D : 1.0D), this.move == CraneMove.THRUST3 ? 0.35D : 0.1D);
            case DASH -> {
                sound(HeroSounds.CRANE_DASH.get(), 1.0F, 1.0F);
            }
            case RIPOSTE -> {
                if (beat == 1) riposte(level);
            }
            case FALL -> {
                if (beat == 0) sound(SoundEvents.PHANTOM_FLAP, 1.4F, 0.9F);
                else land(level);
            }
            case EVADE -> sound(beat == 3 ? SoundEvents.PLAYER_SMALL_FALL : SoundEvents.WOOL_STEP, 1.0F, 1.2F + beat * 0.15F);
            case MARK -> reveal(level);
            case PIERCE1, PIERCE2 -> pierceVital(level);
            case FINISH -> { if (this.vitalsLeft < 4) open(level); }
            default -> {}
        }
    }

    // ── 고르기 ──

    private void choose(ServerLevel level, @Nullable LivingEntity target) {
        double away = away();
        if (target == null) {
            if (this.hero.heroPost().wander(level, 1)) startRunning(this.hero.heroPost().spot());
            return;
        }
        if (useSkill(level, target)) return;
        if (reaches(target)) {
            if (this.thrustIn <= 0) thrust(level, target, CraneMove.THRUST1);
        } else if (canChase(target)) startRunning(target.position());
        else if (away > 1.2D) startRunning(this.hero.post());
    }

    private boolean useSkill(ServerLevel level, LivingEntity target) {
        int turretLevel = this.hero.getTurretLevel();
        if (this.vitalIn <= 0 && turretLevel >= CraneConfig.VITAL_LEVEL.get()) {
            for (LivingEntity foe : foes(level, this.hero.position(), this.hero.range())) {
                if (!Foes.isBoss(foe) || !this.hero.getSensing().hasLineOfSight(foe)) continue;
                markBoss(level, foe);
                return true;
            }
        }
        if (this.fallIn <= 0 && turretLevel >= CraneConfig.FALL_LEVEL.get() && fall(level)) return true;
        if (this.dashIn <= 0) {
            if (dash(level, target)) return true;
            this.dashIn = 6;
        }
        return false;
    }

    private double away() {
        return this.hero.post().subtract(this.hero.position()).horizontalDistance();
    }

    private boolean reaches(LivingEntity foe) {
        return gap(foe) < THRUST_REACH && Math.abs(foe.getY() - this.hero.getY()) < 2.5D && this.hero.getSensing().hasLineOfSight(foe);
    }

    private double gap(LivingEntity foe) {
        return foe.position().subtract(this.hero.position()).horizontalDistance() - foe.getBbWidth() * 0.5D;
    }

    private boolean canChase(LivingEntity foe) {
        return foe.position().subtract(this.hero.post()).horizontalDistance() < leash() + 2.0D;
    }

    // ── 부리 찌르기 ──

    /** 한 걸음 다가서며 찌릅니다. */
    private void thrust(ServerLevel level, LivingEntity foe, CraneMove move) {
        this.prey = foe;
        Vec3 here = this.hero.position(), way = flat(foe.position().subtract(here));
        double step = Math.min(2.0D, gap(foe) - 1.5D);
        Vec3 to = step > 0.2D ? stand(level, here.add(way.scale(step)), here.add(0.0D, 1.0D, 0.0D)) : here;
        begin(move);
        this.hero.leap(new CraneLeap(CraneLeap.Kind.STEP, here, to == null ? here : to, foe.position(), 1.0F, move.firstBeat(), CraneLeap.yaw(way), level.getGameTime()));
    }

    /** 앞으로 곧게 꿰뚫습니다. 꿰인 적마다 깃털이 하나씩 꽂힙니다. */
    private void stab(ServerLevel level, double damage, double push) {
        level.broadcastEntityEvent(this.hero, this.move == CraneMove.THRUST1 ? CloudCraneEntity.EVENT_THRUST : this.move == CraneMove.THRUST2 ? CloudCraneEntity.EVENT_THRUST_UP : CloudCraneEntity.EVENT_THRUST_DEEP);
        for (LivingEntity foe : inLine(level)) {
            strike(foe, damage, push);
            addFeathers(foe, 1);
        }
        sound(HeroSounds.CRANE_THRUST.get(), 0.9F, 1.0F);
    }

    private List<LivingEntity> inLine(ServerLevel level) {
        Vec3 here = this.hero.position(), way = this.prey != null && this.prey.isAlive() ? flat(this.prey.position().subtract(here)) : flat(this.hero.getForward());
        List<LivingEntity> hit = foes(level, here, LANCE_LENGTH + 1.0D);
        hit.removeIf(foe -> {
            Vec3 to = foe.position().subtract(here);
            double ahead = to.x * way.x + to.z * way.z, half = foe.getBbWidth() * 0.5D;
            return ahead < -half || ahead - half > LANCE_LENGTH || Math.abs(to.x * way.z - to.z * way.x) - half > LANCE_WIDTH;
        });
        return hit;
    }

    // ── 깃털 셋 ──

    private void addFeathers(LivingEntity foe, int count) {
        if (!foe.isAlive()) return;
        Mark mark = this.marks.computeIfAbsent(foe, key -> new Mark());
        if (mark.fuse > 0) return;
        mark.feathers = Math.min(FEATHERS, mark.feathers + count);
        mark.left = FEATHER_TICKS;
        if (mark.feathers == FEATHERS) mark.fuse = 4;
    }

    private void tickMarks(ServerLevel level) {
        List<LivingEntity> ripe = new ArrayList<>();
        for (Iterator<Map.Entry<LivingEntity, Mark>> each = this.marks.entrySet().iterator(); each.hasNext(); ) {
            Map.Entry<LivingEntity, Mark> entry = each.next();
            LivingEntity foe = entry.getKey();
            Mark mark = entry.getValue();
            if (!foe.isAlive()) {
                each.remove();
                continue;
            }
            if (mark.stunned > 0) {
                mark.stunned--;
                stun(foe);
            }
            if (mark.fuse > 0 && --mark.fuse == 0) ripe.add(foe);
            if (--mark.left <= 0) mark.feathers = 0;
            if (mark.feathers == 0 && mark.stunned == 0) each.remove();
        }
        for (LivingEntity foe : ripe) {
            pluck(level, foe, 1.0D);
            this.dashIn = 0;
            level.broadcastEntityEvent(this.hero, CloudCraneEntity.EVENT_RESET);
            sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 1.5F);
        }
    }

    /** 꽂혀 있던 깃털이 터집니다. */
    private void pluck(ServerLevel level, LivingEntity foe, double share) {
        Mark mark = this.marks.get(foe);
        if (mark == null || mark.feathers == 0) return;
        mark.feathers = 0;
        mark.fuse = 0;
        Vec3 at = chest(foe);
        CraneFeather.burst(level, at, 16, 0.3D);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 6, 0.1D, 0.1D, 0.1D, 0.12D);
        Foes.hurt(foe, this.hero, this.hero, this.hero.featherDamage() * share);
        foe.playSound(HeroSounds.CRANE_FEATHER.get(), 0.9F, 1.0F);
    }

    private static void stun(LivingEntity foe) {
        if (Foes.isBoss(foe)) {
            slow(foe);
            return;
        }
        Foes.hold(foe);
        Vec3 speed = foe.getDeltaMovement();
        foe.setDeltaMovement(speed.x * 0.5D, Math.min(0.0D, speed.y), speed.z * 0.5D);
    }

    private static void slow(@Nullable LivingEntity foe) {
        if (foe != null && foe.isAlive()) foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 3, false, false));
    }

    /** 깃털과 기절한 적을 화면에 알립니다. */
    private void showMarks() {
        CompoundTag tag = new CompoundTag();
        if (!this.marks.isEmpty()) {
            tag.putIntArray("q", this.marks.entrySet().stream().filter(entry -> entry.getValue().feathers > 0).flatMapToInt(entry -> java.util.stream.IntStream.of(entry.getKey().getId(), entry.getValue().feathers)).toArray());
            tag.putIntArray("s", this.marks.entrySet().stream().filter(entry -> entry.getValue().stunned > 0).mapToInt(entry -> entry.getKey().getId()).toArray());
        }
        this.hero.showFeathers(tag);
    }

    // ── 구름 딛기 ──

    /** 적을 한 줄로 꿰뚫고 지나갑니다. 설 자리가 없으면 덜 나아갑니다. */
    private boolean dash(ServerLevel level, LivingEntity foe) {
        double reach = CraneConfig.DASH_REACH.get();
        if (gap(foe) > reach - 1.0D || !canChase(foe) || !this.hero.getSensing().hasLineOfSight(foe)) return false;
        Vec3 here = this.hero.position(), way = flat(foe.position().subtract(here));
        double least = gap(foe) + foe.getBbWidth() + 0.8D;
        for (double far = reach; far >= least; far -= 0.75D) {
            Vec3 to = stand(level, here.add(way.scale(far)), here.add(0.0D, 1.0D, 0.0D));
            if (to == null || to.subtract(this.hero.post()).horizontalDistance() > leash() + reach) continue;
            this.dashIn = CraneConfig.DASH_COOLDOWN.get() * 20;
            this.pierced.clear();
            begin(CraneMove.DASH);
            this.hero.leap(new CraneLeap(CraneLeap.Kind.DASH, here, to, foe.position(), CraneMove.tick(0.18D), CraneMove.tick(0.47D), CraneLeap.yaw(way), level.getGameTime()));
            return true;
        }
        return false;
    }

    /** 이번 틱에 지나온 자리의 적을 벱니다. */
    private void pierceAlong(ServerLevel level) {
        CraneLeap leap = this.hero.leap();
        if (leap == null || leap.kind() != CraneLeap.Kind.DASH || this.moveTick < leap.start() || this.moveTick > leap.end() + 1.0F) return;
        for (LivingEntity foe : foes(level, leap.at(this.moveTick), 1.6D)) {
            if (!this.pierced.add(foe)) continue;
            strike(foe, this.hero.dashDamage(), 0.0D);
            addFeathers(foe, 1);
            Vec3 at = chest(foe);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 8, 0.2D, 0.3D, 0.2D, 0.4D);
            sound(HeroSounds.CRANE_THRUST.get(), 0.7F, 1.15F);
        }
    }

    // ── 막기와 피하기 ──

    /** 지금 맞을 공격을 받아넘겼으면 true */
    boolean turnAside(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(source.getEntity() instanceof LivingEntity foe) || !Foes.isEnemy(foe)) return false;
        ServerLevel level = (ServerLevel) this.hero.level();
        if (this.move == CraneMove.RIPOSTE && this.moveTick <= CraneMove.tick(0.55D)) {
            clash(level, foe);
            return true;
        }
        if (!canReact()) return false;
        int turretLevel = this.hero.getTurretLevel();
        if (source.getDirectEntity() != foe || gap(foe) > MELEE) return this.evadeIn <= 0 && turretLevel >= CraneConfig.EVADE_LEVEL.get() && evade(level, foe.position());
        if (this.riposteIn > 0 || turretLevel < CraneConfig.RIPOSTE_LEVEL.get()) return false;
        this.riposteIn = CraneConfig.RIPOSTE_COOLDOWN.get() * 20;
        halt();
        this.prey = foe;
        begin(CraneMove.RIPOSTE);
        Vec3 here = this.hero.position();
        this.hero.leap(new CraneLeap(CraneLeap.Kind.STEP, here, here, foe.position(), 1.0F, CraneMove.tick(0.62D), CraneLeap.yaw(foe.position().subtract(here)), level.getGameTime()));
        level.broadcastEntityEvent(this.hero, CloudCraneEntity.EVENT_GUARD);
        clash(level, foe);
        return true;
    }

    private void halt() {
        this.hero.getNavigation().stop();
        this.hero.setRunning(false);
    }

    private void clash(ServerLevel level, LivingEntity foe) {
        Vec3 here = this.hero.position(), at = here.add(flat(foe.position().subtract(here)).scale(0.9D)).add(0.0D, 1.5D, 0.0D);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.1D, 0.2D, 0.1D, 0.5D);
        level.broadcastEntityEvent(this.hero, CloudCraneEntity.EVENT_CLASH);
        sound(HeroSounds.CRANE_GUARD.get(), 1.0F, 1.0F);
    }

    /** 되찌릅니다. 공격했던 적은 기절하고 깃털 셋이 한꺼번에 꽂힙니다. */
    private void riposte(ServerLevel level) {
        level.broadcastEntityEvent(this.hero, CloudCraneEntity.EVENT_THRUST_DEEP);
        for (LivingEntity foe : inLine(level)) {
            strike(foe, this.hero.riposteDamage(), 0.0D);
            addFeathers(foe, foe == this.prey ? FEATHERS : 1);
            if (foe == this.prey && foe.isAlive()) this.marks.computeIfAbsent(foe, key -> new Mark()).stunned = (int) Math.round(CraneConfig.RIPOSTE_STUN.get() * 20.0D);
        }
        sound(HeroSounds.CRANE_RIPOSTE.get(), 1.2F, 1.0F);
    }

    /** 곧 몸에 닿을 적의 화살이나 구슬 */
    @Nullable
    private Projectile incoming(ServerLevel level) {
        AABB body = this.hero.getBoundingBox();
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, body.inflate(8.0D), shot -> Foes.isEnemy(shot.getOwner()))) {
            Vec3 speed = shot.getDeltaMovement();
            if (speed.lengthSqr() > 0.04D && body.inflate(0.5D).clip(shot.position(), shot.position().add(speed.scale(7.0D))).isPresent()) return shot;
        }
        return null;
    }

    /** 구름을 계단처럼 밟고 올라가 공격을 발밑으로 흘려보냅니다. */
    private boolean evade(ServerLevel level, Vec3 from) {
        Vec3 here = this.hero.position();
        if (!level.noCollision(this.hero, this.hero.getBoundingBox().expandTowards(0.0D, 1.0D, 0.0D))) return false;
        this.evadeIn = this.hero.evadeTicks();
        halt();
        begin(CraneMove.EVADE);
        this.hero.leap(new CraneLeap(CraneLeap.Kind.EVADE, here, here, from, 1.0F, CraneMove.tick(1.62D), CraneLeap.yaw(from.subtract(here)), level.getGameTime()));
        sound(HeroSounds.CRANE_EVADE.get(), 1.0F, 1.0F);
        return true;
    }

    // ── 학 내림 ──

    /** 적이 셋 이상 모였거나 깃털이 넉넉히 꽂힌 곳으로 내리꽂습니다. */
    private boolean fall(ServerLevel level) {
        Vec3 here = this.hero.position(), best = null;
        double most = 2.5D;
        List<LivingEntity> near = foes(level, here, FALL_REACH);
        near.removeIf(foe -> !canChase(foe) || !this.hero.getSensing().hasLineOfSight(foe));
        for (LivingEntity foe : near) {
            List<LivingEntity> close = near.stream().filter(other -> other.distanceToSqr(foe) < FALL_RADIUS * FALL_RADIUS).toList();
            double score = close.stream().mapToDouble(other -> 1.0D + (Foes.isBoss(other) ? 2.0D : 0.0D) + (this.marks.containsKey(other) ? 0.5D * this.marks.get(other).feathers : 0.0D)).sum();
            if (score <= most) continue;
            Vec3 middle = close.stream().map(LivingEntity::position).reduce(Vec3.ZERO, Vec3::add).scale(1.0D / close.size());
            Vec3 to = stand(level, middle, here.add(0.0D, 2.0D, 0.0D));
            if (to == null) to = stand(level, foe.position().add(flat(here.subtract(foe.position())).scale(foe.getBbWidth() * 0.5D + 0.6D)), here.add(0.0D, 2.0D, 0.0D));
            if (to == null) continue;
            most = score;
            best = to;
        }
        if (best == null || !level.noCollision(this.hero, this.hero.getBoundingBox().expandTowards(0.0D, 2.0D, 0.0D))) return false;
        this.fallIn = CraneConfig.FALL_COOLDOWN.get() * 20;
        begin(CraneMove.FALL);
        Vec3 way = best.subtract(here);
        this.hero.leap(new CraneLeap(CraneLeap.Kind.FALL, here, best, best, CraneMove.tick(0.2D), CraneMove.tick(0.86D),
                way.horizontalDistance() < 0.3D ? this.hero.yBodyRot : CraneLeap.yaw(way), level.getGameTime()));
        return true;
    }

    private void land(ServerLevel level) {
        for (LivingEntity foe : foes(level, this.hero.position(), FALL_RADIUS)) {
            Mark mark = this.marks.get(foe);
            if (mark != null) pluck(level, foe, mark.feathers * 0.5D);
            strike(foe, this.hero.fallDamage(), 0.6D);
        }
        sound(HeroSounds.CRANE_FALL.get(), 1.8F, 1.0F);
    }

    // ── 네 방향 약점 ──

    private void markBoss(ServerLevel level, LivingEntity boss) {
        this.vitalIn = CraneConfig.VITAL_COOLDOWN.get() * 20;
        this.boss = boss;
        this.prey = boss;
        this.vitalsLeft = 4;
        Vec3 here = this.hero.position(), out = here.subtract(boss.position());
        this.vitalYaw = out.horizontalDistance() < 0.1D ? 0.0F : (float) Math.atan2(out.z, out.x);
        begin(CraneMove.MARK);
        this.hero.leap(new CraneLeap(CraneLeap.Kind.STEP, here, here, boss.position(), 1.0F, 8.0F, CraneLeap.yaw(out.scale(-1.0D)), level.getGameTime()));
        sound(HeroSounds.CRANE_VITAL.get(), 1.5F, 1.0F);
    }

    private void reveal(ServerLevel level) {
        if (this.boss == null) return;
        CompoundTag tag = new CompoundTag();
        tag.putInt("boss", this.boss.getId());
        tag.putFloat("yaw", this.vitalYaw);
        tag.putInt("done", 4 - this.vitalsLeft);
        tag.putLong("t", level.getGameTime());
        this.hero.showVitals(tag);
    }

    /** 다음 약점의 자리로 돌아 들어갑니다. 넷을 다 찔렀거나 보스가 쓰러졌으면 등을 돌리고 멈춥니다. */
    private void nextVital(ServerLevel level) {
        if (this.vitalsLeft == 0 || this.boss == null || !this.boss.isAlive()) {
            Vec3 here = this.hero.position(), out = this.boss == null ? flat(this.hero.getForward()) : flat(here.subtract(this.boss.position()));
            Vec3 to = null;
            for (double far : new double[]{2.4D, 1.4D, 0.5D}) if (to == null) to = stand(level, here.add(out.scale(far)), here.add(0.0D, 1.0D, 0.0D));
            if (to == null) to = Foes.ground(level, here, this.hero);
            begin(CraneMove.FINISH);
            this.hero.leap(new CraneLeap(CraneLeap.Kind.FINISH, here, to, to, 0.0F, 7.0F, CraneLeap.yaw(out), level.getGameTime()));
            this.hero.showVitals(new CompoundTag());
            return;
        }
        int index = 4 - this.vitalsLeft;
        Vec3 here = this.hero.position(), middle = this.boss.position(), to = beside(level, index);
        begin(index % 2 == 0 ? CraneMove.PIERCE1 : CraneMove.PIERCE2);
        this.hero.leap(new CraneLeap(CraneLeap.Kind.ORBIT, here, to == null ? here : to, middle, 0.0F, this.move.firstBeat(), CraneLeap.yaw(middle.subtract(here)), level.getGameTime()));
        sound(HeroSounds.CRANE_DASH.get(), 0.6F, 1.05F + index * 0.05F);
    }

    /** index번째 약점 앞의 설 자리. 땅이 없으면 보스의 발 높이에서 구름을 밟고 섭니다. */
    @Nullable
    private Vec3 beside(ServerLevel level, int index) {
        double angle = this.vitalYaw + index * Math.PI * 0.5D, body = this.boss.getBbWidth() * 0.5D;
        Vec3 way = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle)), middle = this.boss.position();
        for (double far : new double[]{2.3D, 1.7D, 1.2D}) {
            Vec3 at = stand(level, middle.add(way.scale(body + far)), middle.add(0.0D, 1.0D, 0.0D));
            if (at != null) return at;
        }
        Vec3 at = middle.add(way.scale(body + 1.7D));
        return level.noCollision(this.hero, this.hero.getType().getDimensions().makeBoundingBox(at.x, at.y + 0.01D, at.z)) ? at : null;
    }

    private void pierceVital(ServerLevel level) {
        this.vitalsLeft--;
        if (this.boss == null || !this.boss.isAlive()) return;
        Vec3 at = chest(this.boss);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 18, 0.3D, 0.5D, 0.3D, 0.6D);
        CraneFeather.burst(level, at, 10, 0.3D);
        strike(this.boss, this.hero.vitalDamage(), 0.0D);
        reveal(level);
        sound(HeroSounds.CRANE_PIERCE.get(), 1.2F, 1.0F + (4 - this.vitalsLeft) * 0.06F);
    }

    // ── 회복하는 꽃 ──

    /** 보스가 있던 자리에 피웁니다. 어느 쪽에 선 아군도 닿게 하려는 것입니다. */
    private void open(ServerLevel level) {
        this.bloom = Foes.ground(level, (this.boss == null ? this.hero.position() : this.boss.position()).add(0.0D, 0.3D, 0.0D), this.hero);
        this.bloomLeft = CraneConfig.BLOOM_SECONDS.get() * 20;
        CompoundTag tag = new CompoundTag();
        CraneLeap.put(tag, "", this.bloom);
        tag.putInt("n", this.bloomLeft);
        tag.putLong("t", level.getGameTime());
        this.hero.showBloom(tag);
        CraneFeather.burst(level, this.bloom.add(0.0D, 0.6D, 0.0D), 40, 0.4D);
        sound(HeroSounds.CRANE_BLOOM.get(), 1.8F, 1.0F);
    }

    private void tickBloom(ServerLevel level) {
        if (this.bloom == null) return;
        if (this.bloomLeft-- <= 0) {
            this.bloom = null;
            this.hero.showBloom(new CompoundTag());
            return;
        }
        if (this.bloomLeft % 10 != 0) return;
        double share = this.hero.bloomHeal() / (CraneConfig.BLOOM_SECONDS.get() * 2.0D);
        Set<LivingEntity> allies = new HashSet<>(Foes.around(level, this.bloom, CraneConfig.BLOOM_RADIUS.get(), 5.0D, false));
        allies.add(this.hero);
        for (LivingEntity ally : allies) {
            if (ally.getHealth() >= ally.getMaxHealth()) continue;
            ally.heal((float) (ally.getMaxHealth() * share));
            level.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + ally.getBbHeight() + 0.3D, ally.getZ(), 1, 0.25D, 0.1D, 0.25D, 0.0D);
        }
    }

    /** 쓰러졌습니다. */
    void stop() {
        this.marks.clear();
        this.hero.showFeathers(new CompoundTag());
        this.hero.showVitals(new CompoundTag());
        this.hero.showBloom(new CompoundTag());
    }

    // ── 뛰어가기 ──

    private void startRunning(Vec3 to) {
        if (!this.hero.getNavigation().moveTo(to.x, to.y, to.z, modifier(RUN_SPEED * this.hero.heroPost().pace()))) {
            this.restTicks = 10;
            return;
        }
        this.hero.setRunning(true);
        this.moveTick = 0;
    }

    /** 닿을 적이 있으면 쫓아가고, 없으면 제자리로 돌아갑니다. */
    private void run(ServerLevel level, @Nullable LivingEntity target) {
        this.moveTick++;
        boolean chasing = target != null && canChase(target);
        if (chasing && (reaches(target) && gap(target) < THRUST_REACH - 0.6D || useSkill(level, target))) {
            halt();
            this.restTicks = 0;
            return;
        }
        double left = this.hero.heroPost().left();
        Vec3 goal = chasing ? target.position() : this.hero.heroPost().spot();
        boolean there = !chasing && left < 0.7D;
        // 한두 걸음 거리는 길찾기가 이미 다 온 것으로 치므로 곧장 걸어갑니다
        if (!chasing && !there && left < 2.0D && this.moveTick < 60) {
            this.hero.getNavigation().stop();
            this.hero.getMoveControl().setWantedPosition(goal.x, goal.y, goal.z, modifier(RUN_SPEED * this.hero.heroPost().pace()));
            return;
        }
        if (!there && this.moveTick < 200 && (this.moveTick % 8 != 0 || this.hero.getNavigation().moveTo(goal.x, goal.y, goal.z, modifier(RUN_SPEED * this.hero.heroPost().pace())))
                && !(this.hero.getNavigation().isDone() && this.moveTick % 8 > 2)) return;
        halt();
        this.restTicks = there ? 2 : 10;
    }

    // ── 보조 ──

    /** 그 자리의 땅에 설 수 있으면 그 땅 */
    @Nullable
    private Vec3 stand(ServerLevel level, Vec3 want, Vec3 seenFrom) {
        Vec3 at = Foes.ground(level, want.add(0.0D, 0.6D, 0.0D), this.hero);
        if (Math.abs(at.y - this.hero.getY()) > 4.0D) return null;
        AABB body = this.hero.getType().getDimensions().makeBoundingBox(at.x, at.y + 0.01D, at.z);
        if (!level.noCollision(this.hero, body) || level.noCollision(this.hero, body.move(0.0D, -0.6D, 0.0D)) || level.containsAnyLiquid(body)) return null;
        return level.clip(new ClipContext(seenFrom, at.add(0.0D, 1.0D, 0.0D), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.hero)).getType() == HitResult.Type.MISS ? at : null;
    }

    private void strike(LivingEntity foe, double damage, double push) {
        if (!Foes.isEnemy(foe)) return;
        Foes.hurt(foe, this.hero, this.hero, damage);
        if (push > 0.0D && !Foes.isBoss(foe)) Foes.fling(foe, this.hero.position(), push, push * 0.4D);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.hero.playSound(sound, volume, pitch);
    }

    private static Vec3 chest(LivingEntity foe) {
        return foe.position().add(0.0D, foe.getBbHeight() * 0.65D, 0.0D);
    }

    private static Vec3 flat(Vec3 way) {
        Vec3 level = way.multiply(1.0D, 0.0D, 1.0D);
        return level.lengthSqr() < 1.0E-4D ? new Vec3(0.0D, 0.0D, 1.0D) : level.normalize();
    }

    /** 적과 싸우면서 제자리를 벗어나 있어도 되는 거리 */
    private double leash() { return this.hero.heroPost().leash(); }

    /** 이 속도(블록/초)로 움직이게 하는 길찾기 배율. 땅의 마찰을 거꾸로 푼 값입니다. */
    private static double modifier(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / 20.0D * (1.0D - 0.546D) / 0.98D);
    }

    private static List<LivingEntity> foes(ServerLevel level, Vec3 at, double radius) {
        return new ArrayList<>(Foes.around(level, at.add(0.0D, -3.0D, 0.0D), radius, 8.0D, true));
    }

    void save(CompoundTag tag) {
        tag.putInt("CraneVitalIn", Math.max(0, this.vitalIn));
    }

    void load(CompoundTag tag) {
        this.vitalIn = tag.getInt("CraneVitalIn");
    }
}
