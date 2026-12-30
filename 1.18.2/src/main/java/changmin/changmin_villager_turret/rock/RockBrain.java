package changmin.changmin_villager_turret.rock;

import changmin.changmin_villager_turret.api.Ultimate;
import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** 바우가 무엇을 할지 정합니다. 서버에서만 움직입니다. */
final class RockBrain {

    private static final double WALK_SPEED = 5.0D;
    /** 이보다 멀리 가야 하고 이만큼 둘레에 적이 없을 때만 돌 물결을 탑니다. */
    private static final double SURF_FAR = 3.0D;
    private static final double SURF_CLEAR = 4.0D;
    private static final double SLAM_REACH = 7.0D;
    private static final double BUILD_REACH = 7.0D;
    /** 돌탑은 겨눈 적보다 이만큼 뒤에 세웁니다. */
    private static final double BUILD_BEHIND = 2.6D;
    /** 바위가 올라오는 자리까지의 거리 */
    private static final double BOULDER_AHEAD = 1.9D;
    private static final double RIDGE_NEAR = 9.0D;
    private static final int RIDGE_FOES = 4;
    /** 돌 다섯의 크기. 마지막 돌이 가장 큽니다. */
    private static final float[] STONES = {0.62F, 0.8F, 1.0F, 1.25F, 1.55F};
    private static final double LAST_STONE = 1.8D;

    private final RockKidEntity hero;

    @Nullable
    private RockMove move;
    private int moveTick;
    private int restTicks;

    private int stoneIn;
    private int slamIn = 40;
    private int cairnIn = 30;
    private int boulderIn = 60;
    private int ridgeIn = 100;

    @Nullable
    private LivingEntity prey;
    /** 이번 스킬이 겨눈 땅과 그쪽 */
    private Vec3 aim = Vec3.ZERO;
    private float aimYaw;
    @Nullable
    private RockRidgeEntity ridge;

    RockBrain(RockKidEntity hero) {
        this.hero = hero;
    }

    Ultimate ultimate() { return new Ultimate(this.ridgeIn, this.hero.cooldown(RockConfig.RIDGE_COOLDOWN.get()), RockConfig.RIDGE_LEVEL.get(), "rock_kid"); }

    boolean isFree() { return this.move == null; }

    // ── 매 틱 ──

    void tick(ServerLevel level) {
        this.stoneIn--;
        this.slamIn--;
        this.cairnIn--;
        this.boulderIn--;
        this.ridgeIn--;
        LivingEntity target = this.hero.getTarget();
        if (target != null && !target.isAlive()) target = null;
        if (this.move != null && this.move != RockMove.HURT) this.hero.getLookControl().setLookAt(this.aim.x, this.aim.y, this.aim.z, 50.0F, 40.0F);
        else if (target != null && !this.hero.isRunning()) this.hero.getLookControl().setLookAt(target, 40.0F, 40.0F);

        if (this.move != null) act(level, target);
        else if (this.hero.isRunning()) run(level, target);
        else if (--this.restTicks <= 0) choose(level, target);
    }

    private void begin(RockMove move, Vec3 aim) {
        halt();
        this.move = move;
        this.moveTick = 0;
        this.aim = aim;
        this.aimYaw = yaw(aim.subtract(this.hero.position()));
        this.hero.getAnimator().play(move.action);
        switch (move) {
            case RIDGE -> this.hero.cry();
            case BUILD, HURT, DEATH -> {}
            default -> this.hero.shout();
        }
    }

    private void act(ServerLevel level, @Nullable LivingEntity target) {
        if (this.move == RockMove.THROW) {
            if (this.prey == null || !this.prey.isAlive()) this.prey = target;
            if (this.prey != null) this.aim = RockStoneEntity.chest(this.prey);
        }
        int beat = this.move.beat(++this.moveTick);
        if (beat >= 0) release(level, beat);
        if (this.moveTick < this.move.ticks()) return;
        if (this.move == RockMove.THROW) this.stoneIn = RockConfig.STONE_TICKS.get();
        this.move = null;
        this.restTicks = 1;
    }

    private void release(ServerLevel level, int beat) {
        switch (this.move) {
            case THROW -> hurl(level, beat);
            case SLAM -> {
                if (beat == 0) {
                    level.broadcastEntityEvent(this.hero, RockKidEntity.EVENT_FIST);
                    sound(SoundEvents.STONE_BREAK, 0.8F, 0.5F);
                } else RockUpheavalEntity.burst(this.hero, this.aim);
            }
            case BUILD -> {
                RockCairnEntity.raise(this.hero, this.aim, this.aimYaw);
                sound(HeroSounds.ROCK_CAIRN.get(), 1.2F, 1.0F);
            }
            case ROLL -> {
                if (beat == 0) RockBoulderEntity.lift(this.hero, ahead(level), this.aimYaw);
            }
            case RIDGE -> raiseRidge(level);
            default -> {}
        }
    }

