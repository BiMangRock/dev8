package changmin.changmin_villager_turret.tide;

import changmin.changmin_villager_turret.api.Ultimate;
import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.combat.carry.CarryMode;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** 너울이 무엇을 할지 정합니다. 서버에서만 움직입니다. */
final class TideBrain {

    /** 동작의 발 구르는 속도와 같습니다. */
    private static final double RUN_SPEED = 4.9D;
    private static final double LEASH = 6.0D;
    /** 이보다 가까우면(적의 몸 끝까지) 닻을 휘두릅니다. */
    private static final double ANCHOR_REACH = 2.9D;
    private static final double SWEEP_RADIUS = 3.6D;
    /** 내리찍는 자리까지의 거리와 넓이 */
    private static final double SLAM_AHEAD = 2.4D;
    private static final double SLAM_RADIUS = 1.9D;
    private static final double LEAP_AHEAD = 1.5D;
    private static final double LEAP_RADIUS = 2.3D;
    private static final double CALL_REACH = 4.2D;
    /** 끌어낸 영혼이 놓이는 거리 */
    private static final double SOUL_AHEAD = 2.1D;

    /** 맞는 넓이. 자리와 몸의 반지름을 받습니다. */
    interface Area {
        boolean covers(Vec3 at, double half);
    }

    /** 해일이 닿을 적과, 그 옆에 촉수가 솟을 때까지 남은 틱 */
    private static final class Caught {
        final LivingEntity foe;
        int ticks;
        boolean hit;

        Caught(LivingEntity foe, int ticks) {
            this.foe = foe;
            this.ticks = ticks;
        }
    }

    private final TideAnchorEntity hero;
    private final TideArms arms;

    @Nullable
    private TideMove move;
    private int moveTick;
    private int restTicks;

    private int anchorIn;
    private int stompIn = 10;
    private int callIn = 30;
    private int leapIn = 40;
    private int soulIn = 60;
    private int waveIn = 100;

    @Nullable
    private LivingEntity prey;
    private final List<Caught> caught = new ArrayList<>();
    private int waveArms;

    /** 영혼이 끌려 나온 적과 영혼의 자리 */
    @Nullable
    private LivingEntity drained;
    private Vec3 soul = Vec3.ZERO;
    private int soulLeft;

    TideBrain(TideAnchorEntity hero) {
        this.hero = hero;
        this.arms = new TideArms(hero, this);
    }

    Ultimate ultimate() { return new Ultimate(this.waveIn, TideConfig.WAVE_COOLDOWN.get() * 20, TideConfig.WAVE_LEVEL.get(), "tide_anchor"); }

    boolean isFree() { return this.move == null; }

    @Nullable
    Vec3 soulAt() { return this.drained == null ? null : this.soul; }

    // ── 매 틱 ──

    void tick(ServerLevel level) {
        this.anchorIn--;
        this.stompIn--;
        this.callIn--;
        this.leapIn--;
        this.soulIn--;
        this.waveIn--;
        LivingEntity target = this.hero.getTarget();
        if (target != null && !target.isAlive()) target = null;
        if (target != null && !this.hero.isRunning() && this.hero.leap() == null) this.hero.getLookControl().setLookAt(target, 40.0F, 40.0F);
        this.arms.tick(level);
        tickSoul();
        tickWave(level);

        if (this.move != null) act(level);
        else if (this.hero.isRunning()) run(level, target);
        else if (--this.restTicks <= 0) choose(level, target);
    }

    private void act(ServerLevel level) {
        int beat = this.move.beat(++this.moveTick);
        if (beat >= 0) release(level, beat);
        if (this.moveTick < this.move.ticks()) return;
        if (this.move == TideMove.ATTACK) this.anchorIn = TideConfig.ANCHOR_TICKS.get();
        this.move = null;
        this.restTicks = 2;
    }

    /** 몸을 돌리고(필요하면 to까지 다가서며) 동작을 시작합니다. */
    private void begin(ServerLevel level, TideMove move, Vec3 look, Vec3 to, float start, float end, boolean high) {
        Vec3 here = this.hero.position(), way = look.subtract(here);
        this.move = move;
        this.moveTick = 0;
        this.hero.getAnimator().play(move.action);
        switch (move) {
            case WAVE -> this.hero.cry();
            case HURT, DEATH -> {}
            default -> this.hero.shout();
        }
        this.hero.leap(new TideLeap(here, to, start, end, way.horizontalDistance() < 0.1D ? this.hero.yBodyRot : TideLeap.yaw(way), high, level.getGameTime()));
    }

