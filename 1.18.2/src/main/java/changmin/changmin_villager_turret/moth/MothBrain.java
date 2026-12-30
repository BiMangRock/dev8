package changmin.changmin_villager_turret.moth;

import changmin.changmin_villager_turret.api.Ultimate;
import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.combat.carry.CarryMode;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 나방 마녀가 무엇을 할지 정합니다. 서버에서만 움직입니다. 기술은 내려서 쓰고, 옮겨 갈 때만 지팡이에 앉아 납니다. */
final class MothBrain {

    private static final double FLIGHT_SPEED = 4.4D;
    private static final double LEASH = 5.0D;
    /** 날아서 옮겨 갈 만한 가장 짧은 거리 */
    private static final double WORTH_FLYING = 2.5D;
    private static final int FLIGHT_LIMIT = 200;
    private static final double LANTERN_REACH = 6.0D;
    private static final double POWDER_REACH = 7.5D;
    /** 사슬이 이만큼(틱) 남으면 다른 기술을 시작하지 않고 잡아당길 때를 기다립니다. */
    private static final int PULL_WAIT = 30;

    private final MothWitchEntity witch;

    @Nullable
    private MothMove move;
    private int moveTick;
    private int restTicks;

    private int mothsIn = 20;
    private int lanternIn = 60;
    private int powderIn = 40;
    private int cocoonIn = 60;
    private int chainIn = 60;
    private int moonIn = 60;
    /** 다음에 자리를 옮길 때까지 */
    private int flitIn = 200;
    private int flightTicks;

    @Nullable
    private Vec3 goal;
    @Nullable
    private Vec3 spot;
    @Nullable
    private LivingEntity ward;
    /** 지금 쥐고 있는 사슬 */
    @Nullable
    private MothChainEntity chain;
    /** 사슬을 던질 적 */
    @Nullable
    private LivingEntity prey;

    MothBrain(MothWitchEntity witch) {
        this.witch = witch;
    }

    Ultimate ultimate() { return new Ultimate(this.moonIn, MothConfig.MOON_COOLDOWN.get() * 20, MothConfig.MOON_LEVEL.get(), "moth_witch"); }

    // ── 매 틱 ──

    void tick(ServerLevel level) {
        this.mothsIn--;
        this.lanternIn--;
        this.powderIn--;
        this.cocoonIn--;
        this.chainIn--;
        this.moonIn--;
        this.flitIn--;
        LivingEntity target = this.witch.getTarget();
        if (target != null && !target.isAlive()) target = null;
        if (target != null && !this.witch.isFlying()) this.witch.getLookControl().setLookAt(target, 30.0F, 30.0F);

        if (this.move != null) act(level, target);
        else if (this.witch.isFlying()) fly();
        else if (--this.restTicks <= 0) choose(level, target);
    }

    private void begin(MothMove move) {
        this.move = move;
        this.moveTick = 0;
        this.witch.getAnimator().play(move.action);
        switch (move) {
            case MOON -> this.witch.cry();
            case PULL, TAKEOFF, LAND, HURT, DEATH -> {}
            default -> this.witch.shout();
        }
    }

    private void act(ServerLevel level, @Nullable LivingEntity target) {
        int beat = this.move.beat(++this.moveTick);
        if (this.move == MothMove.POWDER && this.moveTick == UnitAnimator.TRANSITION_TICKS) MothPowderEntity.spread(this.witch);
        if (beat >= 0) release(level, target, beat);
        if (this.moveTick < this.move.ticks()) return;
        if (this.move == MothMove.LAND) this.flitIn = 160 + this.witch.getRandom().nextInt(120);
        this.move = null;
        this.restTicks = 4;
    }

    private void release(ServerLevel level, @Nullable LivingEntity target, int beat) {
        switch (this.move) {
            case MOTHS -> {
                if (beat < 3) smallMoths(level, target, beat);
                else bigMoth(target);
            }
            case LANTERN -> { if (this.spot != null) MothLanternEntity.raise(this.witch, this.spot); }
            case POWDER -> powder(level, beat);
            case COCOON -> { if (this.ward != null && this.ward.isAlive()) MothCocoonEntity.wrap(this.witch, this.ward); }
            case CHAIN -> {
                if (this.prey == null || !this.prey.isAlive()) return;
                this.chain = MothChainEntity.cast(this.witch, this.prey);
                this.mothsIn = 0;
            }
            case MOON -> {
                // 주문을 외는 동안 적이 걸어온 만큼 자리를 다시 잡습니다
                List<LivingEntity> near = foes(level, this.witch.range());
                if (!near.isEmpty()) this.spot = Foes.ground(level, crowd(near, MothMoonEntity.RADIUS * 0.8D), this.witch);
                if (this.spot != null) MothMoonEntity.rise(this.witch, this.spot);
            }
            case TAKEOFF -> depart();
            case LAND -> this.witch.playSound(SoundEvents.AMETHYST_BLOCK_STEP, 1.0F, 1.2F);
            default -> {}
        }
    }

