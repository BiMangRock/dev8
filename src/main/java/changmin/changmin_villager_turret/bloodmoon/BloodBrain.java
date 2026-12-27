package changmin.changmin_villager_turret.bloodmoon;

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
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 적월이 무엇을 할지 정합니다. 서버에서만 움직입니다. */
final class BloodBrain {

    private static final double RUN_SPEED = 5.4D;
    private static final double LEASH = 6.0D;
    /** 이보다 가까우면(적의 몸 끝까지) 벱니다. */
    private static final double SLASH_REACH = 3.4D;
    /** 내려찍기가 닿는 자리(앞으로)와 그 반지름 */
    private static final double CHOP_AHEAD = 2.0D;
    private static final double CHOP_RADIUS = 2.4D;
    /** 초승달의 절반 너비 */
    private static final double WAVE_WIDTH = 1.5D;
    /** 사슬에 끌려온 적이 서는 자리: 앞으로, 옆으로 */
    private static final double[][] CHAIN_SEATS = {{2.1D, 0.0D}, {2.5D, -1.1D}, {2.5D, 1.1D}};
    private static final double GLIDE_WIDTH = 1.9D;
    private static final int DRAINS = 5;
    /** 보름달이 되고 나서 터질 때까지의 틱 */
    static final int RIPE_TICKS = 10;

    private final BloodMoonEntity hero;

    @Nullable
    private BloodMove move;
    private int moveTick;
    private int restTicks;

    private int slashIn;
    private int waveIn = 20;
    private int chainIn = 40;
    private int glideIn = 60;
    private int eclipseIn = 100;

    @Nullable
    private LivingEntity prey;
    /** 이번 기술에 이미 맞은 적 */
    private final Set<LivingEntity> touched = new HashSet<>();
    /** 묶였거나 힘을 빼앗기는 적 */
    private final List<LivingEntity> caught = new ArrayList<>();

    private double moon;
    private int ripe;
    /** 달이 두 배로 차는 남은 틱 */
    private int doubled;

    /** 날아가는 검기: 떠난 자리와 쪽, 나아갈 거리, 떠난 뒤의 틱. 없으면 null */
    @Nullable
    private Vec3 waveFrom;
    private Vec3 waveWay = Vec3.ZERO;
    private double waveFar;
    private int waveTick;
    private final Set<LivingEntity> waved = new HashSet<>();

    BloodBrain(BloodMoonEntity hero) {
        this.hero = hero;
    }

    boolean isFree() { return this.move == null; }

    boolean isUntouchable() {
        return this.move == BloodMove.GLIDE && this.moveTick >= this.move.beat(0) && this.moveTick <= this.move.beat(1)
                || this.move == BloodMove.ECLIPSE && this.moveTick >= this.move.beat(0) && this.moveTick <= this.move.beat(4);
    }

    // ── 매 틱 ──

    void tick(ServerLevel level) {
        this.slashIn--;
        this.waveIn--;
        this.chainIn--;
        this.glideIn--;
        this.eclipseIn--;
        if (this.doubled > 0) this.doubled--;
        LivingEntity target = this.hero.getTarget();
        if (target != null && !target.isAlive()) target = null;
        if (target != null && !this.hero.isRunning() && this.hero.scene() == null) this.hero.getLookControl().setLookAt(target, 40.0F, 40.0F);
        tickWave(level);
        if (this.move != null) act(level, target);
        else if (this.hero.isRunning()) run(level, target);
        else if (--this.restTicks <= 0) choose(level, target);
        tickMoon(level);
    }

    /** 동작을 시작합니다. to까지 start부터 end 틱 사이에 움직입니다. */
    private void begin(ServerLevel level, BloodMove move, Vec3 to, float start, float end, Vec3 way, double far) {
        this.move = move;
        this.moveTick = 0;
        this.touched.clear();
        this.hero.getAnimator().play(move.action);
        this.hero.perform(new BloodScene(move, this.hero.position(), to, start, end, BloodScene.yaw(way), far,
                this.caught.stream().mapToInt(LivingEntity::getId).toArray(), level.getGameTime()));
    }