    private void begin(ServerLevel level, TideMove move, Vec3 look) {
        begin(level, move, look, this.hero.position(), 1.0F, 8.0F, false);
    }

    private void release(ServerLevel level, int beat) {
        switch (this.move) {
            case ATTACK -> {
                if (beat == 0) sweep(level);
                else slam(level, SLAM_AHEAD, SLAM_RADIUS, this.hero.anchorDamage() * 1.6D, 0.25D, TideAnchorEntity.EVENT_SLAM);
            }
            case STOMP -> stomp(level);
            case CALL -> {
                Vec3 way = TideLeap.ahead(this.hero.yBodyRot);
                this.arms.giant(level, this.hero.position().add(way.z * 0.95D, 0.0D, -way.x * 0.95D).add(way.scale(0.3D)), this.hero.position().add(way.scale(CALL_REACH)));
                sound(HeroSounds.TIDE_CALL.get(), 1.3F, 1.0F);
            }
            case LEAP -> {
                if (beat == 0) {
                    sound(HeroSounds.TIDE_LEAP.get(), 1.0F, 1.0F);
                    return;
                }
                slam(level, LEAP_AHEAD, LEAP_RADIUS, this.hero.leapDamage(), 0.3D, TideAnchorEntity.EVENT_LEAP_SLAM);
                if (this.prey != null && this.prey.isAlive()) this.arms.gather(level, this.prey);
            }
            case SOUL -> {
                if (beat == 0) sound(HeroSounds.TIDE_HOOK.get(), 1.2F, 1.0F);
                else yank(level);
            }
            case WAVE -> {
                if (beat == 0) sound(SoundEvents.TRIDENT_RIPTIDE_2, 0.9F, 0.7F);
                else burst(level);
            }
            default -> {}
        }
    }

    // ── 고르기 ──

    private void choose(ServerLevel level, @Nullable LivingEntity target) {
        double away = away();
        if (target == null) {
            if (away > 1.2D) startRunning(this.hero.post());
            return;
        }
        if (useSkill(level, target)) return;
        if (reaches(target)) {
            if (this.anchorIn <= 0) swing(level, target.position(), gap(target));
        } else if (this.drained != null && this.soul.subtract(this.hero.position()).horizontalDistance() < ANCHOR_REACH + 0.4D) {
            if (this.anchorIn <= 0) swing(level, this.soul, 0.0D);
        } else if (canChase(target)) startRunning(target.position());
        else if (away > 1.2D) startRunning(this.hero.post());
    }

    private boolean useSkill(ServerLevel level, LivingEntity target) {
        int turretLevel = this.hero.getTurretLevel();
        if (this.waveIn <= 0 && turretLevel >= TideConfig.WAVE_LEVEL.get() && wave(level, target)) return true;
        if (this.soulIn <= 0 && turretLevel >= TideConfig.SOUL_LEVEL.get() && hook(level)) return true;
        if (this.leapIn <= 0 && turretLevel >= TideConfig.LEAP_LEVEL.get() && leap(level, target)) return true;
        if (this.callIn <= 0 && turretLevel >= TideConfig.CALL_LEVEL.get() && gap(target) < CALL_REACH - 0.6D && sees(target)) {
            this.callIn = TideConfig.CALL_COOLDOWN.get() * 20;
            halt();
            begin(level, TideMove.CALL, target.position());
            return true;
        }
        if (this.stompIn <= 0 && this.arms.count() < this.hero.armCount() && gap(target) < 7.0D && sees(target)) {
            this.stompIn = TideConfig.STOMP_COOLDOWN.get() * 20;
            this.prey = target;
            halt();
            begin(level, TideMove.STOMP, target.position());
            return true;
        }
        return false;
    }

    private double away() {
        return this.hero.post().subtract(this.hero.position()).horizontalDistance();
    }

    private boolean sees(LivingEntity foe) {
        return Math.abs(foe.getY() - this.hero.getY()) < 3.0D && this.hero.getSensing().hasLineOfSight(foe);
    }

    private boolean reaches(LivingEntity foe) {
        return gap(foe) < ANCHOR_REACH && sees(foe);
    }

    private double gap(LivingEntity foe) {
        return foe.position().subtract(this.hero.position()).horizontalDistance() - foe.getBbWidth() * 0.5D;
    }

    private boolean canChase(LivingEntity foe) {
        return foe.position().subtract(this.hero.post()).horizontalDistance() < leash() + 2.0D;
    }

    // ── 닻 휘두르기 ──