    // ── 고르기 ──

    private void choose(ServerLevel level, @Nullable LivingEntity target) {
        if (this.hero.isPerched()) {
            if (target != null && !(this.cairnIn <= 0 && canBuild() && build(level, target)) && sees(target, this.hero.range() + 3.0D) && this.stoneIn <= 0) throwAt(target);
            return;
        }
        double away = away();
        if (target == null) {
            if (this.hero.heroPost().wander(level, 1)) startRunning(level, this.hero.heroPost().spot());
            return;
        }
        if (useSkill(level, target)) return;
        if (sees(target, this.hero.range())) {
            if (this.stoneIn <= 0) throwAt(target);
        } else if (canChase(target)) startRunning(level, target.position());
        else if (away > 1.2D) startRunning(level, this.hero.post());
    }

    private boolean useSkill(ServerLevel level, LivingEntity target) {
        if (this.ridgeIn <= 0 && this.hero.getTurretLevel() >= RockConfig.RIDGE_LEVEL.get()) {
            if (ridge(level)) return true;
            this.ridgeIn = 10;
        }
        List<RockCairnEntity> cairns = RockCairnEntity.of(this.hero);
        if (this.slamIn <= 0 && !cairns.isEmpty()) {
            // 돌탑 쪽으로 튕겨 보낼 수 있는 적부터
            for (LivingEntity foe : foes(level, this.hero.position(), SLAM_REACH)) {
                if (!sees(foe, SLAM_REACH) || !Foes.isBoss(foe) && RockCairnEntity.behind(this.hero, foe) == null) continue;
                slam(level, foe);
                return true;
            }
        }
        // 돌탑을 터뜨릴 기술이 곧 준비될 때 세웁니다
        if (this.cairnIn <= 0 && canBuild() && Math.min(this.slamIn, this.boulderIn) < 40) {
            if (build(level, target)) return true;
            this.cairnIn = 10;
        }
        if (this.boulderIn <= 0 && this.hero.getTurretLevel() >= RockConfig.BOULDER_LEVEL.get()) {
            if (roll(level, target)) return true;
            this.boulderIn = 6;
        }
        if (this.slamIn <= 0 && sees(target, SLAM_REACH) && (cairns.isEmpty() && this.cairnIn > 60 || !canBuild() || gap(target) < 2.5D)) {
            slam(level, target);
            return true;
        }
        return false;
    }

    private boolean canBuild() { return this.hero.getTurretLevel() >= RockConfig.CAIRN_LEVEL.get(); }

    private double away() {
        return this.hero.post().subtract(this.hero.position()).horizontalDistance();
    }

    private boolean sees(LivingEntity foe, double reach) {
        return gap(foe) < reach && this.hero.getSensing().hasLineOfSight(foe);
    }

    private double gap(LivingEntity foe) {
        return foe.position().subtract(this.hero.position()).horizontalDistance() - foe.getBbWidth() * 0.5D;
    }

    private boolean canChase(LivingEntity foe) {
        return foe.position().subtract(this.hero.post()).horizontalDistance() < leash() + this.hero.range() - 1.0D;
    }

    // ── 돌팔매 ──

    private void throwAt(LivingEntity foe) {
        this.prey = foe;
        begin(RockMove.THROW, RockStoneEntity.chest(foe));
    }

    private void hurl(ServerLevel level, int index) {
        if (this.prey == null || !this.prey.isAlive()) return;
        Vec3 way = flat(this.prey.position().subtract(this.hero.position()));
        double side = index == 4 ? 0.0D : index % 2 == 0 ? -0.27D : 0.27D;
        Vec3 hand = this.hero.position().add(way.scale(0.9D)).add(-way.z * side, 1.3D, way.x * side);
        RockStoneEntity.hurl(this.hero, hand, this.prey, STONES[index], this.hero.stoneDamage() * (index == 4 ? LAST_STONE : 1.0D));
        level.broadcastEntityEvent(this.hero, RockKidEntity.EVENT_THROW);
        sound(HeroSounds.ROCK_THROW.get(), 1.0F, 1.05F - index * 0.05F);
    }

    // ── 땅 튕기기 ──

    private void slam(ServerLevel level, LivingEntity foe) {
        this.slamIn = this.hero.cooldown(RockConfig.SLAM_COOLDOWN.get());
        begin(RockMove.SLAM, Foes.ground(level, foe.position().add(0.0D, 0.3D, 0.0D), this.hero));
    }

    // ── 돌탑 세우기 ──

