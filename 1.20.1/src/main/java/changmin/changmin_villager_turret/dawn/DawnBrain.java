package changmin.changmin_villager_turret.dawn;

import changmin.changmin_villager_turret.api.Ultimate;
import net.minecraft.tags.DamageTypeTags;
import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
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
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** 여명이 무엇을 할지 정합니다. 서버에서만 움직입니다. */
final class DawnBrain {

    private static final double RUN_SPEED = 5.6D;
    /** 햇살이 나는 빠르기(블록/틱) */
    private static final double FLY = 1.25D;
    /** 빛의 바늘 길이 */
    private static final double NEEDLE = 4.4D;
    /** 장막이 서는 앞쪽 거리와 반쪽 너비 */
    static final double VEIL_AHEAD = 1.4D;
    private static final double VEIL_WIDE = 2.9D;
    private static final double VEIL_TALL = 3.4D;
    private static final int MOST_BLOCKED = 8;
    private static final double LEAP_REACH = 10.0D;
    private static final int LEAP_FOES = 8;

    /** 날아가는 중인 햇살. left틱 뒤에 맞습니다. */
    private static final class Flying {
        final DawnShow.Kind kind;
        final LivingEntity foe;
        int left;

        Flying(DawnShow.Kind kind, LivingEntity foe, int left) {
            this.kind = kind;
            this.foe = foe;
            this.left = left;
        }
    }

    private final DawnMageEntity hero;

    @Nullable
    private DawnMove move;
    private int moveTick;
    private int restTicks;

    private int throwIn;
    private int dialIn = 40;
    private int veilIn = 20;
    private int leapIn = 60;
    private int dayIn = 100;

    @Nullable
    private LivingEntity prey;
    private final List<Flying> flying = new ArrayList<>();
    /** 바늘에 이미 닿은 적 */
    private final Set<LivingEntity> swept = new HashSet<>();
    private final List<Vec3> blocked = new ArrayList<>();
    private Vec3 stage = Vec3.ZERO;
    private Vec3 stepTo = Vec3.ZERO;
    private Vec3 spot = Vec3.ZERO;
    private float yaw;

    DawnBrain(DawnMageEntity hero) {
        this.hero = hero;
    }

    Ultimate ultimate() { return new Ultimate(this.dayIn, DawnConfig.DAY_COOLDOWN.get() * 20, DawnConfig.DAY_LEVEL.get(), "dawn_mage"); }

    boolean isFree() { return this.move == null; }

    // ── 매 틱 ──

    void tick(ServerLevel level) {
        this.throwIn--;
        this.dialIn--;
        this.veilIn--;
        this.leapIn--;
        this.dayIn--;
        LivingEntity target = this.hero.getTarget();
        if (target != null && !target.isAlive()) target = null;
        if (target != null && !this.hero.isRunning() && (this.move == null || this.move.isThrow())) this.hero.getLookControl().setLookAt(target, 40.0F, 40.0F);
        fly(level);
        if (canVeil()) {
            Projectile shot = incoming(level);
            if (shot != null) veil(level, shot.position());
        }
        if (this.move != null) act(level, target);
        else if (this.hero.isRunning()) run(level, target);
        else if (--this.restTicks <= 0) choose(level, target);
    }

    private void begin(DawnMove move) {
        this.move = move;
        this.moveTick = 0;
        this.hero.getAnimator().play(move.action);
        switch (move) {
            case DAY -> this.hero.cry();
            case HURT, DEATH -> {}
            default -> this.hero.shout();
        }
    }

    /** 정해 둔 쪽을 보고 쓰는 기술을 시작하고 화면에 알립니다. */
    private void perform(ServerLevel level, DawnMove move, Vec3 way, Vec3 spot) {
        halt();
        begin(move);
        this.stage = this.hero.position();
        this.spot = spot;
        this.yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
        showSkill(level.getGameTime());
    }

    private void showSkill(long start) {
        CompoundTag tag = new CompoundTag();
        tag.putByte("k", (byte) this.move.ordinal());
        tag.putFloat("y", this.yaw);
        tag.putLong("t", start);
        DawnShow.put(tag, "a", this.stage);
        DawnShow.put(tag, "s", this.spot);
        this.hero.showSkill(tag);
    }