    private void act(ServerLevel level, @Nullable LivingEntity target) {
        this.moveTick++;
        switch (this.move) {
            case SLASH1, SLASH2, SLASH3 -> {
                if (at(0)) chop(level);
            }
            case WAVE -> {
                if (at(0)) sendWave(level);
            }
            case CHAIN -> tickChain(level);
            case GLIDE -> tickGlide(level);
            case ECLIPSE -> tickEclipse(level);
            default -> {}
        }
        if ((this.move == BloodMove.SLASH1 || this.move == BloodMove.SLASH2) && this.moveTick >= this.move.freeTick()) {
            LivingEntity next = this.prey != null && this.prey.isAlive() ? this.prey : target;
            if (next != null && reaches(next)) {
                slash(level, next, this.move == BloodMove.SLASH1 ? BloodMove.SLASH2 : BloodMove.SLASH3);
                return;
            }
        }
        if (this.moveTick < this.move.freeTick()) return;
        if (this.move.isSlash()) this.slashIn = BloodConfig.SLASH_TICKS.get();
        this.move = null;
        this.caught.clear();
        this.restTicks = 1;
    }

    /** 지금이 index번째 일이 벌어지는 틱인지 */
    private boolean at(int index) { return this.moveTick == this.move.beat(index); }

    // ── 고르기 ──

    private void choose(ServerLevel level, @Nullable LivingEntity target) {
        double away = away();
        if (target == null) {
            if (away > 1.2D) startRunning(this.hero.post());
            return;
        }
        if (useSkill(level, target)) return;
        if (reaches(target)) {
            if (this.slashIn <= 0) slash(level, target, BloodMove.SLASH1);
        } else if (canChase(target)) startRunning(target.position());
        else if (away > 1.2D) startRunning(this.hero.post());
    }

    private boolean useSkill(ServerLevel level, LivingEntity target) {
        int turretLevel = this.hero.getTurretLevel();
        if (this.eclipseIn <= 0 && turretLevel >= BloodConfig.ECLIPSE_LEVEL.get() && eclipse(level, target)) return true;
        if (this.chainIn <= 0 && turretLevel >= BloodConfig.CHAIN_LEVEL.get() && chain(level, target)) return true;
        if (this.waveIn <= 0 && wave(level, target)) return true;
        return this.glideIn <= 0 && turretLevel >= BloodConfig.GLIDE_LEVEL.get() && glide(level, target);
    }

    private double away() {
        return this.hero.post().subtract(this.hero.position()).horizontalDistance();
    }

    private boolean reaches(LivingEntity foe) {
        return gap(foe) < SLASH_REACH && Math.abs(foe.getY() - this.hero.getY()) < 2.5D && sees(foe);
    }

    private boolean sees(LivingEntity foe) {
        return this.hero.getSensing().hasLineOfSight(foe);
    }

    private double gap(LivingEntity foe) {
        return foe.position().subtract(this.hero.position()).horizontalDistance() - foe.getBbWidth() * 0.5D;
    }

    private boolean canChase(LivingEntity foe) {
        return foe.position().subtract(this.hero.post()).horizontalDistance() < leash() + 2.0D;
    }

    // ── 차오르는 달 ──

    /** 적을 맞혔습니다. 한 번에 여럿을 맞혀도 한 번만 부릅니다. */
    private void fillMoon() {
        this.moon = Math.min(1.0D, this.moon + (this.doubled > 0 ? 2.0D : 1.0D) / BloodConfig.MOON_HITS.get());
    }