    /** 한 걸음 다가서며 휘두릅니다. */
    private void swing(ServerLevel level, Vec3 at, double gap) {
        Vec3 here = this.hero.position();
        double step = Math.min(1.2D, gap - 1.7D);
        Vec3 to = step > 0.2D ? stand(level, here.add(flat(at.subtract(here)).scale(step)), here.add(0.0D, 1.0D, 0.0D)) : null;
        begin(level, TideMove.ATTACK, at, to == null ? here : to, 2.0F, TideMove.ATTACK.beatTick(0), false);
    }

    /** 앞쪽 반원을 휩쓸고 물결로 밀어냅니다. */
    private void sweep(ServerLevel level) {
        Vec3 here = this.hero.position(), way = TideLeap.ahead(this.hero.yBodyRot);
        strikeWhere(level, here, SWEEP_RADIUS + 1.0D, (at, half) -> {
            Vec3 to = at.subtract(here);
            return to.horizontalDistance() - half < SWEEP_RADIUS && to.x * way.x + to.z * way.z > -0.3D * to.horizontalDistance() - half;
        }, this.hero.anchorDamage(), 0.22D, here);
        level.broadcastEntityEvent(this.hero, TideAnchorEntity.EVENT_SWEEP);
        sound(HeroSounds.TIDE_SWEEP.get(), 1.0F, 1.0F);
    }

    private void slam(ServerLevel level, double ahead, double radius, double damage, double push, byte event) {
        Vec3 middle = this.hero.position().add(TideLeap.ahead(this.hero.yBodyRot).scale(ahead));
        strikeWhere(level, middle, radius + 1.0D, (at, half) -> at.subtract(middle).horizontalDistance() - half < radius, damage, push, this.hero.position());
        level.broadcastEntityEvent(this.hero, event);
        sound(HeroSounds.TIDE_SLAM.get(), 1.2F, 1.0F);
    }

    // ── 솟는 촉수 ──

    private void stomp(ServerLevel level) {
        level.broadcastEntityEvent(this.hero, TideAnchorEntity.EVENT_THUMP);
        sound(HeroSounds.TIDE_STOMP.get(), 1.0F, 1.0F);
        List<LivingEntity> near = foes(level, this.hero.position(), 9.0D);
        near.sort((a, b) -> Double.compare(a.distanceToSqr(this.hero), b.distanceToSqr(this.hero)));
        if (near.isEmpty() && this.prey != null) near.add(this.prey);
        for (int i = 0; !near.isEmpty() && i < 4 && this.arms.count() < this.hero.armCount(); i++) this.arms.raiseBeside(level, near.get(i % near.size()).position(), false);
    }

    /** 큰 촉수가 맞힌 적의 수만큼 체력을 돌려받습니다. */
    void drain(ServerLevel level, int count) {
        this.hero.heal((float) (this.hero.getMaxHealth() * TideConfig.CALL_HEAL.get() * count));
        level.broadcastEntityEvent(this.hero, TideAnchorEntity.EVENT_HEAL);
        sound(HeroSounds.TIDE_HEAL.get(), 1.1F, 1.0F);
    }

    // ── 덮치는 닻 ──

    private boolean leap(ServerLevel level, LivingEntity foe) {
        double gap = gap(foe);
        if (gap < 2.4D || gap > TideConfig.LEAP_REACH.get() || !canChase(foe) || !sees(foe)) return false;
        Vec3 here = this.hero.position(), way = flat(foe.position().subtract(here));
        if (!level.noCollision(this.hero, this.hero.getBoundingBox().expandTowards(0.0D, 1.2D, 0.0D))) return false;
        Vec3 to = null;
        for (double before : new double[]{1.1D, 0.6D, 1.8D}) {
            if (to == null) to = stand(level, foe.position().subtract(way.scale(foe.getBbWidth() * 0.5D + before)), here.add(0.0D, 1.6D, 0.0D));
        }
        if (to == null) return false;
        this.leapIn = TideConfig.LEAP_COOLDOWN.get() * 20;
        this.prey = foe;
        halt();
        begin(level, TideMove.LEAP, foe.position(), to, TideMove.LEAP.beatTick(0), TideMove.LEAP.beatTick(1), true);
        return true;
    }

    // ── 영혼 낚기 ──

    /** 멀리 있는 적 가운데 가장 튼튼한 적의 영혼을 노립니다. */
    private boolean hook(ServerLevel level) {
        if (this.drained != null) return false;
        LivingEntity best = null;
        double most = 0.0D;
        for (LivingEntity foe : foes(level, this.hero.position(), TideConfig.SOUL_REACH.get())) {
            double worth = foe.getHealth() + (Foes.isBoss(foe) ? 10000.0D : 0.0D);
            if (gap(foe) < 2.6D && !Foes.isBoss(foe) || worth <= most || !sees(foe)) continue;
            most = worth;
            best = foe;
        }
        if (best == null) return false;
        this.soulIn = TideConfig.SOUL_COOLDOWN.get() * 20;
        this.prey = best;
        halt();
        begin(level, TideMove.SOUL, best.position());
        CompoundTag tag = new CompoundTag();
        tag.putInt("foe", best.getId());
        tag.putLong("t", level.getGameTime());
        this.hero.showSoul(tag);
        return true;
    }

