package changmin.changmin_villager_turret.swallow;

import changmin.changmin_villager_turret.api.Ultimate;
import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 밤제비가 무엇을 할지 정합니다. 서버에서만 움직입니다. */
final class SwallowBrain {

    private static final double RUN_SPEED = 5.4D;
    private static final double KICK_REACH = 2.4D;
    private static final double SPIN_REACH = 3.1D;
    /** 다음 돌진으로 이어 갈 수 있는 틱 */
    private static final int CHAIN_TICK = 14;
    /** 밤사냥의 표식을 새기는 반지름 */
    static final double HUNT_RADIUS = 5.0D;

    private final NightSwallowEntity hero;

    @Nullable
    private SwallowMove move;
    private int moveTick;
    private int restTicks;

    private int knivesIn = 20;
    private int dashIn = 30;
    private int flipIn = 20;
    private int spinIn = 20;
    private int huntIn = 100;

    @Nullable
    private LivingEntity prey;
    /** 이번 돌진으로 적을 처치했는지 */
    private boolean killed;
    private int chain;

    private final List<LivingEntity> marked = new ArrayList<>();
    private final List<LivingEntity> cutOrder = new ArrayList<>();
    private Vec3 huntCenter = Vec3.ZERO;
    private int cuts;
    private int cutLimit;

    SwallowBrain(NightSwallowEntity hero) {
        this.hero = hero;
    }

    Ultimate ultimate() { return new Ultimate(this.huntIn, SwallowConfig.HUNT_COOLDOWN.get() * 20, SwallowConfig.HUNT_LEVEL.get(), "night_swallow"); }

    boolean isFree() { return this.move == null; }

    boolean isUntouchable() {
        if (this.move == SwallowMove.FLIP) return this.moveTick >= this.move.firstBeat() && this.moveTick <= SwallowMove.tick(0.96D);
        return !this.marked.isEmpty();
    }

    // ── 매 틱 ──

    void tick(ServerLevel level) {
        this.knivesIn--;
        this.dashIn--;
        this.flipIn--;
        this.spinIn--;
        this.huntIn--;
        LivingEntity target = this.hero.getTarget();
        if (target != null && !target.isAlive()) target = null;
        if (target != null && !this.hero.isRunning() && this.hero.leap() == null) this.hero.getLookControl().setLookAt(target, 40.0F, 40.0F);
        for (LivingEntity foe : this.marked) if (foe.isAlive()) pin(foe);

        if (this.move != null) act(level, target);
        else if (this.hero.isRunning()) run(target);
        else if (--this.restTicks <= 0) choose(level, target);
    }