    private void act(ServerLevel level, @Nullable LivingEntity target) {
        int beat = this.move.beat(++this.moveTick);
        if (beat >= 0) release(level, beat);
        switch (this.move) {
            case THROW1, THROW2 -> {
                if (this.moveTick < this.move.ticks() - 3) return;
                // 던지는 사이에도 쓸 때가 된 기술이 있으면 그쪽이 먼저입니다
                if (target != null && useSkill(level, target)) return;
                LivingEntity next = aim(level, target);
                if (next != null) {
                    this.prey = next;
                    begin(this.move == DawnMove.THROW1 ? DawnMove.THROW2 : DawnMove.THROW3);
                } else finish();
            }
            case DIAL -> {
                sweep(level);
                finish();
            }
            case VEIL -> {
                if (isVeilUp()) absorb(level);
                finish();
            }
            case LEAP -> {
                double k = Mth.clamp((this.moveTick - DawnMove.tick(0.2D)) / 18.0D, 0.0D, 1.0D);
                if (k > 0.0D && this.moveTick <= DawnMove.tick(1.15D)) this.hero.setPos(this.stage.lerp(this.stepTo, k * k * (3.0D - 2.0D * k)));
                finish();
            }
            default -> finish();
        }
    }

    private void finish() {
        if (this.moveTick < this.move.ticks()) return;
        if (this.move.isThrow()) this.throwIn = DawnConfig.THROW_TICKS.get();
        this.move = null;
        this.restTicks = 2;
    }

    private void release(ServerLevel level, int beat) {
        switch (this.move) {
            case THROW1, THROW2, THROW3 -> cast(level);
            case DIAL -> {
                sound(HeroSounds.DAWN_DIAL.get(), 1.3F, 1.0F);
            }
            case VEIL -> {
                if (beat == 0) sound(HeroSounds.DAWN_VEIL.get(), 1.2F, 1.0F);
                else giveBack(level);
            }
            case LEAP -> {
                if (beat == 0) sound(SoundEvents.PHANTOM_FLAP, 1.0F, 1.4F);
                else if (beat == 1) pour(level);
                else sound(SoundEvents.PLAYER_SMALL_FALL, 1.0F, 1.0F);
            }
            case DAY -> {
                if (beat == 0) noon(level);
                else if (beat == 1) lower(level);
                else sunset(level);
            }
            default -> {}
        }
    }

    // ── 고르기 ──

    private void choose(ServerLevel level, @Nullable LivingEntity target) {
        double away = away();
        if (target != null && useSkill(level, target)) return;
        LivingEntity foe = aim(level, target);
        if (foe != null) {
            if (this.throwIn > 0) return;
            this.prey = foe;
            begin(DawnMove.THROW1);
        } else if (target != null && canChase(target)) startRunning(target.position());
        else if (target != null ? away > 1.2D : this.hero.heroPost().wander(level, 1)) startRunning(this.hero.heroPost().spot());
    }

    private boolean useSkill(ServerLevel level, LivingEntity target) {
        int turretLevel = this.hero.getTurretLevel();
        if (this.dayIn <= 0 && turretLevel >= DawnConfig.DAY_LEVEL.get() && day(level)) return true;
        if (this.dialIn <= 0 && dial(level)) return true;
        return this.leapIn <= 0 && turretLevel >= DawnConfig.LEAP_LEVEL.get() && leap(level);
    }

    /** 지금 던질 적. 노리던 적이 닿지 않으면 가장 가까운 적 */
    @Nullable
    private LivingEntity aim(ServerLevel level, @Nullable LivingEntity target) {
        if (target != null && canHit(target)) return target;
        return seen(level, this.hero.range()).stream().min(Comparator.comparingDouble(this.hero::distanceToSqr)).orElse(null);
    }

    private boolean canHit(LivingEntity foe) {
        return foe.isAlive() && this.hero.distanceToSqr(foe) <= Mth.square(this.hero.range()) && this.hero.getSensing().hasLineOfSight(foe);
    }

    private List<LivingEntity> seen(ServerLevel level, double radius) {
        List<LivingEntity> foes = foes(level, this.hero.position(), radius);
        foes.removeIf(foe -> !this.hero.getSensing().hasLineOfSight(foe));
        return foes;
    }

    private double away() {
        return this.hero.post().subtract(this.hero.position()).horizontalDistance();
    }