    // ── 고르기 ──

    private void choose(ServerLevel level, @Nullable LivingEntity target) {
        int turretLevel = this.witch.getTurretLevel();
        double away = flat(this.witch.post().subtract(this.witch.position()));
        if (away > leash() + 2.0D && take(this.witch.post())) return;

        if (target == null) {
            if (away > WORTH_FLYING && this.flitIn < 100 && take(this.witch.post())) return;
            if (this.flitIn <= 0) flit(level, null);
            return;
        }
        if (this.chain != null && this.chain.bound() == null) this.chain = null;
        // 사슬이 풀릴 때에 맞춰 잡아당깁니다
        if (this.chain != null && this.chain.left() <= MothMove.PULL_BEAT + 2 && this.chain.left() > 4) {
            begin(MothMove.PULL);
            return;
        }
        if (this.chain != null && this.chain.left() <= PULL_WAIT) return;
        List<LivingEntity> near = foes(level, this.witch.range());
        if (this.moonIn <= 0 && turretLevel >= MothConfig.MOON_LEVEL.get() && (near.size() >= 4 || near.stream().anyMatch(Foes::isBoss))) {
            this.spot = Foes.ground(level, crowd(near, MothMoonEntity.RADIUS * 0.8D), this.witch);
            this.moonIn = MothConfig.MOON_COOLDOWN.get() * 20;
            begin(MothMove.MOON);
            return;
        }
        if (this.cocoonIn <= 0 && turretLevel >= MothConfig.COCOON_LEVEL.get()) {
            this.ward = needy(level);
            if (this.ward != null) {
                this.cocoonIn = MothConfig.COCOON_COOLDOWN.get() * 20;
                begin(MothMove.COCOON);
                return;
            }
            this.cocoonIn = 10;
        }
        if (this.chainIn <= 0 && turretLevel >= MothConfig.CHAIN_LEVEL.get()) {
            this.prey = worthBinding(near);
            if (this.prey != null) {
                this.chainIn = MothConfig.CHAIN_COOLDOWN.get() * 20;
                this.witch.getLookControl().setLookAt(this.prey, 60.0F, 30.0F);
                begin(MothMove.CHAIN);
                return;
            }
            this.chainIn = 10;
        }
        if (this.powderIn <= 0 && turretLevel >= MothConfig.POWDER_LEVEL.get()) {
            long close = near.stream().filter(foe -> this.witch.distanceTo(foe) < POWDER_REACH - 1.0F && !MothSleep.isAsleep(foe)).count();
            if (close >= 2 || close == 1 && this.witch.distanceTo(target) < 3.5F) {
                this.powderIn = MothConfig.POWDER_COOLDOWN.get() * 20;
                begin(MothMove.POWDER);
                return;
            }
        }
        if (this.lanternIn <= 0 && near.size() >= 3) {
            Vec3 way = crowd(near, 4.0D).subtract(this.witch.position()).multiply(1.0D, 0.0D, 1.0D);
            double distance = Math.max(0.1D, way.length());
            this.spot = Foes.ground(level, this.witch.position().add(way.scale(Mth.clamp(distance, 3.0D, LANTERN_REACH) / distance)), this.witch);
            this.lanternIn = MothConfig.LANTERN_COOLDOWN.get() * 20;
            begin(MothMove.LANTERN);
            return;
        }
        // 적이 바짝 붙으면 일찍, 아니면 가끔 자리를 옮깁니다
        if (this.chain == null && (this.flitIn <= 0 || this.flitIn < 100 && this.witch.distanceTo(target) < 3.0F) && flit(level, target)) return;
        if (this.mothsIn <= 0 && this.witch.distanceTo(target) <= this.witch.range() + 3.0D && this.witch.getSensing().hasLineOfSight(target)) {
            this.mothsIn = MothConfig.MOTH_TICKS.get();
            begin(MothMove.MOTHS);
        }
    }