    /** 표식이 붙은 적은 터질 때까지 제자리에 묶입니다. 보스는 느려지기만 합니다. */
    private static void pin(LivingEntity foe) {
        if (Foes.isBoss(foe)) {
            foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 3, false, false));
            return;
        }
        Foes.hold(foe);
        Vec3 speed = foe.getDeltaMovement();
        foe.setDeltaMovement(0.0D, Math.min(0.0D, speed.y), 0.0D);
    }

    private void begin(SwallowMove move) {
        this.move = move;
        this.moveTick = 0;
        this.killed = false;
        this.hero.getAnimator().play(move.action);
        switch (move) {
            case HUNT -> this.hero.cry();
            case PASS1, PASS2, PASS3, HURT, DEATH -> {}
            default -> this.hero.shout();
        }
    }

    private void act(ServerLevel level, @Nullable LivingEntity target) {
        int beat = this.move.beat(++this.moveTick);
        if (beat >= 0) release(level, target, beat);
        if (this.move == SwallowMove.SPIN && this.moveTick == SwallowMove.tick(0.18D)) level.broadcastEntityEvent(this.hero, NightSwallowEntity.EVENT_SPIN);
        switch (this.move) {
            case HUNT -> { if (this.moveTick >= SwallowMove.tick(0.9D)) nextPass(level); }
            // 벨수록 빨라집니다
            case PASS1, PASS2, PASS3 -> { if (this.moveTick >= (this.cuts < 3 ? 7 : 6)) nextPass(level); }
            case DASH, RUSH1, RUSH2, RUSH3 -> {
                if (this.killed && this.moveTick >= CHAIN_TICK) {
                    this.killed = false;
                    LivingEntity next = quarry(level);
                    if (next != null && rush(level, next)) return;
                }
                finish();
            }
            default -> finish();
        }
    }

    private void finish() {
        if (this.moveTick < this.move.ticks()) return;
        if (this.move == SwallowMove.FINALE) this.hero.endHunt();
        this.move = null;
        this.chain = 0;
        this.restTicks = 3;
    }

    private void release(ServerLevel level, @Nullable LivingEntity target, int beat) {
        switch (this.move) {
            case KNIVES -> knives(level, target);
            case DASH, RUSH1, RUSH2, RUSH3 -> {
                if (this.prey != null) strike(this.prey, this.hero.dashDamage(), 0.25D);
                sound(HeroSounds.SWALLOW_CUT.get(), 1.0F, 1.0F);
            }
            case FLIP -> {
                if (beat == 1) sound(SoundEvents.PLAYER_SMALL_FALL, 0.8F, 1.2F);
                else kick();
            }
            case SPIN -> spin(level, beat);
            case HUNT -> mark(level);
            case PASS1, PASS2, PASS3 -> cut();
            case FINALE -> burst();
            default -> {}
        }
    }

    // ── 고르기 ──

    private void choose(ServerLevel level, @Nullable LivingEntity target) {
        double away = this.hero.post().subtract(this.hero.position()).horizontalDistance();
        if (target == null) {
            if (this.hero.heroPost().wander(level, 1)) startRunning(this.hero.heroPost().spot());
            return;
        }
        int turretLevel = this.hero.getTurretLevel();
        List<LivingEntity> near = foes(level, this.hero.position(), this.hero.range());
        if (this.huntIn <= 0 && turretLevel >= SwallowConfig.HUNT_LEVEL.get() && (near.size() >= 4 || near.stream().anyMatch(Foes::isBoss))) {
            this.huntIn = SwallowConfig.HUNT_COOLDOWN.get() * 20;
            this.huntCenter = crowd(near);
            begin(SwallowMove.HUNT);
            sound(HeroSounds.SWALLOW_MARK.get(), 1.6F, 1.0F);
            return;
        }
        double gap = this.hero.distanceTo(target) - target.getBbWidth() * 0.5D;
        if (this.flipIn <= 0 && turretLevel >= SwallowConfig.FLIP_LEVEL.get() && gap < KICK_REACH && flip(level, target)) return;
        if (this.spinIn <= 0 && turretLevel >= SwallowConfig.SPIN_LEVEL.get() && foes(level, this.hero.position(), SPIN_REACH - 0.3D).size() >= 2) {
            this.spinIn = SwallowConfig.SPIN_COOLDOWN.get() * 20;
            begin(SwallowMove.SPIN);
            return;
        }
        if (this.dashIn <= 0) {
            LivingEntity next = quarry(level);
            if (next != null && (next.getHealth() <= this.hero.dashDamage() ? rush(level, next) : dash(level, next))) return;
            this.dashIn = 10;
        }
        if (away > leash() && this.hero.distanceTo(target) > 4.0F) {
            startRunning(this.hero.post());
            return;
        }
        // 지킬 자리가 없으면 닿지 않는 적에게 다가갑니다
        if (this.hero.heroPost().isFree() && this.hero.distanceTo(target) > this.hero.range()) {
            startRunning(target.position());
            return;
        }
        if (this.knivesIn <= 0 && this.hero.distanceTo(target) <= this.hero.range() + 2.0D && this.hero.getSensing().hasLineOfSight(target)) {
            this.knivesIn = this.hero.knifeTicks();
            begin(SwallowMove.KNIVES);
        }
    }

    /** 직접 적을 처치했습니다. 스킬 셋이 바로 돌아옵니다. 궁극기는 돌아오지 않고, 밤사냥 중이면 한 번 더 벱니다. */
    void onKill() {
        this.dashIn = 0;
        this.flipIn = 0;
        this.spinIn = 0;
        this.killed = true;
        if (!this.marked.isEmpty()) {
            this.cutLimit = Math.min(SwallowConfig.HUNT_MAX_CUTS.get(), this.cutLimit + 1);
            return;
        }
        this.hero.level().broadcastEntityEvent(this.hero, NightSwallowEntity.EVENT_RESET);
        sound(HeroSounds.SWALLOW_RESET.get(), 1.4F, 1.0F + this.chain * 0.05F);
    }

    // ── 깃털 단검 ──

    private void knives(ServerLevel level, @Nullable LivingEntity target) {
        List<LivingEntity> prey = foes(level, this.hero.position(), this.hero.range() + 2.0D);
        prey.removeIf(foe -> !this.hero.getSensing().hasLineOfSight(foe));
        prey.sort(Comparator.comparingDouble(this.hero::distanceToSqr));
        if (target != null && prey.remove(target)) prey.add(0, target);
        if (prey.isEmpty()) return;
        float yaw = this.hero.yBodyRot * Mth.DEG_TO_RAD;
        for (int i = 0; i < 3; i++) {
            Vec3 hand = this.hero.position().add(-Mth.sin(yaw) * 0.7D + Mth.cos(yaw) * (i - 1) * 0.35D, 1.5D, Mth.cos(yaw) * 0.7D + Mth.sin(yaw) * (i - 1) * 0.35D);
            FeatherKnifeEntity.toss(this.hero, hand, prey.get(i % prey.size()));
        }
        sound(HeroSounds.SWALLOW_KNIVES.get(), 0.9F, 1.0F);
    }

    // ── 제비 걸음과 연속 사냥 ──

    /** 파고들 적: 한 번에 잡을 수 있는 적이 먼저, 다음은 뒤에 숨은 힐러와 멀리서 쏘는 적, 그다음은 먼 적 */
    @Nullable
    private LivingEntity quarry(ServerLevel level) {
        double reach = SwallowConfig.DASH_REACH.get();
        Vec3 post = this.hero.post();
        return foes(level, this.hero.position(), reach).stream()
                .filter(foe -> foe.position().subtract(post).horizontalDistance() < this.hero.range() && this.hero.getSensing().hasLineOfSight(foe))
                .filter(foe -> landing(level, foe) != null)
                .max(Comparator.comparingDouble(foe -> (foe.getHealth() <= this.hero.dashDamage() ? 100.0D : 0.0D) + (isBackline(foe) ? 40.0D : 0.0D)
                        + (this.chain > 0 ? -1.0D : 1.0D) * this.hero.distanceTo(foe))).orElse(null);
    }

    private static boolean isBackline(LivingEntity foe) {
        return foe instanceof RangedAttackMob || foe instanceof changmin.changmin_villager_turret.feature.zombie.healer_zombie.HealerZombieEntity;
    }

    /** 적의 뒤로 돌아가 등을 벱니다. */
    private boolean dash(ServerLevel level, LivingEntity foe) {
        Vec3 to = landing(level, foe);
        if (to == null) return false;
        launch(SwallowMove.DASH, foe, new SwallowLeap(SwallowLeap.Kind.DASH, this.hero.position(), foe.position(), to, 6.6F, SwallowMove.DASH.firstBeat(), 10.0F,
                SwallowLeap.yaw(foe.position().subtract(this.hero.position())), true, level.getGameTime()));
        return true;
    }

    /** 적을 꿰뚫고 지나갑니다. 이어질수록 다른 동작으로 파고듭니다. */
    private boolean rush(ServerLevel level, LivingEntity foe) {
        Vec3 to = landing(level, foe);
        if (to == null) return false;
        SwallowMove rush = new SwallowMove[]{SwallowMove.RUSH1, SwallowMove.RUSH2, SwallowMove.RUSH3}[this.chain % 3];
        float start = rush == SwallowMove.RUSH1 ? 6.4F : rush == SwallowMove.RUSH2 ? 5.0F : 4.6F;
        this.chain++;
        launch(rush, foe, new SwallowLeap(SwallowLeap.Kind.RUSH, this.hero.position(), foe.position(), to, start, rush.firstBeat(), 13.5F,
                SwallowLeap.yaw(foe.position().subtract(this.hero.position())), false, level.getGameTime()));
        return true;
    }

    private void launch(SwallowMove move, LivingEntity foe, SwallowLeap leap) {
        this.prey = foe;
        this.dashIn = SwallowConfig.DASH_COOLDOWN.get() * 20;
        begin(move);
        this.hero.leap(leap);
        sound(HeroSounds.SWALLOW_DASH.get(), 0.9F, 1.0F);
    }

    /** 적을 지나 내려설 자리. 벽이나 낭떠러지이면 더 가까운 자리를 찾고, 없으면 null */
    @Nullable
    private Vec3 landing(ServerLevel level, LivingEntity foe) {
        Vec3 way = foe.position().subtract(this.hero.position()).multiply(1.0D, 0.0D, 1.0D);
        if (way.lengthSqr() < 0.01D) way = this.hero.getForward().multiply(1.0D, 0.0D, 1.0D);
        way = way.normalize();
        for (double far : new double[]{1.5D, 1.1D, 0.8D, -1.0D}) {
            Vec3 at = stand(level, foe.position().add(way.scale(far + Math.signum(far) * foe.getBbWidth() * 0.5D)), foe.position().add(0.0D, 1.0D, 0.0D));
            if (at != null) return at;
        }
        return null;
    }

    /** 그 자리의 땅에 설 수 있으면 그 땅 */
    @Nullable
    private Vec3 stand(ServerLevel level, Vec3 want, Vec3 seenFrom) {
        Vec3 at = Foes.ground(level, want.add(0.0D, 0.6D, 0.0D), this.hero);
        if (Math.abs(at.y - this.hero.getY()) > 4.0D) return null;
        AABB body = this.hero.getType().getDimensions().makeBoundingBox(at.x, at.y + 0.01D, at.z);
        if (!level.noCollision(this.hero, body) || level.noCollision(this.hero, body.move(0.0D, -0.6D, 0.0D)) || level.containsAnyLiquid(body)) return null;
        return level.clip(new ClipContext(seenFrom, at.add(0.0D, 1.0D, 0.0D), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.hero)).getType() == HitResult.Type.MISS ? at : null;
    }

    // ── 공중제비 ──

    /** 파고들어 차고, 뒤로 한 바퀴 돌아 내려앉습니다. */
    private boolean flip(ServerLevel level, LivingEntity foe) {
        Vec3 here = this.hero.position(), way = foe.position().subtract(here).multiply(1.0D, 0.0D, 1.0D);
        double far = way.length();
        way = far < 0.1D ? this.hero.getForward().multiply(1.0D, 0.0D, 1.0D).normalize() : way.scale(1.0D / far);
        Vec3 to = null;
        for (double back : new double[]{3.0D, 2.0D, 1.0D, 0.0D}) if (to == null) to = stand(level, here.subtract(way.scale(back)), here.add(0.0D, 1.0D, 0.0D));
        if (to == null) return false;
        Vec3 kick = here.add(way.scale(Math.max(0.0D, far - 0.9D - foe.getBbWidth() * 0.5D)));
        this.prey = foe;
        this.flipIn = SwallowConfig.FLIP_COOLDOWN.get() * 20;
        begin(SwallowMove.FLIP);
        this.hero.leap(new SwallowLeap(SwallowLeap.Kind.FLIP, here, kick, to, 4.0F, SwallowMove.FLIP.firstBeat(), SwallowMove.tick(0.96D), SwallowLeap.yaw(way), false, level.getGameTime()));
        return true;
    }

    private void kick() {
        if (this.prey != null && this.prey.isAlive() && this.prey.distanceTo(this.hero) < KICK_REACH + 1.5D) {
            strike(this.prey, this.hero.flipDamage(), 0.7D);
        }
        sound(HeroSounds.SWALLOW_KICK.get(), 1.0F, 1.0F);
    }

    // ── 꼬리 베기 ──

    private void spin(ServerLevel level, int beat) {
        for (LivingEntity foe : foes(level, this.hero.position(), SPIN_REACH)) strike(foe, this.hero.spinDamage(), beat == 0 ? 0.1D : 0.55D);
        sound(HeroSounds.SWALLOW_SPIN.get(), 1.2F, 1.0F + beat * 0.12F);
    }

    // ── 밤사냥 ──

    private void mark(ServerLevel level) {
        this.marked.clear();
        this.cutOrder.clear();
        this.cuts = 0;
        this.cutLimit = SwallowConfig.HUNT_CUTS.get();
        List<LivingEntity> near = foes(level, this.hero.position(), this.hero.range() + 2.0D);
        if (!near.isEmpty()) this.huntCenter = Foes.ground(level, crowd(near).add(0.0D, 0.5D, 0.0D), this.hero);
        foes(level, this.huntCenter, HUNT_RADIUS).stream().sorted(Comparator.comparing((LivingEntity foe) -> !Foes.isBoss(foe)).thenComparingDouble(foe -> foe.distanceToSqr(this.huntCenter)))
                .limit(SwallowConfig.HUNT_MARKS.get()).forEach(this.marked::add);
        if (this.marked.isEmpty()) return;
        this.hero.mark(this.huntCenter, this.marked.stream().mapToInt(LivingEntity::getId).toArray());
    }

    /** 다음 적으로: 가장 적게 벤 적 가운데 가장 먼 적. 다 베었으면 멈춰 섭니다. */
    private void nextPass(ServerLevel level) {
        LivingEntity next = this.cuts >= this.cutLimit ? null : this.marked.stream().filter(LivingEntity::isAlive)
                .min(Comparator.comparingLong((LivingEntity foe) -> this.cutOrder.stream().filter(foe::equals).count()).thenComparingDouble(foe -> -foe.distanceToSqr(this.hero))).orElse(null);
        if (next == null) {
            finale(level);
            return;
        }
        Vec3 here = this.hero.position(), to = landing(level, next);
        if (to == null) to = here;
        this.prey = next;
        this.cutOrder.add(next);
        SwallowMove pass = new SwallowMove[]{SwallowMove.PASS1, SwallowMove.PASS2, SwallowMove.PASS3}[this.cuts++ % 3];
        begin(pass);
        this.hero.leap(new SwallowLeap(SwallowLeap.Kind.PASS, here, next.position(), to, 2.0F, pass.firstBeat(), 8.0F,
                SwallowLeap.yaw(next.position().subtract(here)), false, level.getGameTime()));
        sound(HeroSounds.SWALLOW_DASH.get(), 0.5F, 1.2F);
    }

    private void cut() {
        if (this.prey != null) strike(this.prey, SwallowConfig.HUNT_CUT_DAMAGE.get() * this.hero.huntPower(), 0.0D);
        sound(HeroSounds.SWALLOW_CUT.get(), 0.9F, 1.0F + this.cuts * 0.04F);
    }

    /** 적을 등지고 미끄러져 멈춥니다. */
    private void finale(ServerLevel level) {
        Vec3 here = this.hero.position(), out = here.subtract(this.huntCenter).multiply(1.0D, 0.0D, 1.0D);
        out = out.lengthSqr() < 0.01D ? this.hero.getForward().multiply(1.0D, 0.0D, 1.0D).normalize() : out.normalize();
        Vec3 to = null;
        for (double far : new double[]{2.6D, 1.6D, 0.8D, 0.0D}) if (to == null) to = stand(level, here.add(out.scale(far)), here.add(0.0D, 1.0D, 0.0D));
        if (to == null) to = here;
        begin(SwallowMove.FINALE);
        this.hero.leap(new SwallowLeap(SwallowLeap.Kind.FINALE, here, here.lerp(to, 0.6D), to, 0.5F, 3.0F, 10.0F, SwallowLeap.yaw(out), false, level.getGameTime()));
    }

    private void burst() {
        List<LivingEntity> all = new ArrayList<>(this.marked);
        this.hero.level().broadcastEntityEvent(this.hero, NightSwallowEntity.EVENT_BURST);
        for (LivingEntity foe : all) {
            if (!foe.isAlive()) continue;
            Foes.hurt(foe, this.hero, this.hero, SwallowConfig.HUNT_BURST_DAMAGE.get() * this.hero.huntPower());
            if (!Foes.isBoss(foe)) Foes.fling(foe, this.huntCenter, 0.5D, 0.45D);
        }
        this.marked.clear();
        this.hero.endHunt();
        sound(HeroSounds.SWALLOW_HUNT_END.get(), 2.0F, 1.0F);
    }

    // ── 다니기 ──

    /** 뛰어가는 자리 */
    private Vec3 goal = Vec3.ZERO;

    private void startRunning(Vec3 to) {
        if (!this.hero.getNavigation().moveTo(to.x, to.y, to.z, modifier(RUN_SPEED * this.hero.heroPost().pace()))) return;
        this.goal = to;
        this.hero.setRunning(true);
        this.moveTick = 0;
    }

    private void run(@Nullable LivingEntity target) {
        double away = this.hero.post().subtract(this.hero.position()).horizontalDistance();
        double left = this.goal.subtract(this.hero.position()).horizontalDistance();
        boolean engaged = target != null && away < leash() && this.hero.distanceTo(target) < this.hero.range();
        this.moveTick++;
        // 한두 걸음 거리는 길찾기가 이미 다 온 것으로 치므로 곧장 걸어갑니다
        if (left > 0.7D && left < 2.0D && !engaged && this.moveTick < 60) {
            this.hero.getNavigation().stop();
            this.hero.getMoveControl().setWantedPosition(this.goal.x, this.goal.y, this.goal.z, modifier(RUN_SPEED * this.hero.heroPost().pace()));
            return;
        }
        if (this.moveTick < 200 && left > 0.7D && !engaged && !this.hero.getNavigation().isDone()) return;
        this.hero.getNavigation().stop();
        this.hero.setRunning(false);
        this.restTicks = left > 1.2D && !engaged ? 20 : 2;
    }

    // ── 보조 ──

    private void strike(LivingEntity foe, double damage, double push) {
        if (!Foes.isEnemy(foe)) return;
        Vec3 from = this.hero.position();
        Foes.hurt(foe, this.hero, this.hero, damage);
        if (push > 0.0D && !Foes.isBoss(foe)) Foes.fling(foe, from, push, push * 0.4D);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.hero.playSound(sound, volume, pitch);
    }

    /** 적과 싸우면서 제자리를 벗어나 있어도 되는 거리 */
    private double leash() { return this.hero.heroPost().leash(); }

    /** 이 속도(블록/초)로 움직이게 하는 길찾기 배율. 땅의 마찰을 거꾸로 푼 값입니다. */
    private static double modifier(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / 20.0D * (1.0D - 0.546D) / 0.98D);
    }

    /** 적이 가장 많이 모인 자리. 보스가 있으면 보스 둘레 */
    private static Vec3 crowd(List<LivingEntity> foes) {
        Vec3 best = foes.get(0).position();
        double most = -1.0D;
        for (LivingEntity foe : foes) {
            List<LivingEntity> close = foes.stream().filter(other -> other.distanceToSqr(foe) < 25.0D).toList();
            double score = close.size() + (Foes.isBoss(foe) ? 6.0D : 0.0D);
            if (score <= most) continue;
            most = score;
            best = close.stream().map(LivingEntity::position).reduce(Vec3.ZERO, Vec3::add).scale(1.0D / close.size());
        }
        return best;
    }

    private static List<LivingEntity> foes(ServerLevel level, Vec3 at, double radius) {
        return new ArrayList<>(Foes.around(level, at.add(0.0D, -3.0D, 0.0D), radius, 8.0D, true));
    }

    void save(CompoundTag tag) {
        tag.putInt("SwallowHuntIn", Math.max(0, this.huntIn));
    }

    void load(CompoundTag tag) {
        this.huntIn = tag.getInt("SwallowHuntIn");
    }
}