    private void tickMoon(ServerLevel level) {
        if (this.moon > 0.999D && this.move != BloodMove.ECLIPSE) {
            if (this.ripe++ == 0) sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.0F, 0.8F);
            if (this.ripe > RIPE_TICKS) burst(level);
        }
        this.hero.setMoon((float) this.moon);
    }

    /** 보름달이 터지며 둘레의 적을 태우고 체력을 채웁니다. */
    private void burst(ServerLevel level) {
        this.moon = 0.0D;
        this.ripe = 0;
        level.broadcastEntityEvent(this.hero, BloodMoonEntity.EVENT_BURST);
        for (LivingEntity foe : foes(level, this.hero.position(), BloodConfig.MOON_RADIUS.get())) strike(foe, this.hero.moonDamage(), 0.5D);
        this.hero.heal((float) (this.hero.getMaxHealth() * this.hero.moonHeal()));
        sound(SoundEvents.GENERIC_EXPLODE, 0.9F, 1.2F);
        sound(SoundEvents.FIRECHARGE_USE, 1.0F, 0.7F);
    }

    // ── 마검 베기 ──

    /** 한 걸음 다가서며 벱니다. */
    private void slash(ServerLevel level, LivingEntity foe, BloodMove move) {
        this.prey = foe;
        Vec3 here = this.hero.position(), way = flat(foe.position().subtract(here));
        double step = Math.min(1.8D, gap(foe) - 1.6D);
        Vec3 to = step > 0.2D ? stand(level, here.add(way.scale(step)), here.add(0.0D, 1.0D, 0.0D)) : null;
        begin(level, move, to == null ? here : to, 2.0F, move.beat(0), way, 0.0D);
    }

    private void chop(ServerLevel level) {
        boolean last = this.move == BloodMove.SLASH3;
        Vec3 here = this.hero.position(), way = this.hero.scene() == null ? flat(this.hero.getForward()) : this.hero.scene().ahead();
        List<LivingEntity> hit = last ? foes(level, here.add(way.scale(CHOP_AHEAD)), CHOP_RADIUS) : foes(level, here, SLASH_REACH + 0.4D);
        // 옆으로 휘두르는 검은 앞쪽만 벱니다
        if (!last) hit.removeIf(foe -> gap(foe) > 0.4D && flat(foe.position().subtract(here)).dot(way) < 0.2D);
        for (LivingEntity foe : hit) {
            strike(foe, this.hero.slashDamage() * (last ? 1.6D : 1.0D), last ? 0.45D : 0.12D);
            spark(level, foe, 5);
        }
        if (!hit.isEmpty()) fillMoon();
        sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, last ? 0.6F : 0.8F);
        if (last) sound(SoundEvents.RAVAGER_STEP, 1.2F, 0.7F);
        if (!hit.isEmpty()) sound(SoundEvents.PLAYER_ATTACK_STRONG, 0.8F, 0.7F);
    }

    // ── 초승달 검기 ──

    /** 두 명 이상을 꿰거나, 칼이 닿지 않는 적이 있을 때 보냅니다. */
    private boolean wave(ServerLevel level, LivingEntity target) {
        double reach = BloodConfig.WAVE_REACH.get();
        if (gap(target) > reach - 1.0D || Math.abs(target.getY() - this.hero.getY()) > 2.5D || !sees(target)) return false;
        Vec3 here = this.hero.position(), way = flat(target.position().subtract(here));
        if (gap(target) < SLASH_REACH && inLane(level, here, way, 0.0D, reach).size() < 2) return false;
        this.waveIn = BloodConfig.WAVE_COOLDOWN.get() * 20;
        begin(level, BloodMove.WAVE, here, 1.0F, 1.0F, way, open(level, here, way, reach));
        sound(SoundEvents.GRINDSTONE_USE, 0.6F, 0.6F);
        return true;
    }

    /** 그쪽으로 막히지 않고 나아갈 수 있는 거리 */
    private double open(ServerLevel level, Vec3 here, Vec3 way, double reach) {
        Vec3 eye = here.add(0.0D, 1.3D, 0.0D);
        HitResult wall = level.clip(new ClipContext(eye, eye.add(way.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.hero));
        return wall.getType() == HitResult.Type.MISS ? reach : Math.max(1.0D, wall.getLocation().distanceTo(eye));
    }

    private List<LivingEntity> inLane(ServerLevel level, Vec3 here, Vec3 way, double from, double to) {
        List<LivingEntity> hit = foes(level, here, to + 1.0D);
        hit.removeIf(foe -> {
            Vec3 at = foe.position().subtract(here);
            double ahead = at.x * way.x + at.z * way.z, half = foe.getBbWidth() * 0.5D;
            return ahead + half < from || ahead - half > to || Math.abs(at.x * way.z - at.z * way.x) - half > WAVE_WIDTH;
        });
        return hit;
    }

    private void sendWave(ServerLevel level) {
        BloodScene scene = this.hero.scene();
        if (scene == null) return;
        this.waveFrom = this.hero.position();
        this.waveWay = scene.ahead();
        this.waveFar = scene.far();
        this.waveTick = 0;
        this.waved.clear();
        sound(SoundEvents.BLAZE_SHOOT, 1.0F, 0.6F);
        sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.5F);
    }

    private void tickWave(ServerLevel level) {
        if (this.waveFrom == null) return;
        double from = BloodShow.waveAt(this.waveTick), to = Math.min(this.waveFar, BloodShow.waveAt(++this.waveTick));
        boolean first = this.waved.isEmpty();
        for (LivingEntity foe : inLane(level, this.waveFrom, this.waveWay, from - 0.6D, to + 0.3D)) {
            if (!this.waved.add(foe)) continue;
            strike(foe, this.hero.waveDamage(), 0.0D);
            if (foe.isAlive() && !Foes.isBoss(foe)) Foes.fling(foe, foe.position().subtract(this.waveWay), 0.15D, 0.52D);
            spark(level, foe, 10);
            foe.playSound(SoundEvents.FIRECHARGE_USE, 0.6F, 1.2F);
        }
        if (first && !this.waved.isEmpty()) fillMoon();
        if (to >= this.waveFar) this.waveFrom = null;
    }

    // ── 봉인 사슬 ──

    /** 멀찍이 선 적을 묶어 코앞으로 끌어옵니다. 보스는 묶여서 느려지기만 합니다. */
    private boolean chain(ServerLevel level, LivingEntity target) {
        double reach = BloodConfig.CHAIN_REACH.get();
        if (gap(target) < SLASH_REACH - 0.6D || gap(target) > reach || Math.abs(target.getY() - this.hero.getY()) > 4.0D || !sees(target)) return false;
        Vec3 here = this.hero.position(), way = flat(target.position().subtract(here));
        List<LivingEntity> near = foes(level, here, reach);
        near.removeIf(foe -> foe == target || !sees(foe) || flat(foe.position().subtract(here)).dot(way) < 0.6D);
        near.sort(Comparator.comparingDouble(foe -> foe.distanceToSqr(target)));
        this.caught.clear();
        this.caught.add(target);
        for (LivingEntity foe : near) if (this.caught.size() < BloodConfig.CHAIN_FOES.get()) this.caught.add(foe);
        this.chainIn = BloodConfig.CHAIN_COOLDOWN.get() * 20;
        begin(level, BloodMove.CHAIN, here, 1.0F, 1.0F, way, 0.0D);
        return true;
    }

    private void tickChain(ServerLevel level) {
        BloodScene scene = this.hero.scene();
        if (at(0)) {
            sound(SoundEvents.CHAIN_PLACE, 1.6F, 0.7F);
            sound(SoundEvents.FISHING_BOBBER_THROW, 1.0F, 0.5F);
        }
        if (at(1)) {
            for (LivingEntity foe : this.caught) {
                strike(foe, this.hero.chainDamage(), 0.0D);
                spark(level, foe, 8);
            }
            if (!this.caught.isEmpty()) fillMoon();
            sound(SoundEvents.CHAIN_BREAK, 1.6F, 0.6F);
            sound(SoundEvents.ANVIL_LAND, 0.35F, 1.4F);
        }
        if (at(2)) sound(SoundEvents.CHAIN_STEP, 1.6F, 0.5F);
        if (this.moveTick < this.move.beat(1) || scene == null) return;
        boolean pulling = this.moveTick >= this.move.beat(2);
        for (int i = 0; i < this.caught.size(); i++) {
            LivingEntity foe = this.caught.get(i);
            if (!Foes.isEnemy(foe)) continue;
            if (Foes.isBoss(foe)) {
                slow(foe);
                continue;
            }
            double[] seat = CHAIN_SEATS[i % CHAIN_SEATS.length];
            Vec3 way = scene.ahead(), side = new Vec3(way.z, 0.0D, -way.x);
            Vec3 to = this.hero.position().add(way.scale(seat[0])).add(side.scale(seat[1])).add(0.0D, 0.15D, 0.0D);
            // 이미 더 가까이 있던 적은 밀어내지 않습니다
            if (pulling && gap(foe) > seat[0] - 0.4D) Foes.pull(foe, to, 0.45D, 1.9D);
            else Foes.pull(foe, foe.position(), 0.0D, 0.1D);
        }
    }

    // ── 붉은 활공 ──

    /** 적을 스쳐 지나가며 벱니다. 설 자리가 없으면 덜 나아갑니다. */
    private boolean glide(ServerLevel level, LivingEntity foe) {
        double reach = BloodConfig.GLIDE_REACH.get();
        if (gap(foe) > reach - 1.0D || !canChase(foe) || !sees(foe)) return false;
        Vec3 here = this.hero.position(), way = flat(foe.position().subtract(here));
        double least = gap(foe) + foe.getBbWidth() + 0.8D;
        for (double far = reach; far >= least; far -= 0.75D) {
            Vec3 to = stand(level, here.add(way.scale(far)), here.add(0.0D, 1.0D, 0.0D));
            if (to == null || to.subtract(this.hero.post()).horizontalDistance() > leash() + reach) continue;
            this.glideIn = BloodConfig.GLIDE_COOLDOWN.get() * 20;
            begin(level, BloodMove.GLIDE, to, BloodMove.GLIDE.beat(0), BloodMove.GLIDE.beat(1), way, 0.0D);
            return true;
        }
        this.glideIn = 6;
        return false;
    }

    private void tickGlide(ServerLevel level) {
        if (at(0)) {
            sound(SoundEvents.ENDER_DRAGON_FLAP, 0.8F, 1.0F);
            sound(SoundEvents.FIRECHARGE_USE, 0.8F, 0.6F);
        }
        if (this.moveTick < this.move.beat(0) || this.moveTick > this.move.beat(1)) return;
        Vec3 here = this.hero.position();
        boolean first = this.touched.isEmpty();
        for (LivingEntity foe : foes(level, here, GLIDE_WIDTH)) {
            if (!this.touched.add(foe)) continue;
            strike(foe, this.hero.glideDamage(), 0.9D);
            spark(level, foe, 10);
            sound(SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 0.7F);
        }
        if (first && !this.touched.isEmpty()) fillMoon();
    }

    // ── 월식 ──

    /** 적이 셋 이상 모였거나 보스가 가까이 있을 때 씁니다. */
    private boolean eclipse(ServerLevel level, LivingEntity target) {
        Vec3 here = this.hero.position();
        double weight = foes(level, here, BloodConfig.ECLIPSE_RADIUS.get() - 1.0D).stream().filter(this::sees).mapToDouble(foe -> Foes.isBoss(foe) ? 3.0D : 1.0D).sum();
        if (weight < 3.0D || !level.noCollision(this.hero, this.hero.getBoundingBox().expandTowards(0.0D, 2.0D, 0.0D))) return false;
        this.eclipseIn = BloodConfig.ECLIPSE_COOLDOWN.get() * 20;
        this.ripe = 0;
        begin(level, BloodMove.ECLIPSE, here, 1.0F, 1.0F, flat(target.position().subtract(here)), 0.0D);
        sound(SoundEvents.WITHER_AMBIENT, 0.6F, 0.6F);
        return true;
    }

    private void tickEclipse(ServerLevel level) {
        int from = this.move.beat(2), to = this.move.beat(3), slam = this.move.beat(4);
        double radius = BloodConfig.ECLIPSE_RADIUS.get();
        if (at(0)) sound(SoundEvents.ENDER_DRAGON_FLAP, 1.0F, 0.7F);
        if (at(1)) {
            sound(SoundEvents.RAVAGER_ROAR, 1.2F, 0.7F);
            sound(SoundEvents.WITHER_SHOOT, 0.5F, 0.5F);
        }
        if (this.moveTick >= from && this.moveTick < to && (this.moveTick - from) * DRAINS % (to - from) < DRAINS) drain(level, radius);
        if (this.moveTick >= from && this.moveTick < slam) for (LivingEntity foe : this.caught) {
            if (!Foes.isEnemy(foe)) continue;
            if (Foes.isBoss(foe)) slow(foe);
            // 힘을 빼앗기는 적은 땅에서 반 칸쯤 떠오릅니다
            else Foes.pull(foe, Foes.ground(level, foe.position(), foe).add(0.0D, 0.6D, 0.0D), 0.25D, 0.4D);
        }
        if (this.moveTick != slam) return;
        for (LivingEntity foe : foes(level, this.hero.position(), radius)) {
            strike(foe, this.hero.slamDamage(), 0.9D);
            spark(level, foe, 8);
        }
        this.doubled = BloodConfig.ECLIPSE_SECONDS.get() * 20;
        // 힘을 빨아들여 다 찬 달은 마검과 함께 떨어져 터집니다
        if (this.moon > 0.999D) burst(level);
        sound(SoundEvents.GENERIC_EXPLODE, 1.6F, 0.7F);
        sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0F, 0.6F);
    }

    private void drain(ServerLevel level, double radius) {
        List<LivingEntity> near = foes(level, this.hero.position(), radius);
        this.caught.clear();
        this.caught.addAll(near);
        double heal = 0.0D;
        for (LivingEntity foe : near) {
            Foes.hurt(foe, this.hero, this.hero, this.hero.drainDamage());
            heal += BloodConfig.DRAIN_HEAL.get();
        }
        if (near.isEmpty()) return;
        this.hero.heal((float) (this.hero.getMaxHealth() * heal));
        this.moon = Math.min(1.0D, this.moon + 1.0D / DRAINS);
        sound(SoundEvents.SOUL_ESCAPE, 1.6F, 0.6F);
    }

    /** 쓰러졌습니다. */
    void stop() {
        this.move = null;
        this.waveFrom = null;
        this.caught.clear();
        this.moon = 0.0D;
        this.hero.setMoon(0.0F);
    }

    // ── 뛰어가기 ──

    private void halt() {
        this.hero.getNavigation().stop();
        this.hero.setRunning(false);
    }

    private void startRunning(Vec3 to) {
        if (!this.hero.getNavigation().moveTo(to.x, to.y, to.z, modifier(RUN_SPEED))) {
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
        if (chasing && (reaches(target) && gap(target) < SLASH_REACH - 0.6D || useSkill(level, target))) {
            halt();
            this.restTicks = 0;
            return;
        }
        Vec3 goal = chasing ? target.position() : this.hero.post();
        boolean there = !chasing && away() < 0.7D;
        // 한두 걸음 거리는 길찾기가 이미 다 온 것으로 치므로 곧장 걸어갑니다
        if (!chasing && !there && away() < 2.0D && this.moveTick < 60) {
            this.hero.getNavigation().stop();
            this.hero.getMoveControl().setWantedPosition(goal.x, goal.y, goal.z, modifier(RUN_SPEED));
            return;
        }
        if (!there && this.moveTick < 200 && (this.moveTick % 8 != 0 || this.hero.getNavigation().moveTo(goal.x, goal.y, goal.z, modifier(RUN_SPEED)))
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
        if (push > 0.0D && !Foes.isBoss(foe)) Foes.fling(foe, this.hero.position(), push, push * 0.45D);
    }

    private static void slow(LivingEntity foe) {
        foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 3, false, false));
    }

    private static void spark(ServerLevel level, LivingEntity foe, int count) {
        level.sendParticles(ParticleTypes.FLAME, foe.getX(), foe.getY() + foe.getBbHeight() * 0.6D, foe.getZ(), count, 0.2D, 0.3D, 0.2D, 0.06D);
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

    private static List<LivingEntity> foes(ServerLevel level, Vec3 at, double radius) {
        return new ArrayList<>(Foes.around(level, at.add(0.0D, -3.0D, 0.0D), radius, 8.0D, true));
    }

    void save(CompoundTag tag) {
        tag.putInt("BloodEclipseIn", Math.max(0, this.eclipseIn));
        tag.putDouble("BloodMoon", this.moon);
    }

    void load(CompoundTag tag) {
        this.eclipseIn = tag.getInt("BloodEclipseIn");
        this.moon = tag.getDouble("BloodMoon");
    }
}