    // ── 빛나방 ──

    private void smallMoths(ServerLevel level, @Nullable LivingEntity target, int beat) {
        List<LivingEntity> prey = foes(level, this.witch.range() + 2.0D);
        prey.removeIf(foe -> !this.witch.getSensing().hasLineOfSight(foe));
        prey.sort(Comparator.comparingDouble(this.witch::distanceToSqr));
        if (target != null && prey.remove(target)) prey.add(0, target);
        if (prey.isEmpty()) return;
        // 묶인 적이 있으면 모두 그 적에게 보냅니다
        LivingEntity bound = this.chain == null ? null : this.chain.bound();
        if (bound != null && prey.contains(bound)) prey = List.of(bound);
        int count = this.witch.mothCount();
        for (int i = beat; i < count; i += 3) {
            MothShotEntity.small(this.witch, front(0.7D, 1.4D), prey.get(i % prey.size()), (i - (count - 1) / 2.0D) * 0.7D);
        }
        this.witch.playSound(HeroSounds.MOTH_MOTHS.get(), 0.7F, 1.0F);
    }

    private void bigMoth(@Nullable LivingEntity target) {
        if (this.chain != null && this.chain.bound() != null) target = this.chain.bound();
        Vec3 from = front(0.6D, 1.3D);
        // 바짝 붙은 적에게도 엉뚱한 쪽으로 날지 않게 몸 한가운데에서 겨눕니다
        Vec3 way = target == null ? front(2.0D, 1.3D).subtract(from) : MothShotEntity.chest(target).subtract(this.witch.position().add(0.0D, 1.3D, 0.0D));
        MothShotEntity.big(this.witch, from, way);
        this.witch.playSound(HeroSounds.MOTH_BIG_MOTH.get(), 1.2F, 1.0F);
    }

    // ── 잠가루 ──