    /** 영혼을 몸에서 끌어내 앞에 세웁니다. */
    private void yank(ServerLevel level) {
        if (this.prey == null || !this.prey.isAlive() || this.prey.distanceTo(this.hero) > TideConfig.SOUL_REACH.get() + 4.0D) {
            this.hero.showSoul(new CompoundTag());
            return;
        }
        this.drained = this.prey;
        this.soulLeft = TideConfig.SOUL_SECONDS.get() * 20;
        Vec3 here = this.hero.position();
        double ahead = Math.min(SOUL_AHEAD, this.prey.position().subtract(here).horizontalDistance() * 0.6D);
        this.soul = Foes.ground(level, here.add(TideLeap.ahead(this.hero.yBodyRot).scale(ahead)), this.hero);
        strike(this.drained, this.hero.soulDamage(), 0.0D, here);
        CompoundTag tag = new CompoundTag();
        tag.putInt("foe", this.drained.getId());
        tag.putLong("t", level.getGameTime() - TideMove.SOUL.beatTick(1));
        TideLeap.put(tag, "", this.soul);
        tag.putInt("n", this.soulLeft);
        this.hero.showSoul(tag);
        sound(HeroSounds.TIDE_SOUL.get(), 1.5F, 1.0F);
    }

    private void tickSoul() {
        if (this.drained == null) return;
        if (--this.soulLeft > 0 && this.drained.isAlive() && !this.drained.isRemoved()) {
            this.drained.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 2, false, false));
            return;
        }
        this.drained = null;
        this.hero.showSoul(new CompoundTag());
    }

    // ── 큰 해일 ──

    private boolean wave(ServerLevel level, LivingEntity target) {
        double reach = TideConfig.WAVE_RADIUS.get();
        List<LivingEntity> near = foes(level, this.hero.position(), reach - 0.6D);
        if (near.size() < 3 && near.stream().noneMatch(Foes::isBoss)) return false;
        if (!level.noCollision(this.hero, this.hero.getBoundingBox().expandTowards(0.0D, 1.6D, 0.0D))) return false;
        this.waveIn = TideConfig.WAVE_COOLDOWN.get() * 20;
        halt();
        begin(level, TideMove.WAVE, target.position());
        level.broadcastEntityEvent(this.hero, TideAnchorEntity.EVENT_RISE);
        return true;
    }

    /** 닻을 꽂는 순간. 적마다 물결이 닿는 때가 다릅니다. */
    private void burst(ServerLevel level) {
        level.broadcastEntityEvent(this.hero, TideAnchorEntity.EVENT_WAVE);
        this.caught.clear();
        this.waveArms = TideConfig.WAVE_ARMS.get();
        double reach = TideConfig.WAVE_RADIUS.get();
        for (LivingEntity foe : foes(level, this.hero.position(), reach)) {
            double k = Math.max(0.0D, foe.distanceTo(this.hero) - 1.2D) / Math.max(1.0D, reach - 0.9D);
            this.caught.add(new Caught(foe, 1 + (int) Math.round(21.0D * (1.0D - Math.pow(1.0D - Math.min(1.0D, k), 0.625D)))));
        }
        sound(HeroSounds.TIDE_WAVE.get(), 2.2F, 1.0F);
    }

    private void tickWave(ServerLevel level) {
        for (Iterator<Caught> each = this.caught.iterator(); each.hasNext(); ) {
            Caught one = each.next();
            if (--one.ticks > 0) continue;
            if (one.hit) {
                each.remove();
                if (this.waveArms > 0 && one.foe.isAlive() && this.arms.raiseBeside(level, one.foe.position(), true)) this.waveArms--;
                continue;
            }
            one.hit = true;
            one.ticks = 12;
            if (!one.foe.isAlive()) continue;
            strike(one.foe, this.hero.waveDamage(), 0.0D, this.hero.position());
            if (one.foe.isAlive() && !Foes.isBoss(one.foe)) Foes.fling(one.foe, this.hero.position(), 0.18D, 0.5D);
        }
    }

    /** 쓰러졌습니다. */
    void stop() {
        this.arms.clear();
        this.caught.clear();
        this.drained = null;
        this.hero.showSoul(new CompoundTag());
    }

    // ── 뛰어가기 ──

    private void halt() {
        this.hero.getNavigation().stop();
        this.hero.setRunning(false);
    }

    private void startRunning(Vec3 to) {
        if (!isClose(to) && !go(to)) {
            this.restTicks = 10;
            return;
        }
        this.hero.setRunning(true);
        this.moveTick = 0;
    }

    private boolean go(Vec3 to) {
        return this.hero.getNavigation().moveTo(to.x, to.y, to.z, modifier(RUN_SPEED));
    }

    /** 길찾기는 바로 옆 칸까지만 데려다줍니다. 이만큼 가까우면 그 자리로 곧장 걸어갑니다. */
    private boolean isClose(Vec3 to) {
        Vec3 way = to.subtract(this.hero.position());
        return way.horizontalDistance() < 2.0D && Math.abs(way.y) < 0.6D;
    }

    /** 닿을 적이 있으면 쫓아가고, 없으면 제자리로 돌아갑니다. */
    private void run(ServerLevel level, @Nullable LivingEntity target) {
        this.moveTick++;
        boolean chasing = target != null && canChase(target);
        if (chasing && (reaches(target) && gap(target) < ANCHOR_REACH - 0.6D || useSkill(level, target))) {
            halt();
            this.restTicks = 0;
            return;
        }
        Vec3 goal = chasing ? target.position() : this.hero.post();
        boolean there = !chasing && away() < 0.7D;
        if (!there && this.moveTick < 200) {
            if (isClose(goal)) {
                this.hero.getNavigation().stop();
                this.hero.getMoveControl().setWantedPosition(goal.x, goal.y, goal.z, modifier(RUN_SPEED));
                return;
            }
            if ((this.moveTick % 8 != 0 || go(goal)) && !(this.hero.getNavigation().isDone() && this.moveTick % 8 > 2)) return;
        }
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

    /** 넓이 안의 적을 모두 때립니다. 끌려 나온 영혼이 맞으면 몸도 함께 아픕니다. 맞힌 적의 수를 돌려줍니다. */
    int strikeWhere(ServerLevel level, Vec3 middle, double radius, Area area, double damage, double push, Vec3 from) {
        List<LivingEntity> hit = foes(level, middle, radius);
        hit.removeIf(foe -> !area.covers(foe.position(), foe.getBbWidth() * 0.5D));
        int count = hit.size();
        if (this.drained != null && !hit.contains(this.drained) && area.covers(this.soul, 0.4D)) {
            level.broadcastEntityEvent(this.hero, TideAnchorEntity.EVENT_SOUL_HIT);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, this.drained.getX(), this.drained.getY(0.7D), this.drained.getZ(), 4, 0.2D, 0.2D, 0.2D, 0.1D);
            strike(this.drained, damage * this.hero.soulShare(), 0.0D, from);
            count++;
        }
        for (LivingEntity foe : hit) strike(foe, damage, push, from);
        return count;
    }

    private void strike(LivingEntity foe, double damage, double push, Vec3 from) {
        if (!Foes.isEnemy(foe)) return;
        Foes.hurt(foe, this.hero, this.hero, damage);
        if (push > 0.0D && !Foes.isBoss(foe)) Foes.fling(foe, from, push, push * 0.5D);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.hero.playSound(sound, volume, pitch);
    }

    private static Vec3 flat(Vec3 way) {
        Vec3 level = way.multiply(1.0D, 0.0D, 1.0D);
        return level.lengthSqr() < 1.0E-4D ? new Vec3(0.0D, 0.0D, 1.0D) : level.normalize();
    }

    /** 적과 싸우면서 제자리를 벗어나 있어도 되는 거리 */
    private double leash() {
        return CarryMode.isOn(this.hero) ? LEASH + CarryMode.range(this.hero) : LEASH;
    }

    /** 이 속도(블록/초)로 움직이게 하는 길찾기 배율. 땅의 마찰을 거꾸로 푼 값입니다. */
    private static double modifier(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / 20.0D * (1.0D - 0.546D) / 0.98D);
    }

    static List<LivingEntity> foes(ServerLevel level, Vec3 at, double radius) {
        return new ArrayList<>(Foes.around(level, at.add(0.0D, -3.0D, 0.0D), radius, 8.0D, true));
    }

    void save(CompoundTag tag) {
        tag.putInt("TideWaveIn", Math.max(0, this.waveIn));
    }

    void load(CompoundTag tag) {
        this.waveIn = tag.getInt("TideWaveIn");
    }
}