    private boolean canChase(LivingEntity foe) {
        return foe.position().subtract(this.hero.post()).horizontalDistance() < leash() + this.hero.range();
    }

    // ── 햇살 던지기 ──

    private void cast(ServerLevel level) {
        if (this.prey == null || !this.prey.isAlive()) this.prey = aim(level, this.hero.getTarget());
        if (this.prey == null) return;
        boolean big = this.move == DawnMove.THROW3;
        launch(level, big ? DawnShow.Kind.BIG : DawnShow.Kind.ORB, List.of(this.prey));
        sound(HeroSounds.DAWN_THROW.get(), big ? 1.0F : 0.8F, big ? 0.85F : 1.0F);
    }

    /** 햇살을 날려 보냅니다. 맞는 때는 여기서 셈하고, 화면은 같은 틱만큼 날아가는 모습을 그립니다. */
    private void launch(ServerLevel level, DawnShow.Kind kind, List<LivingEntity> foes) {
        int[] ids = new int[foes.size()], ticks = new int[foes.size()];
        for (int i = 0; i < ids.length; i++) {
            LivingEntity foe = foes.get(i);
            double pace = kind == DawnShow.Kind.BIG ? FLY * 0.8D : FLY;
            ids[i] = foe.getId();
            ticks[i] = Math.max(3, (int) Math.ceil(this.hero.distanceTo(foe) / pace)) + (foes.size() > 1 ? i % 4 : 0);
            this.flying.add(new Flying(kind, foe, ticks[i]));
        }
        CompoundTag tag = new CompoundTag();
        tag.putByte("k", (byte) kind.ordinal());
        tag.putIntArray("i", ids);
        tag.putIntArray("n", ticks);
        tag.putLong("t", level.getGameTime());
        this.hero.showThrow(tag);
    }

    private void fly(ServerLevel level) {
        List<Flying> landed = new ArrayList<>();
        for (Iterator<Flying> each = this.flying.iterator(); each.hasNext(); ) {
            Flying shot = each.next();
            if (--shot.left > 0) continue;
            each.remove();
            landed.add(shot);
        }
        for (Flying shot : landed) land(level, shot);
    }

    private void land(ServerLevel level, Flying shot) {
        LivingEntity foe = shot.foe;
        switch (shot.kind) {
            case ORB -> strike(foe, this.hero.throwDamage(), 0.08D);
            case BIG -> {
                for (LivingEntity near : foes(level, foe.position(), DawnConfig.BURST_RADIUS.get())) {
                    strike(near, this.hero.burstDamage(), 0.0D);
                    if (!Foes.isBoss(near)) Foes.fling(near, this.hero.position(), 0.3D, 0.18D);
                }
                foe.playSound(HeroSounds.DAWN_BURST.get(), 1.2F, 1.0F);
            }
            case MOON -> strike(foe, this.hero.leapDamage(), 0.35D);
            case SHARD -> strike(foe, this.hero.veilDamage(), 0.3D);
        }
        if (shot.kind != DawnShow.Kind.BIG) foe.playSound(HeroSounds.DAWN_HIT.get(), 0.9F, 1.0F);
    }

    // ── 해시계 ──

    /** 적이 둘 이상 다가왔거나 하나가 바싹 붙었을 때 씁니다. */
    private boolean dial(ServerLevel level) {
        List<LivingEntity> near = seen(level, NEEDLE);
        if (near.isEmpty() || near.size() < 2 && this.hero.distanceTo(near.get(0)) > 3.0F) return false;
        Vec3 here = this.hero.position(), way = Vec3.ZERO;
        for (LivingEntity foe : near) way = way.add(flat(foe.position().subtract(here)));
        way = flat(way.horizontalDistance() < 0.3D ? near.get(0).position().subtract(here) : way);
        this.dialIn = DawnConfig.DIAL_COOLDOWN.get() * 20;
        this.swept.clear();
        perform(level, DawnMove.DIAL, way, here);
        return true;
    }