    /** 적의 바로 뒤에 세웁니다. 자리가 없으면 조금 가까이, 그래도 없으면 옆으로 비켜서 찾습니다. */
    private boolean build(ServerLevel level, LivingEntity foe) {
        if (!sees(foe, BUILD_REACH + (this.hero.isPerched() ? 4.0D : 0.0D))) return false;
        Vec3 way = flat(foe.position().subtract(this.hero.position()));
        for (double turn : new double[]{0.0D, 0.6D, -0.6D}) for (double far : new double[]{BUILD_BEHIND, 1.6D}) {
            Vec3 at = stand(level, foe.position().add(way.yRot((float) turn).scale(far + foe.getBbWidth() * 0.5D)));
            if (at == null) continue;
            this.cairnIn = this.hero.cooldown(RockConfig.CAIRN_COOLDOWN.get());
            begin(RockMove.BUILD, at);
            return true;
        }
        return false;
    }

    // ── 구르는 바위 ──

    /** 둘 이상이 한 줄로 서 있거나, 보스나 돌탑이 길 위에 있으면 굴립니다. */
    private boolean roll(ServerLevel level, LivingEntity target) {
        double reach = RockConfig.BOULDER_REACH.get(), most = 1.9D;
        Vec3 here = this.hero.position(), best = null;
        List<LivingEntity> near = foes(level, here, reach);
        near.removeIf(foe -> gap(foe) < 1.0D || !this.hero.getSensing().hasLineOfSight(foe) || Math.abs(foe.getY() - here.y) > 2.5D);
        List<RockCairnEntity> cairns = RockCairnEntity.of(this.hero);
        for (LivingEntity foe : near) {
            Vec3 way = flat(foe.position().subtract(here));
            double score = foe == target ? 0.2D : 0.0D;
            for (LivingEntity other : near) if (inWay(here, way, other.position(), other.getBbWidth() * 0.5D + 1.0D, reach)) score += Foes.isBoss(other) ? 2.0D : 1.0D;
            for (RockCairnEntity cairn : cairns) if (cairn.age() > RockCairnEntity.RISE_TICKS - 10 && inWay(here, way, cairn.position(), 1.1D, reach)) score += 1.0D;
            if (score <= most) continue;
            most = score;
            best = foe.position();
        }
        if (best == null) return false;
        Vec3 start = Foes.ground(level, here.add(flat(best.subtract(here)).scale(BOULDER_AHEAD)).add(0.0D, 0.6D, 0.0D), this.hero);
        if (Math.abs(start.y - here.y) > 1.1D || !level.noCollision(this.hero, AABB.ofSize(start.add(0.0D, 1.0D, 0.0D), 1.2D, 1.4D, 1.2D))) return false;
        this.boulderIn = this.hero.cooldown(RockConfig.BOULDER_COOLDOWN.get());
        begin(RockMove.ROLL, best);
        return true;
    }

    private static boolean inWay(Vec3 here, Vec3 way, Vec3 at, double wide, double reach) {
        Vec3 to = at.subtract(here);
        double ahead = to.x * way.x + to.z * way.z;
        return ahead > 1.0D && ahead < reach && Math.abs(to.x * way.z - to.z * way.x) < wide;
    }

    private Vec3 ahead(ServerLevel level) {
        return Foes.ground(level, this.hero.position().add(Vec3.directionFromRotation(0.0F, this.aimYaw).scale(BOULDER_AHEAD)).add(0.0D, 0.6D, 0.0D), this.hero);
    }

    // ── 산줄기 ──

    /** 적이 넷 이상 몰려오거나 보스가 가까이 오면, 가장 많이 있는 쪽을 막습니다. */
    private boolean ridge(ServerLevel level) {
        Vec3 here = this.hero.position(), sum = Vec3.ZERO;
        int count = 0;
        boolean boss = false;
        for (LivingEntity foe : foes(level, here, RIDGE_NEAR)) {
            if (!this.hero.getSensing().hasLineOfSight(foe)) continue;
            count++;
            boolean big = Foes.isBoss(foe);
            boss |= big;
            sum = sum.add(flat(foe.position().subtract(here)).scale(big ? 4.0D : 1.0D));
        }
        if (count < RIDGE_FOES && !boss) return false;
        this.ridgeIn = this.hero.cooldown(RockConfig.RIDGE_COOLDOWN.get());
        begin(RockMove.RIDGE, here.add(flat(sum).scale(5.0D)).add(0.0D, 1.0D, 0.0D));
        return true;
    }