    /** 앞쪽 부채꼴의 적을 재웁니다. 두 번 부치지만 잠드는 시간은 더해지지 않습니다. */
    private void powder(ServerLevel level, int beat) {
        float yaw = this.witch.yBodyRot * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0D, Mth.cos(yaw));
        for (LivingEntity foe : foes(level, POWDER_REACH)) {
            Vec3 way = foe.position().subtract(this.witch.position()).multiply(1.0D, 0.0D, 1.0D);
            if (way.length() < 1.5D || way.normalize().dot(forward) > 0.35D) MothSleep.lull(foe, this.witch.sleepSeconds());
        }
        if (beat == 0) this.witch.playSound(HeroSounds.MOTH_POWDER.get(), 1.4F, 1.0F);
    }

    // ── 달실 사슬 ──

    /** 묶을 만한 적: 보스, 아니면 닿는 거리에서 체력이 가장 많이 남은 적 */
    @Nullable
    private LivingEntity worthBinding(List<LivingEntity> near) {
        return near.stream().filter(foe -> this.witch.distanceTo(foe) <= MothConfig.CHAIN_RANGE.get() && (Foes.isBoss(foe) || foe.getHealth() >= 15.0F))
                .filter(foe -> !MothChainEntity.isBound(foe) && this.witch.getSensing().hasLineOfSight(foe))
                .max(Comparator.comparingDouble(foe -> (Foes.isBoss(foe) ? 1.0E6D : 0.0D) + foe.getHealth())).orElse(null);
    }

    // ── 고치 ──

    /** 고치가 필요한 아군: 다친 아군 가운데 체력이 가장 적게 남은 쪽. 자기 자신도 됩니다. */
    @Nullable
    private LivingEntity needy(ServerLevel level) {
        return Foes.around(level, this.witch.position().add(0.0D, -3.0D, 0.0D), this.witch.range(), 8.0D, false).stream()
                .filter(ally -> ally.getHealth() < ally.getMaxHealth() * 0.7F && !MothCocoonEntity.isWrapped(ally))
                .filter(ally -> !Foes.around(level, ally.position(), 6.0D, 3.0D, true).isEmpty())
                .min(Comparator.comparingDouble(ally -> ally.getHealth() / ally.getMaxHealth())).orElse(null);
    }

    // ── 날기 ──

    /** 그 자리로 갈 수 있으면 지팡이에 올라탑니다. */
    private boolean take(Vec3 to) {
        Path path = this.witch.getNavigation().createPath(to.x, to.y, to.z, 1);
        if (path == null || !path.canReach() && flat(to.subtract(this.witch.position())) < 24.0D) return false;
        this.goal = to;
        this.flightTicks = 0;
        this.witch.setFlying(true);
        begin(MothMove.TAKEOFF);
        this.witch.playSound(SoundEvents.PHANTOM_FLAP, 1.0F, 1.3F);
        this.witch.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.5F);
        return true;
    }

    /** 제자리 둘레의 다른 곳을 골라 날아갑니다. 싸우는 중이면 적과 8칸쯤 떨어진 곳을 좋아합니다. */
    private boolean flit(ServerLevel level, @Nullable LivingEntity target) {
        this.flitIn = 60;
        Vec3 post = this.witch.post();
        double reach = target == null ? Math.min(4.0D, leash()) : leash();
        List<Vec3> spots = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            double angle = this.witch.getRandom().nextDouble() * Math.PI * 2.0D, far = reach * (0.4D + 0.6D * this.witch.getRandom().nextDouble());
            Vec3 at = Foes.ground(level, post.add(Math.cos(angle) * far, 1.0D, Math.sin(angle) * far), this.witch);
            if (Math.abs(at.y - post.y) < 3.0D && flat(at.subtract(this.witch.position())) > WORTH_FLYING) spots.add(at);
        }
        if (target != null) spots.sort(Comparator.comparingDouble(at -> Math.abs(at.distanceTo(target.position()) - 8.0D)));
        for (int i = 0; i < Math.min(3, spots.size()); i++) if (take(spots.get(i))) return true;
        return false;
    }

    private void depart() {
        if (this.goal != null) this.witch.getNavigation().moveTo(this.goal.x, this.goal.y, this.goal.z, modifier(FLIGHT_SPEED));
    }

    private void fly() {
        double left = this.goal == null ? 0.0D : flat(this.goal.subtract(this.witch.position()));
        if (left > 0.8D && ++this.flightTicks < FLIGHT_LIMIT) {
            if (this.witch.getNavigation().isDone() && this.flightTicks % 10 == 0) depart();
            if (!this.witch.getNavigation().isDone() || this.flightTicks % 40 != 0) return;
        }
        this.goal = null;
        this.witch.getNavigation().stop();
        this.witch.setFlying(false);
        begin(MothMove.LAND);
    }

    // ── 보조 ──

    /** 싸우면서 제자리를 벗어날 수 있는 거리 */
    private double leash() {
        return CarryMode.isOn(this.witch) ? LEASH + CarryMode.range(this.witch) : LEASH;
    }

    /** 이 속도(블록/초)로 움직이게 하는 길찾기 배율. 땅의 마찰을 거꾸로 푼 값입니다. */
    private static double modifier(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / 20.0D * (1.0D - 0.546D) / 0.98D);
    }

    private Vec3 front(double far, double up) {
        float yaw = this.witch.yBodyRot * Mth.DEG_TO_RAD;
        return this.witch.position().add(-Mth.sin(yaw) * far, up, Mth.cos(yaw) * far);
    }

    /** 적이 가장 많이 모인 자리 */
    private static Vec3 crowd(List<LivingEntity> foes, double radius) {
        Vec3 best = foes.get(0).position();
        double most = -1.0D;
        for (LivingEntity foe : foes) {
            double score = Foes.isBoss(foe) ? 4.0D : 0.0D;
            Vec3 middle = Vec3.ZERO;
            int count = 0;
            for (LivingEntity other : foes) {
                if (other.distanceToSqr(foe) > radius * radius) continue;
                middle = middle.add(other.position());
                count++;
            }
            if (score + count <= most) continue;
            most = score + count;
            best = middle.scale(1.0D / count);
        }
        return best;
    }

    private List<LivingEntity> foes(ServerLevel level, double radius) {
        return new ArrayList<>(Foes.around(level, this.witch.position().add(0.0D, -3.0D, 0.0D), radius, 8.0D, true));
    }

    private static double flat(Vec3 way) {
        return way.horizontalDistance();
    }

    void save(CompoundTag tag) {
        tag.putInt("MothMoonIn", Math.max(0, this.moonIn));
    }

    void load(CompoundTag tag) {
        this.moonIn = tag.getInt("MothMoonIn");
    }
}