    /** 바늘이 지나간 자리의 적을 밀어냅니다. */
    private void sweep(ServerLevel level) {
        double t = (this.moveTick - DawnMove.tick(0.0D)) / 20.0D;
        if (t < DawnShow.SWEEP_FROM || t > DawnShow.SWEEP_TO + 0.05D) return;
        if (this.moveTick == DawnMove.tick(DawnShow.SWEEP_FROM)) sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.7F);
        double needle = DawnShow.needle(t);
        for (LivingEntity foe : foes(level, this.stage, NEEDLE)) {
            Vec3 at = local(foe.position());
            if (at.z < -0.6D || Math.atan2(at.x, at.z) < needle || !this.swept.add(foe)) continue;
            strike(foe, this.hero.dialDamage(), 0.0D);
            if (!Foes.isBoss(foe)) Foes.fling(foe, this.stage, 0.65D, 0.2D);
            if (foe.isAlive() && DawnConfig.DIAL_SLOW.get() > 0) foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DawnConfig.DIAL_SLOW.get() * 20, Foes.isBoss(foe) ? 1 : 2, false, true));
            foe.playSound(HeroSounds.DAWN_HIT.get(), 0.8F, 1.1F);
        }
    }

    /** 기술을 시작한 자리에서 본 자리. x는 오른쪽, z는 앞쪽 */
    private Vec3 local(Vec3 at) {
        double angle = Math.toRadians(this.yaw), s = Math.sin(angle), c = Math.cos(angle);
        Vec3 to = at.subtract(this.stage);
        return new Vec3(-to.x * c - to.z * s, to.y, -to.x * s + to.z * c);
    }

    // ── 아침 장막 ──

    private boolean canVeil() {
        return this.veilIn <= 0 && this.hero.getTurretLevel() >= DawnConfig.VEIL_LEVEL.get() && (this.move == null || this.move == DawnMove.HURT || this.move.isThrow());
    }

    private boolean isVeilUp() {
        return this.move == DawnMove.VEIL && this.moveTick >= this.move.beatAt(0) - 2 && this.moveTick < this.move.beatAt(1);
    }

    private void veil(ServerLevel level, Vec3 from) {
        this.veilIn = DawnConfig.VEIL_COOLDOWN.get() * 20;
        this.blocked.clear();
        this.hero.showBlocked(new CompoundTag());
        perform(level, DawnMove.VEIL, flat(from.subtract(this.hero.position())), this.hero.position());
    }

    /** 지금 맞을 공격을 장막으로 받았으면 true */
    boolean turnAside(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(source.getEntity() instanceof LivingEntity foe) || !Foes.isEnemy(foe)) return false;
        ServerLevel level = (ServerLevel) this.hero.level();
        boolean ranged = source.getDirectEntity() != foe || this.hero.distanceTo(foe) > 4.5F;
        // 장막이 솟는 짧은 사이에 닿은 것도 받아 줍니다
        if (this.move == DawnMove.VEIL && this.moveTick < this.move.beatAt(1)) {
            Vec3 at = local(foe.position());
            if (at.z < 0.0D) return false;
            block(level, foe.position().add(0.0D, 1.2D, 0.0D));
            return true;
        }
        if (!ranged || !canVeil()) return false;
        veil(level, foe.position());
        block(level, foe.position().add(0.0D, 1.2D, 0.0D));
        return true;
    }

    /** 곧 영웅이나 바로 곁의 터렛에 닿을 적의 화살이나 구슬 */
    @Nullable
    private Projectile incoming(ServerLevel level) {
        AABB body = this.hero.getBoundingBox();
        for (Projectile shot : shots(level, body.inflate(10.0D))) {
            Vec3 speed = shot.getDeltaMovement(), at = shot.position(), end = at.add(speed.scale(9.0D));
            if (speed.lengthSqr() < 0.04D) continue;
            if (body.inflate(0.5D).clip(at, end).isPresent()) return shot;
            // 앞에 장막을 세워 막을 수 있는 것만: 영웅보다 뒤에 있는 터렛으로 가는 것
            for (LivingEntity ally : Foes.around(level, this.hero.position(), 4.0D, 3.0D, false)) {
                if (ally != this.hero && ally.getBoundingBox().inflate(0.4D).clip(at, end).isPresent() && ally.distanceToSqr(at) > this.hero.distanceToSqr(at)) return shot;
            }
        }
        return null;
    }

    private static List<Projectile> shots(ServerLevel level, AABB box) {
        return level.getEntitiesOfClass(Projectile.class, box, shot -> Foes.isEnemy(shot.getOwner()));
    }

    /** 장막에 닿는 것을 빛으로 바꿔 담습니다. */
    private void absorb(ServerLevel level) {
        for (Projectile shot : shots(level, this.hero.getBoundingBox().inflate(6.0D))) {
            Vec3 at = local(shot.position()), next = local(shot.position().add(shot.getDeltaMovement()));
            boolean facing = next.z < at.z && next.z < VEIL_AHEAD + 0.6D && at.z > 0.0D;
            if (!facing || Math.abs(next.x) > VEIL_WIDE || next.y < -0.6D || next.y > VEIL_TALL) continue;
            block(level, shot.position());
            shot.discard();
        }
    }

    private void block(ServerLevel level, Vec3 from) {
        if (this.blocked.size() >= MOST_BLOCKED) return;
        Vec3 at = local(from);
        double wide = Mth.clamp(at.x, -1.9D, 1.9D), high = Mth.clamp(at.y, 0.5D, 2.0D) + (this.blocked.size() % 3 - 1) * 0.25D, angle = Math.toRadians(this.yaw);
        this.blocked.add(this.stage.add(-Math.sin(angle) * VEIL_AHEAD - Math.cos(angle) * wide, high, Math.cos(angle) * VEIL_AHEAD - Math.sin(angle) * wide));
        CompoundTag tag = new CompoundTag();
        tag.putInt("n", this.blocked.size());
        for (int i = 0; i < this.blocked.size(); i++) DawnShow.put(tag, "p" + i, this.blocked.get(i));
        this.hero.showBlocked(tag);
        sound(HeroSounds.DAWN_BLOCK.get(), 1.2F, 1.0F + this.blocked.size() * 0.05F);
    }

    /** 받은 만큼 빛 조각으로 되돌려 보냅니다. 받은 것이 없어도 하나는 보냅니다. */
    private void giveBack(ServerLevel level) {
        sound(HeroSounds.DAWN_VEIL_RETURN.get(), 1.2F, 1.0F);
        List<LivingEntity> near = seen(level, this.hero.range() + 6.0D);
        if (near.isEmpty()) return;
        near.sort(Comparator.comparingDouble(this.hero::distanceToSqr));
        List<LivingEntity> to = new ArrayList<>();
        for (int i = 0; i < Math.max(1, this.blocked.size()); i++) to.add(near.get(i % near.size()));
        launch(level, DawnShow.Kind.SHARD, to);
    }

    // ── 해돋이 도약 ──

    /** 앞쪽에 적이 셋 이상 모였거나 보스가 있을 때 한 걸음 앞으로 뛰어오릅니다. */
    private boolean leap(ServerLevel level) {
        List<LivingEntity> near = seen(level, LEAP_REACH);
        LivingEntity middle = densest(near, 3.5D);
        if (middle == null) return false;
        Vec3 here = this.hero.position(), way = flat(middle.position().subtract(here));
        if (near.stream().filter(foe -> inFront(foe, here, way)).mapToInt(foe -> Foes.isBoss(foe) ? 3 : 1).sum() < 3) return false;
        if (!level.noCollision(this.hero, this.hero.getBoundingBox().expandTowards(0.0D, 2.2D, 0.0D))) return false;
        this.leapIn = DawnConfig.LEAP_COOLDOWN.get() * 20;
        Vec3 to = stand(level, here.add(way.scale(1.25D)), here.add(0.0D, 1.0D, 0.0D));
        this.stepTo = to == null || to.subtract(this.hero.post()).horizontalDistance() > leash() + 2.0D ? here : to;
        perform(level, DawnMove.LEAP, way, middle.position());
        return true;
    }

    private static boolean inFront(LivingEntity foe, Vec3 here, Vec3 way) {
        Vec3 to = flat(foe.position().subtract(here));
        return to.x * way.x + to.z * way.z > 0.4D;
    }

    private void pour(ServerLevel level) {
        double angle = Math.toRadians(this.yaw);
        Vec3 way = new Vec3(-Math.sin(angle), 0.0D, Math.cos(angle));
        List<LivingEntity> foes = seen(level, LEAP_REACH + 1.5D);
        foes.removeIf(foe -> !inFront(foe, this.stage, way));
        foes.sort(Comparator.comparingDouble(this.hero::distanceToSqr));
        sound(HeroSounds.DAWN_LEAP.get(), 1.2F, 1.0F);
        if (!foes.isEmpty()) launch(level, DawnShow.Kind.MOON, new ArrayList<>(foes.subList(0, Math.min(LEAP_FOES, foes.size()))));
    }

    // ── 하루해 ──

    private boolean day(ServerLevel level) {
        List<LivingEntity> near = seen(level, this.hero.range());
        if (near.stream().mapToInt(foe -> Foes.isBoss(foe) ? 4 : 1).sum() < 4) return false;
        LivingEntity middle = densest(near, DawnConfig.DAY_RADIUS.get());
        this.dayIn = DawnConfig.DAY_COOLDOWN.get() * 20;
        perform(level, DawnMove.DAY, flat(middle.position().subtract(this.hero.position())), Foes.ground(level, middle.position().add(0.0D, 0.3D, 0.0D), middle));
        sound(SoundEvents.BEACON_POWER_SELECT, 1.4F, 0.8F);
        return true;
    }

    /** 한낮: 둘레의 터렛이 빨라집니다. */
    private void noon(ServerLevel level) {
        for (LivingEntity ally : Foes.around(level, this.hero.position(), DawnConfig.NOON_RADIUS.get(), 6.0D, false)) {
            if (ally instanceof AbstractTurretEntity) DawnNoon.shine(ally, this.hero.noonTicks());
        }
        sound(HeroSounds.DAWN_NOON.get(), 1.8F, 1.0F);
    }

    /** 해가 기울기 직전에, 그동안 움직인 적들의 한가운데로 다시 맞춥니다. */
    private void lower(ServerLevel level) {
        LivingEntity middle = densest(foes(level, this.stage, this.hero.range() + 4.0D), DawnConfig.DAY_RADIUS.get());
        if (middle != null) this.spot = Foes.ground(level, middle.position().add(0.0D, 0.3D, 0.0D), middle);
        showSkill(level.getGameTime() - this.moveTick + 1L);
        sound(SoundEvents.TRIDENT_THUNDER, 0.4F, 1.6F);
    }

    private void sunset(ServerLevel level) {
        for (LivingEntity foe : foes(level, this.spot, DawnConfig.DAY_RADIUS.get())) {
            strike(foe, this.hero.dayDamage(), 0.0D);
            if (!Foes.isBoss(foe)) Foes.fling(foe, this.spot, 0.7D, 0.4D);
        }
        level.playSound(null, this.spot.x, this.spot.y, this.spot.z, HeroSounds.DAWN_SUNSET.get(), this.hero.getSoundSource(), 2.2F, 1.0F);
    }

    /** 둘레에 적이 가장 많이 모인 적. 보스는 셋으로 칩니다. */
    @Nullable
    private static LivingEntity densest(List<LivingEntity> foes, double radius) {
        LivingEntity best = null;
        double most = 0.0D;
        for (LivingEntity foe : foes) {
            double score = foes.stream().filter(other -> other.distanceToSqr(foe) < radius * radius).mapToDouble(other -> Foes.isBoss(other) ? 3.0D : 1.0D).sum() + (Foes.isBoss(foe) ? 0.5D : 0.0D);
            if (score <= most) continue;
            most = score;
            best = foe;
        }
        return best;
    }

    /** 쓰러졌습니다. */
    void stop() {
        this.flying.clear();
        this.move = null;
        this.hero.showSkill(new CompoundTag());
    }

    // ── 뛰어가기 ──

    private void halt() {
        this.hero.getNavigation().stop();
        this.hero.setRunning(false);
    }

    private void startRunning(Vec3 to) {
        if (!this.hero.getNavigation().moveTo(to.x, to.y, to.z, modifier(RUN_SPEED * this.hero.heroPost().pace()))) {
            this.restTicks = 10;
            return;
        }
        this.hero.setRunning(true);
        this.moveTick = 0;
    }

    /** 던질 수 있는 데까지만 다가가고, 적이 없으면 제자리로 돌아갑니다. */
    private void run(ServerLevel level, @Nullable LivingEntity target) {
        this.moveTick++;
        boolean chasing = target != null && canChase(target) && away() < leash() + 1.0D;
        if (chasing && canHit(target)) {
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
        if (Math.abs(at.y - this.hero.getY()) > 1.1D) return null;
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
        tag.putInt("DawnDayIn", Math.max(0, this.dayIn));
    }

    void load(CompoundTag tag) {
        this.dayIn = tag.getInt("DawnDayIn");
    }
}