    private void raiseRidge(ServerLevel level) {
        Vec3 here = Foes.ground(level, this.hero.position().add(0.0D, 0.3D, 0.0D), this.hero);
        int stand = this.hero.ridgeTicks();
        boolean room = level.noCollision(this.hero, this.hero.getBoundingBox().expandTowards(0.0D, 4.0D, 0.0D));
        // 머리 위가 막혀 있으면 앞에 세우고 땅에 남습니다
        Vec3 at = room ? here : here.add(Vec3.directionFromRotation(0.0F, this.aimYaw).scale(2.5D));
        this.ridge = RockRidgeEntity.raise(this.hero, at, this.aimYaw, stand);
        if (room) this.hero.perch(here, stand);
    }

    /** 쓰러졌습니다. 딛고 있던 산도 가라앉습니다. */
    void stop() {
        this.move = null;
        this.hero.stepDown();
        if (this.ridge != null) this.ridge.sink();
    }

    // ── 다니기 ──

    private void halt() {
        this.hero.getNavigation().stop();
        this.hero.setRunning(false);
        this.hero.setSurfing(false);
    }

    private void startRunning(ServerLevel level, Vec3 to) {
        boolean surf = !this.hero.isAmbling() && to.subtract(this.hero.position()).horizontalDistance() > SURF_FAR && foes(level, this.hero.position(), SURF_CLEAR).isEmpty();
        if (!this.hero.getNavigation().moveTo(to.x, to.y, to.z, modifier(surf ? RockConfig.SURF_SPEED.get() : WALK_SPEED * this.hero.heroPost().pace()))) {
            this.restTicks = 10;
            return;
        }
        this.hero.setRunning(true);
        this.hero.setSurfing(surf);
        if (surf) sound(HeroSounds.ROCK_SURF.get(), 1.0F, 1.0F);
        this.moveTick = 0;
    }

    /** 던질 만큼 다가갈 때까지 쫓아가고, 적이 없으면 제자리로 돌아갑니다. */
    private void run(ServerLevel level, @Nullable LivingEntity target) {
        this.moveTick++;
        if (target != null && sees(target, this.hero.range() - 1.0D)) {
            halt();
            this.restTicks = 0;
            return;
        }
        boolean chasing = target != null && canChase(target);
        double left = this.hero.heroPost().left();
        Vec3 goal = chasing ? target.position() : this.hero.heroPost().spot();
        boolean there = !chasing && left < 0.7D;
        if (this.hero.isSurfing()) {
            if (this.moveTick % 5 == 0) sound(SoundEvents.GRAVEL_STEP, 0.9F, 0.6F);
            if (goal.subtract(this.hero.position()).horizontalDistance() < 1.6D || !foes(level, this.hero.position(), SURF_CLEAR - 1.0D).isEmpty()) this.hero.setSurfing(false);
        }
        double speed = modifier(this.hero.isSurfing() ? RockConfig.SURF_SPEED.get() : WALK_SPEED * this.hero.heroPost().pace());
        // 한두 걸음 거리는 길찾기가 이미 다 온 것으로 치므로 곧장 걸어갑니다
        if (!chasing && !there && left < 2.0D && this.moveTick < 60) {
            this.hero.getNavigation().stop();
            this.hero.getMoveControl().setWantedPosition(goal.x, goal.y, goal.z, speed);
            return;
        }
        if (!there && this.moveTick < 200 && (this.moveTick % 8 != 0 || this.hero.getNavigation().moveTo(goal.x, goal.y, goal.z, speed))
                && !(this.hero.getNavigation().isDone() && this.moveTick % 8 > 2)) return;
        halt();
        this.restTicks = there ? 2 : 10;
    }

    // ── 보조 ──

    /** 그 자리에 돌탑을 세울 수 있으면 그 땅 */
    @Nullable
    private Vec3 stand(ServerLevel level, Vec3 want) {
        Vec3 at = Foes.ground(level, want.add(0.0D, 0.6D, 0.0D), this.hero);
        if (Math.abs(at.y - want.y) > 3.0D) return null;
        AABB body = RockEntities.CAIRN.get().getDimensions().makeBoundingBox(at.x, at.y + 0.01D, at.z);
        if (!level.noCollision(this.hero, body) || level.noCollision(this.hero, body.move(0.0D, -0.6D, 0.0D)) || level.containsAnyLiquid(body)) return null;
        return level.clip(new ClipContext(this.hero.getEyePosition(), at.add(0.0D, 1.0D, 0.0D), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.hero)).getType() == HitResult.Type.MISS ? at : null;
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.hero.playSound(sound, volume, pitch);
    }

    static float yaw(Vec3 way) {
        return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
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
        tag.putInt("RockRidgeIn", Math.max(0, this.ridgeIn));
    }

    void load(CompoundTag tag) {
        this.ridgeIn = tag.getInt("RockRidgeIn");
    }
}
