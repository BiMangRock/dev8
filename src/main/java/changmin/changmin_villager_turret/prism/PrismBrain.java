package changmin.changmin_villager_turret.prism;

import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.combat.carry.CarryMode;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

/** 프리즘 마법사가 무엇을 할지 정합니다. 서버에서만 움직입니다. */
final class PrismBrain {

    private static final PrismSpell.Kind[] ULTIMATES = {PrismSpell.Kind.CAGE, PrismSpell.Kind.CLONE, PrismSpell.Kind.GAZE};
    private static final double GLIDE_SPEED = 3.6D;
    private static final double LEASH = 5.0D;
    private static final int GLIDE_LIMIT = 160;
    /** 갈 곳이 이보다 가까우면 길을 찾지 않고 곧장 갑니다. */
    private static final double STRAIGHT = 2.0D;
    /** 적이 이보다 가까우면 물러날 자리를 찾습니다. */
    private static final double TOO_CLOSE = 3.0D;
    private static final double BEAM_WIDTH = 0.35D;
    private static final double BEND_REACH = 11.0D;
    private static final int ALL_LIGHTS = 6;
    /** 거울 감옥으로 끌려드는 거리와, 갇힌 적이 움직일 수 있는 반지름 */
    private static final double CAGE_PULL = 4.4D;
    private static final double CAGE_ROOM = 2.1D;
    private static final double CLONE_REACH = 4.2D;

    /** 적 하나에게 남은 빛의 효과. 남은 틱 */
    private static final class Mark {
        int burn;
        int freeze;
        int daze;
    }

    private final PrismMageEntity hero;

    @Nullable
    private PrismMove move;
    private int moveTick;
    private int restTicks;
    @Nullable
    private PrismSpell spell;
    private int spellTick;

    private int splitIn = 60;
    private int prismsIn = 60;
    private int flashIn = 40;
    private int ultimateIn = 100;
    private int driftIn;
    /** 다음에 쓸 궁극기의 차례 */
    private int turn;

    @Nullable
    private LivingEntity prey;
    @Nullable
    private Vec3 goal;
    /** 지금 스킬에 이미 맞은 적 */
    private final Set<LivingEntity> struck = new HashSet<>();
    private final Set<LivingEntity> burst = new HashSet<>();
    private final List<LivingEntity> caged = new ArrayList<>();

    private List<Vec3> prisms = List.of();
    private int prismsLeft;
    private final Map<LivingEntity, Mark> marks = new LinkedHashMap<>();

    PrismBrain(PrismMageEntity hero) {
        this.hero = hero;
    }

    boolean isFree() { return this.move == null; }

    /** 분신으로 갈라져 몸이 없는 동안인지 */
    boolean isAway() {
        return this.move == PrismMove.CLONE && this.moveTick > PrismMove.tick(PrismSpell.CLONE_LEAVE);
    }

    // ── 매 틱 ──

    void tick(ServerLevel level) {
        this.splitIn--;
        this.prismsIn--;
        this.flashIn--;
        this.ultimateIn--;
        this.driftIn--;
        LivingEntity target = this.hero.getTarget();
        if (target != null && !target.isAlive()) target = null;
        tickMarks(level);
        if (this.prismsLeft > 0 && --this.prismsLeft == 0) dropPrisms();
        look(target);

        if (this.spell != null) cast(level);
        if (this.move != null) act();
        else if (this.hero.isRunning()) glide(level, target);
        else if (--this.restTicks <= 0) choose(level, target);
        showMarks();
    }

    private void look(@Nullable LivingEntity target) {
        if (this.hero.isRunning()) return;
        if (this.move != null && this.spell != null && this.spell.kind().ordinal() >= PrismSpell.Kind.CAGE.ordinal()) {
            Vec3 at = this.spell.to();
            if (this.hero.distanceToSqr(at) > 2.0D) this.hero.getLookControl().setLookAt(at.x, at.y + 1.0D, at.z, 40.0F, 40.0F);
        } else if (target != null) this.hero.getLookControl().setLookAt(target, 40.0F, 40.0F);
    }

    private void begin(PrismMove move) {
        this.move = move;
        this.moveTick = 0;
        this.hero.getAnimator().play(move.action);
    }

    private void act() {
        if (++this.moveTick < this.move.ticks()) return;
        if (this.move == PrismMove.CLONE) {
            begin(PrismMove.BURST);
            return;
        }
        this.restTicks = this.move == PrismMove.BEAM ? PrismConfig.BEAM_TICKS.get() : 4;
        this.move = null;
    }

    private void start(ServerLevel level, PrismMove move, PrismSpell.Kind kind, Vec3 to, List<Vec3> points) {
        begin(move);
        this.spell = new PrismSpell(kind, level.getGameTime(), false, this.hero.position(), to, this.hero.getRandom().nextInt(1 << 20), points, new int[0], new int[0]);
        this.spellTick = 0;
        this.struck.clear();
        this.burst.clear();
        this.caged.clear();
        this.hero.showSpell(this.spell);
    }

    /** 지금이 스킬을 시작하고 seconds초가 흐른 틱인지 */
    private boolean at(double seconds) { return this.spellTick == PrismMove.tick(seconds); }

    private boolean between(double from, double to) { return this.spellTick >= PrismMove.tick(from) && this.spellTick < PrismMove.tick(to); }

    /** 쓰고 있는 스킬을 한 틱 진행합니다. */
    private void cast(ServerLevel level) {
        this.spellTick++;
        boolean done = switch (this.spell.kind()) {
            case BEAM -> beam(level);
            case RAYS -> rays(level);
            case SPLIT -> split(level);
            case PRISMS -> setPrisms();
            case FLASH -> flash(level);
            case CAGE -> cage(level);
            case CLONE -> clones(level);
            case GAZE -> gaze(level);
        };
        if (done) this.spell = null;
    }

    // ── 고르기 ──

    private void choose(ServerLevel level, @Nullable LivingEntity target) {
        double away = away();
        if (target == null) {
            if (away > 1.2D) startGliding(this.hero.post());
            return;
        }
        // 분신 궁극기로 적 한가운데에 나타났으면 먼저 제자리로 돌아갑니다
        if (away > leash() + 1.0D) {
            startGliding(this.hero.post());
            return;
        }
        if (useSkill(level, target)) return;
        if (this.driftIn <= 0 && this.hero.distanceTo(target) < TOO_CLOSE && drift(level, target)) return;
        if (canHit(level, target) || !bends(level).isEmpty()) {
            this.prey = target;
            if (this.hero.lights() >= ALL_LIGHTS) start(level, PrismMove.RAYS, PrismSpell.Kind.RAYS, target.position(), List.of());
            else start(level, PrismMove.BEAM, PrismSpell.Kind.BEAM, target.position(), List.of());
            return;
        }
        // 보이지 않거나 멀면 제자리 둘레에서 다가갑니다
        Vec3 post = this.hero.post(), way = target.position().subtract(post);
        double far = Math.min(leash(), way.horizontalDistance() - 5.0D);
        if (far > 1.0D) startGliding(post.add(flat(way).scale(far)));
        else if (away > 1.2D) startGliding(post);
        else this.restTicks = 6;
    }

    private boolean useSkill(ServerLevel level, LivingEntity target) {
        int turretLevel = this.hero.getTurretLevel();
        List<LivingEntity> near = foes(level, this.hero.position(), this.hero.range());
        near.removeIf(foe -> !this.hero.getSensing().hasLineOfSight(foe));
        if (this.ultimateIn <= 0 && turretLevel >= PrismConfig.ULTIMATE_LEVEL.get() && (near.size() >= 4 || near.stream().anyMatch(Foes::isBoss))) {
            ultimate(level, near);
            return true;
        }
        if (this.flashIn <= 0 && turretLevel >= PrismConfig.FLASH_LEVEL.get()) {
            long close = near.stream().filter(foe -> this.hero.distanceTo(foe) < PrismConfig.FLASH_RADIUS.get() - 0.8D).count();
            if (close >= 2 || close == 1 && this.hero.distanceTo(target) < 2.6F) {
                this.flashIn = PrismConfig.FLASH_COOLDOWN.get() * 20;
                start(level, PrismMove.FLASH, PrismSpell.Kind.FLASH, this.hero.position(), List.of());
                sound(SoundEvents.BEACON_ACTIVATE, 0.8F, 1.9F);
                return true;
            }
        }
        if (this.splitIn <= 0 && turretLevel >= PrismConfig.SPLIT_LEVEL.get() && startSplit(level, near)) return true;
        if (this.prismsIn <= 0 && this.prismsLeft <= 0 && turretLevel >= PrismConfig.PRISMS_LEVEL.get() && foes(level, target.position(), 7.0D).size() >= 2) {
            this.prismsIn = (PrismConfig.PRISMS_COOLDOWN.get() + PrismConfig.PRISMS_SECONDS.get()) * 20;
            start(level, PrismMove.CAST, PrismSpell.Kind.PRISMS, target.position(), placePrisms(level, target));
            sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 1.6F);
            return true;
        }
        return false;
    }

    private double away() {
        return this.hero.post().subtract(this.hero.position()).horizontalDistance();
    }

    private boolean canHit(ServerLevel level, LivingEntity foe) {
        return this.hero.distanceTo(foe) <= this.hero.range() + 2.0D && isClear(level, eye(), chest(foe));
    }

    // ── 빛줄기 ──

    private boolean beam(ServerLevel level) {
        if (at(PrismSpell.BEAM_FIRE - 0.4D)) sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.8F);
        if (at(PrismSpell.BEAM_FIRE)) {
            LivingEntity target = this.prey != null && this.prey.isAlive() ? this.prey : this.hero.getTarget();
            Map<LivingEntity, Integer> bends = bends(level);
            if (!bends.isEmpty()) {
                List<Vec3> points = new ArrayList<>(this.prisms);
                bends.forEach((foe, from) -> points.add(reach(level, this.prisms.get(from), chest(foe).subtract(this.prisms.get(from)), this.prisms.get(from).distanceTo(chest(foe)) + 1.4D)));
                this.spell = this.spell.release(points, bends.values().stream().mapToInt(Integer::intValue).toArray(), bends.keySet());
                bends.keySet().forEach(foe -> strike(foe, this.hero.beamDamage() * PrismConfig.BEND_SHARE.get(), 0.15D, this.hero.position()));
                sound(SoundEvents.GLASS_PLACE, 1.0F, 1.7F);
            } else {
                Vec3 way = target == null ? this.hero.getForward() : chest(target).subtract(eye());
                Vec3 end = reach(level, eye(), way, this.hero.range() + 4.0D);
                this.spell = this.spell.release(List.of(end), new int[0], pierce(level, end, 0.5D));
            }
            this.hero.showSpell(this.spell);
            this.hero.setLights(Math.min(ALL_LIGHTS, this.hero.lights() + 1));
            sound(SoundEvents.BEACON_POWER_SELECT, 0.7F, 1.9F);
            sound(SoundEvents.TRIDENT_RETURN, 1.0F, 1.6F);
        }
        if (at(PrismSpell.BEAM_FIRE + 0.25D) && this.spell.via().length == 0) pierce(level, this.spell.points().get(0), 0.5D);
        return at(PrismSpell.BEAM_END);
    }

    /** 빛줄기 위에 있는 적을 모두 꿰뚫습니다. */
    private List<LivingEntity> pierce(ServerLevel level, Vec3 end, double share) {
        List<LivingEntity> hit = inLine(level, eye(), end, BEAM_WIDTH);
        for (LivingEntity foe : hit) strike(foe, this.hero.beamDamage() * share, 0.12D, this.hero.position());
        return hit;
    }

    /** 프리즘에서 꺾여 나갈 빛: 맞힐 적과 프리즘의 번호. 벽 뒤에 숨은 적도 프리즘에서 보이면 맞힙니다. */
    private Map<LivingEntity, Integer> bends(ServerLevel level) {
        Map<LivingEntity, Integer> bends = new LinkedHashMap<>();
        if (this.prisms.isEmpty()) return bends;
        int[] used = new int[this.prisms.size()];
        List<LivingEntity> near = foes(level, this.hero.position(), this.hero.range() + 2.0D);
        near.sort(Comparator.comparingDouble(foe -> Foes.isBoss(foe) ? 0.0D : this.hero.distanceToSqr(foe)));
        for (LivingEntity foe : near) {
            int best = -1;
            for (int i = 0; i < used.length; i++) {
                double far = this.prisms.get(i).distanceTo(chest(foe));
                if (used[i] >= 2 || far > BEND_REACH || !isClear(level, this.prisms.get(i), chest(foe))) continue;
                if (best < 0 || far < this.prisms.get(best).distanceTo(chest(foe))) best = i;
            }
            if (best < 0) continue;
            used[best]++;
            bends.put(foe, best);
        }
        return bends;
    }

    // ── 여섯 갈래 빛 ──

    private boolean rays(ServerLevel level) {
        if (at(0.1D)) sound(SoundEvents.BEACON_ACTIVATE, 0.9F, 1.8F);
        if (at(PrismSpell.RAYS_FIRE)) {
            Vec3 eye = eye();
            double reach = this.hero.range() + 3.0D;
            List<LivingEntity> near = foes(level, this.hero.position(), this.hero.range() + 1.0D);
            near.removeIf(foe -> !isClear(level, eye, chest(foe)));
            near.sort(Comparator.comparingDouble(this.hero::distanceToSqr));
            List<Vec3> ways = new ArrayList<>();
            for (LivingEntity foe : near) {
                Vec3 way = chest(foe).subtract(eye).normalize();
                if (ways.size() < ALL_LIGHTS && ways.stream().allMatch(other -> other.dot(way) < 0.985D)) ways.add(way);
            }
            // 남은 빛은 앞쪽으로 고르게 펼칩니다
            Vec3 ahead = ways.isEmpty() ? this.hero.getForward() : ways.get(0);
            for (int i = 0; ways.size() < ALL_LIGHTS; i++) ways.add(new Vec3(ahead.x, 0.0D, ahead.z).normalize().yRot((float) ((i % 2 == 0 ? 0.32D : -0.32D) * (i / 2 + 1))).add(0.0D, -0.08D, 0.0D));
            List<Vec3> ends = ways.stream().map(way -> reach(level, eye, way, reach)).toList();
            Set<LivingEntity> hit = new HashSet<>();
            for (Vec3 end : ends) hit.addAll(inLine(level, eye, end, BEAM_WIDTH + 0.1D));
            for (LivingEntity foe : hit) strike(foe, this.hero.raysDamage(), 0.7D, this.hero.position());
            this.spell = this.spell.release(ends, new int[0], hit);
            this.hero.showSpell(this.spell);
            this.hero.setLights(0);
            sound(SoundEvents.TRIDENT_THUNDER, 0.4F, 1.9F);
            sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.0F, 1.5F);
            sound(SoundEvents.BEACON_POWER_SELECT, 1.0F, 1.6F);
        }
        return at(PrismSpell.RAYS_END);
    }

    // ── 빛 나누기 ──

    private boolean startSplit(ServerLevel level, List<LivingEntity> near) {
        List<LivingEntity> ahead = new ArrayList<>(near);
        ahead.removeIf(foe -> this.hero.distanceTo(foe) < 3.2F || this.hero.distanceTo(foe) > 9.0F);
        if (ahead.size() < 2 && ahead.stream().noneMatch(Foes::isBoss)) return false;
        Vec3 middle = crowd(ahead, 4.0D), here = this.hero.position();
        Vec3 hold = here.add(flat(middle.subtract(here)).scale(PrismSpell.HOLD_FAR / 16.0D)).add(0.0D, PrismSpell.HOLD_HIGH / 16.0D, 0.0D);
        if (!isClear(level, eye(), hold)) return false;
        this.splitIn = PrismConfig.SPLIT_COOLDOWN.get() * 20;
        start(level, PrismMove.SPLIT, PrismSpell.Kind.SPLIT, hold, List.of());
        sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 1.3F);
        return true;
    }

    /** 적마다 가장 가까운 색이 맞습니다. 빨간빛은 불태우고 파란빛은 얼립니다. */
    private boolean split(ServerLevel level) {
        if (!at(PrismSpell.SPLIT_FIRE + 0.1D)) return at(PrismSpell.SPLIT_END);
        PrismFrame frame = this.spell.frame();
        Vec3 hold = this.spell.to();
        double[] angles = new double[ALL_LIGHTS], best = new double[ALL_LIGHTS];
        for (int i = 0; i < ALL_LIGHTS; i++) angles[i] = PrismSpell.fan(i);
        Arrays.fill(best, Double.MAX_VALUE);
        List<LivingEntity> hit = new ArrayList<>();
        for (LivingEntity foe : foes(level, hold, PrismSpell.FAN_LENGTH / 16.0D)) {
            Vec3 at = frame.local(chest(foe));
            double angle = Math.atan2(at.x, -at.z), far = at.horizontalDistance();
            int colour = Mth.clamp((int) Math.round(angle / PrismSpell.FAN_ANGLE + 2.5D), 0, ALL_LIGHTS - 1);
            if (Math.abs(angle - PrismSpell.fan(colour)) > PrismSpell.FAN_ANGLE * 0.75D || !isClear(level, hold, chest(foe))) continue;
            if (far < best[colour]) {
                best[colour] = far;
                angles[colour] = angle;
            }
            hit.add(foe);
            strike(foe, PrismConfig.SPLIT_DAMAGE.get() * this.hero.splitPower(), colour == 4 ? 0.0D : 0.35D, hold);
            if (colour == 0) mark(foe).burn = ticks(PrismConfig.BURN_SECONDS.get());
            if (colour == 4) freeze(foe);
        }
        List<Vec3> ends = Arrays.stream(angles).mapToObj(a -> reach(level, hold, frame.way(new Vec3(Math.sin(a), -0.05D, -Math.cos(a))), PrismSpell.FAN_LENGTH / 16.0D)).toList();
        this.spell = this.spell.release(ends, new int[0], hit);
        this.hero.showSpell(this.spell);
        sound(SoundEvents.BEACON_POWER_SELECT, 1.0F, 1.8F);
        sound(SoundEvents.GLASS_BREAK, 0.7F, 1.8F);
        return false;
    }

    private void freeze(LivingEntity foe) {
        if (Foes.isBoss(foe)) slow(foe, ticks(PrismConfig.FREEZE_SECONDS.get()), 2);
        else mark(foe).freeze = ticks(PrismConfig.FREEZE_SECONDS.get());
        foe.playSound(SoundEvents.PLAYER_HURT_FREEZE, 1.0F, 1.2F);
    }

    // ── 떠다니는 프리즘 ──

    /** 벽 뒤에 숨은 적이 보이면서 눈에서도 보이는 자리. 없으면 null */
    @Nullable
    private Vec3 peek(ServerLevel level, LivingEntity target) {
        Vec3 eye = eye(), best = null;
        List<LivingEntity> near = foes(level, target.position(), 7.0D);
        double most = 0.0D;
        for (LivingEntity hidden : near) {
            if (isClear(level, eye, chest(hidden))) continue;
            for (int i = 0; i < 48; i++) {
                double angle = i % 16 * Math.PI / 8.0D, far = 2.5D + i / 16 * 1.5D;
                Vec3 at = chest(hidden).add(Math.cos(angle) * far, 0.8D + i / 16 * 0.6D, Math.sin(angle) * far);
                if (!isClear(level, eye, at) || !isClear(level, at, chest(hidden))) continue;
                double score = near.stream().filter(foe -> isClear(level, at, chest(foe))).count() - at.distanceTo(eye) * 0.02D;
                if (score <= most) continue;
                most = score;
                best = at;
            }
            if (best != null) return best;
        }
        return null;
    }

    /** 적의 둘레에 셋을 놓습니다. 빛이 차례로 지나갈 수 있는 자리여야 합니다. */
    private List<Vec3> placePrisms(ServerLevel level, LivingEntity target) {
        Vec3 here = this.hero.position(), before = eye();
        PrismFrame frame = PrismFrame.facing(here, target.position().subtract(here));
        double far = Mth.clamp(this.hero.distanceTo(target), 4.0D, 9.0D) * 16.0D, high = Mth.clamp(target.getY() - here.y, -2.0D, 2.0D) * 16.0D;
        List<Vec3> spots = new ArrayList<>();
        // 숨은 적이 있으면 그 적이 들여다보이는 자리에 첫 프리즘을 놓습니다
        Vec3 peek = peek(level, target);
        if (peek != null) {
            spots.add(peek);
            before = peek;
        }
        for (Vec3 want : List.of(new Vec3(-38.0D, 25.0D + high * 0.5D, -far * 0.5D), new Vec3(-34.0D, 28.0D + high, -far - 22.0D), new Vec3(40.0D, 26.0D + high, -far - 22.0D))) {
            Vec3 way = frame.world(want).subtract(before);
            Vec3 at = reach(level, before, way, way.length() + 0.5D);
            at = at.subtract(way.normalize().scale(0.5D));
            if (spots.size() < 3) spots.add(at);
            before = at;
        }
        return spots;
    }

    private boolean setPrisms() {
        if (!at(PrismSpell.PRISMS_SET)) return false;
        this.prisms = this.spell.points();
        this.prismsLeft = ticks(this.hero.prismsSeconds());
        CompoundTag tag = new CompoundTag();
        tag.put("at", PrismSpell.pack(this.prisms));
        this.hero.showPrisms(tag);
        sound(SoundEvents.GLASS_PLACE, 1.2F, 1.5F);
        return true;
    }

    private void dropPrisms() {
        this.prisms = List.of();
        this.prismsLeft = 0;
        this.hero.showPrisms(new CompoundTag());
        sound(SoundEvents.GLASS_BREAK, 0.6F, 1.7F);
    }

    // ── 눈부신 섬광 ──

    private boolean flash(ServerLevel level) {
        if (!at(PrismSpell.FLASH_POP)) return false;
        for (LivingEntity foe : foes(level, this.hero.position(), PrismConfig.FLASH_RADIUS.get())) {
            if (!isClear(level, eye(), chest(foe))) continue;
            strike(foe, PrismConfig.FLASH_DAMAGE.get(), 0.55D, this.hero.position());
            if (Foes.isBoss(foe)) slow(foe, ticks(this.hero.dazeSeconds()), 1);
            else mark(foe).daze = ticks(this.hero.dazeSeconds());
        }
        sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.6F, 1.3F);
        sound(SoundEvents.AMETHYST_BLOCK_CHIME, 2.0F, 0.9F);
        return true;
    }

    // ── 궁극기 ──

    private void ultimate(ServerLevel level, List<LivingEntity> near) {
        this.ultimateIn = PrismConfig.ULTIMATE_COOLDOWN.get() * 20;
        PrismSpell.Kind kind = ULTIMATES[this.turn % ULTIMATES.length];
        this.turn = (this.turn + 1) % ULTIMATES.length;
        Vec3 here = this.hero.position(), middle = crowd(near, 3.2D), way = middle.subtract(here);
        // 감옥 안에 자기가 갇히지 않을 만큼 떨어뜨립니다
        double least = kind == PrismSpell.Kind.CLONE ? 0.0D : 4.2D;
        if (way.horizontalDistance() < least) middle = here.add(flat(way).scale(least)).add(0.0D, way.y, 0.0D);
        PrismMove move = kind == PrismSpell.Kind.CAGE ? PrismMove.CAGE : kind == PrismSpell.Kind.CLONE ? PrismMove.CLONE : PrismMove.GAZE;
        start(level, move, kind, Foes.ground(level, middle.add(0.0D, 0.5D, 0.0D), this.hero), List.of());
        sound(SoundEvents.BEACON_ACTIVATE, 1.4F, 1.4F);
        sound(SoundEvents.AMETHYST_BLOCK_CHIME, 2.0F, 0.6F);
    }

    /** 유리 감옥에 가두고, 튕길 때마다 빨라지는 빛으로 때린 뒤 통째로 깨뜨립니다. */
    private boolean cage(ServerLevel level) {
        Vec3 middle = this.spell.to();
        if (at(0.5D) || at(0.7D) || at(0.9D)) sound(SoundEvents.GLASS_PLACE, 1.6F, 0.7F + this.spellTick * 0.02F);
        if (this.spellTick >= PrismMove.tick(0.5D) && this.spellTick <= PrismMove.tick(PrismSpell.CAGE_SHUT)) {
            for (LivingEntity foe : foes(level, middle, CAGE_PULL)) if (!this.caged.contains(foe)) this.caged.add(foe);
        }
        if (at(PrismSpell.CAGE_SHUT)) sound(SoundEvents.ANVIL_LAND, 0.5F, 1.7F);
        this.caged.removeIf(foe -> !foe.isAlive());
        for (LivingEntity foe : this.caged) confine(foe, middle, CAGE_ROOM);

        List<PrismSpell.Hop> hops = PrismSpell.hops(this.spell.seed());
        for (int i = 0; i + 1 < hops.size(); i++) if (at(hops.get(i).time())) bounce(level, hops, i);
        if (at(PrismSpell.CAGE_HUSH)) sound(SoundEvents.BEACON_DEACTIVATE, 1.4F, 1.9F);
        if (!at(PrismSpell.CAGE_BREAK)) return false;
        for (LivingEntity foe : foes(level, middle, CAGE_PULL)) strike(foe, PrismConfig.CAGE_BREAK_DAMAGE.get() * this.hero.ultimatePower(), 1.0D, middle);
        soundAt(level, middle, SoundEvents.GLASS_BREAK, 3.0F, 0.6F);
        soundAt(level, middle, SoundEvents.GLASS_BREAK, 3.0F, 1.0F);
        soundAt(level, middle, SoundEvents.GENERIC_EXPLODE, 1.6F, 1.4F);
        return true;
    }

    private void bounce(ServerLevel level, List<PrismSpell.Hop> hops, int i) {
        PrismFrame frame = this.spell.frame();
        Vec3 a = frame.world(hops.get(i).at()), b = frame.world(hops.get(i + 1).at());
        ToIntFunction<LivingEntity> gap = foe -> (int) (100.0D * distance(chest(foe), a, b));
        List<LivingEntity> hit = new ArrayList<>(this.caged);
        hit.removeIf(foe -> gap.applyAsInt(foe) > 70);
        if (hit.isEmpty()) this.caged.stream().min(Comparator.comparingInt(gap)).ifPresent(hit::add);
        for (LivingEntity foe : hit) strike(foe, PrismConfig.CAGE_BOUNCE_DAMAGE.get() * this.hero.ultimatePower(), 0.0D, a);
        soundAt(level, a, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, Math.min(2.0F, 0.8F + i * 0.06F));
    }

    /** 여섯 분신이 둘러싸고 쏜 뒤, 빛을 한데 모으고 하나로 합쳐지며 터집니다. */
    private boolean clones(ServerLevel level) {
        Vec3 middle = this.spell.to();
        double power = this.hero.ultimatePower();
        if (at(PrismSpell.CLONE_LEAVE)) {
            sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.4F, 1.4F);
            sound(SoundEvents.FIREWORK_ROCKET_BLAST, 1.2F, 1.4F);
        }
        // 몸이 보이지 않는 동안 적의 한가운데로 옮겨 둡니다. 설 수 없는 자리면 제자리에서 다시 나타납니다
        if (at(1.0D) && level.noCollision(this.hero, this.hero.getType().getDimensions().makeBoundingBox(middle.x, middle.y + 0.01D, middle.z))) {
            this.hero.getNavigation().stop();
            this.hero.teleportTo(middle.x, middle.y, middle.z);
        }
        List<LivingEntity> near = foes(level, middle, CLONE_REACH);
        if (between(1.0D, PrismSpell.CLONE_JOIN)) for (LivingEntity foe : near) {
            if (this.spellTick >= PrismMove.tick(PrismSpell.CLONE_GATHER)) confine(foe, middle, 1.6D);
            else slow(foe, 6, 3);
        }
        for (int i = 0; i < ALL_LIGHTS; i++) if (at(PrismSpell.CLONE_SHOT + i * PrismSpell.CLONE_SHOT_GAP)) {
            double a = i * Math.PI / 3.0D + Math.PI / 6.0D;
            Vec3 from = this.spell.frame().world(new Vec3(Math.cos(a) * PrismSpell.CLONE_RADIUS, 28.0D, Math.sin(a) * PrismSpell.CLONE_RADIUS));
            Vec3 far = this.spell.frame().world(new Vec3(-Math.cos(a) * 34.0D, 14.0D, -Math.sin(a) * 34.0D));
            Set<LivingEntity> hit = new HashSet<>(inLine(level, from, far, 0.7D));
            if (hit.isEmpty()) near.stream().min(Comparator.comparingDouble(foe -> distance(chest(foe), from, far))).ifPresent(hit::add);
            for (LivingEntity foe : hit) strike(foe, PrismConfig.CLONE_BEAM_DAMAGE.get() * power, 0.0D, from);
            soundAt(level, from, SoundEvents.BEACON_POWER_SELECT, 1.2F, 1.4F + i * 0.1F);
        }
        if (between(PrismSpell.CLONE_GATHER, PrismSpell.CLONE_END) && this.spellTick % 5 == 0) {
            for (LivingEntity foe : near) strike(foe, PrismConfig.CLONE_BEAM_DAMAGE.get() * 0.4D * power, 0.0D, middle);
            soundAt(level, middle, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 0.8F + (this.spellTick - PrismMove.tick(PrismSpell.CLONE_GATHER)) * 0.04F);
        }
        if (!at(PrismSpell.CLONE_JOIN)) return false;
        for (LivingEntity foe : foes(level, middle, CLONE_REACH + 0.6D)) strike(foe, PrismConfig.CLONE_BURST_DAMAGE.get() * power, 1.0D, middle);
        soundAt(level, middle, SoundEvents.GENERIC_EXPLODE, 1.6F, 1.5F);
        soundAt(level, middle, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 2.4F, 1.0F);
        return true;
    }

    /** 하늘의 눈이 땅을 훑고, 지나간 길에 솟은 수정이 차례로 터집니다. */
    private boolean gaze(ServerLevel level) {
        double power = this.hero.ultimatePower(), sweep = PrismSpell.GAZE_END - PrismSpell.GAZE_FIRE;
        if (at(1.36D)) {
            sound(SoundEvents.CONDUIT_ACTIVATE, 2.0F, 1.3F);
            sound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.0F, 1.6F);
        }
        if (between(PrismSpell.GAZE_FIRE + 0.05D, PrismSpell.GAZE_END + 0.1D)) {
            double u = ((this.spellTick - PrismMove.tick(0.0D)) / 20.0D - PrismSpell.GAZE_FIRE) / sweep;
            Vec3 at = this.spell.frame().world(PrismSpell.sweep(u));
            for (LivingEntity foe : foes(level, at, 1.4D)) {
                slow(foe, 40, 2);
                if (this.struck.add(foe)) strike(foe, PrismConfig.GAZE_BEAM_DAMAGE.get() * power, 0.0D, at);
            }
            if (this.spellTick % 3 == 0) soundAt(level, at, SoundEvents.AMETHYST_CLUSTER_PLACE, 1.6F, 0.9F + (float) u * 0.5F);
            if (at(PrismSpell.GAZE_FIRE + 0.05D)) sound(SoundEvents.BEACON_POWER_SELECT, 2.0F, 0.7F);
        }
        for (int i = 0; i <= 8; i++) if (at(PrismSpell.GAZE_BOOM + 0.55D * i / 8.0D)) {
            Vec3 at = this.spell.frame().world(PrismSpell.sweep(i / 8.0D));
            for (LivingEntity foe : foes(level, at, 1.9D)) if (this.burst.add(foe)) strike(foe, PrismConfig.GAZE_CRYSTAL_DAMAGE.get() * power, 0.8D, at);
            soundAt(level, at, SoundEvents.AMETHYST_CLUSTER_BREAK, 2.0F, 0.8F + i * 0.06F);
            soundAt(level, at, SoundEvents.FIREWORK_ROCKET_BLAST, 1.4F, 0.9F + i * 0.05F);
        }
        return at(PrismSpell.GAZE_BOOM + 0.6D);
    }

    /** 가운데에서 room보다 멀어지지 못하게 붙듭니다. 보스는 느려지기만 합니다. */
    private static void confine(LivingEntity foe, Vec3 middle, double room) {
        if (Foes.isBoss(foe)) {
            slow(foe, 6, 3);
            return;
        }
        Vec3 out = foe.position().subtract(middle).multiply(1.0D, 0.0D, 1.0D);
        if (out.length() > room) {
            Vec3 to = middle.add(out.normalize().scale(room));
            Foes.pull(foe, new Vec3(to.x, foe.getY(), to.z), 0.3D, 0.4D);
        } else stop(foe);
    }

    // ── 불타고, 얼고, 헤매는 적 ──

    private Mark mark(LivingEntity foe) {
        return this.marks.computeIfAbsent(foe, key -> new Mark());
    }

    private void tickMarks(ServerLevel level) {
        this.marks.keySet().removeIf(foe -> !foe.isAlive() || foe.level != level);
        for (Map.Entry<LivingEntity, Mark> entry : List.copyOf(this.marks.entrySet())) {
            LivingEntity foe = entry.getKey();
            Mark mark = entry.getValue();
            if (mark.burn > 0 && --mark.burn % 10 == 0) strike(foe, PrismConfig.BURN_DAMAGE.get() * this.hero.splitPower(), 0.0D, foe.position());
            if (mark.freeze > 0) {
                stop(foe);
                if (--mark.freeze == 0) {
                    strike(foe, PrismConfig.SPLIT_DAMAGE.get() * 0.5D * this.hero.splitPower(), 0.0D, foe.position());
                    foe.playSound(SoundEvents.GLASS_BREAK, 1.2F, 1.2F);
                }
            }
            if (mark.daze > 0) {
                mark.daze--;
                wander(foe, mark.daze);
            }
            if (mark.burn <= 0 && mark.freeze <= 0 && mark.daze <= 0) this.marks.remove(foe);
        }
    }

    /** 노리던 상대를 잊고 아무 데로나 걷습니다. */
    private static void wander(LivingEntity foe, int left) {
        if (!(foe instanceof Mob mob)) return;
        mob.setTarget(null);
        if (left % 12 != 0) return;
        double turn = mob.getRandom().nextDouble() * Math.PI * 2.0D;
        mob.getNavigation().moveTo(mob.getX() + Math.cos(turn) * 3.0D, mob.getY(), mob.getZ() + Math.sin(turn) * 3.0D, 0.8D);
    }

    private void showMarks() {
        CompoundTag tag = new CompoundTag();
        if (!this.marks.isEmpty()) {
            tag.putIntArray("b", ids(mark -> mark.burn));
            tag.putIntArray("f", ids(mark -> mark.freeze));
            tag.putIntArray("d", ids(mark -> mark.daze));
        }
        this.hero.showMarks(tag);
    }

    private int[] ids(ToIntFunction<Mark> left) {
        return this.marks.entrySet().stream().filter(entry -> left.applyAsInt(entry.getValue()) > 0).mapToInt(entry -> entry.getKey().getId()).toArray();
    }

    /** 쓰러졌습니다. */
    void stop() {
        this.spell = null;
        this.marks.clear();
        this.prisms = List.of();
        this.prismsLeft = 0;
        this.hero.showPrisms(new CompoundTag());
        this.hero.showMarks(new CompoundTag());
        this.hero.setLights(0);
    }

    // ── 날아가기 ──

    private boolean startGliding(Vec3 to) {
        boolean near = to.subtract(this.hero.position()).horizontalDistance() < STRAIGHT;
        if (!this.hero.getNavigation().moveTo(to.x, to.y, to.z, modifier(GLIDE_SPEED)) && !near) {
            this.restTicks = 10;
            return false;
        }
        this.goal = to;
        this.moveTick = 0;
        this.hero.setRunning(true);
        return true;
    }

    /** 바짝 붙은 적에게서 8칸쯤 떨어진 자리로 물러납니다. */
    private boolean drift(ServerLevel level, LivingEntity target) {
        this.driftIn = 50;
        Vec3 post = this.hero.post(), best = null;
        double least = this.hero.distanceTo(target) + 1.5D, score = Double.MAX_VALUE;
        for (int i = 0; i < 12; i++) {
            double angle = this.hero.getRandom().nextDouble() * Math.PI * 2.0D, far = leash() * (0.3D + 0.7D * this.hero.getRandom().nextDouble());
            Vec3 at = Foes.ground(level, post.add(Math.cos(angle) * far, 1.0D, Math.sin(angle) * far), this.hero);
            double gap = at.distanceTo(target.position());
            if (Math.abs(at.y - post.y) > 3.0D || gap < least || Math.abs(gap - 8.0D) >= score) continue;
            score = Math.abs(gap - 8.0D);
            best = at;
        }
        if (best == null || !startGliding(best)) return false;
        this.driftIn = 120;
        return true;
    }

    private void glide(ServerLevel level, @Nullable LivingEntity target) {
        this.moveTick++;
        double left = this.goal == null ? 0.0D : this.goal.subtract(this.hero.position()).horizontalDistance();
        // 돌아가는 길에 적이 보이면 멈춰 섭니다
        boolean seen = this.driftIn < 60 && this.moveTick > 10 && target != null && away() < leash() + 1.0D && this.hero.distanceTo(target) > TOO_CLOSE && canHit(level, target);
        // 한두 걸음 거리는 길찾기가 이미 다 온 것으로 치므로 곧장 갑니다
        if (!seen && left > 0.6D && left < STRAIGHT && this.moveTick < 60) {
            this.hero.getNavigation().stop();
            this.hero.getMoveControl().setWantedPosition(this.goal.x, this.goal.y, this.goal.z, modifier(GLIDE_SPEED));
            return;
        }
        if (!seen && left > 0.6D && this.moveTick < GLIDE_LIMIT && !this.hero.getNavigation().isDone()) return;
        this.hero.getNavigation().stop();
        this.hero.setRunning(false);
        this.goal = null;
        this.restTicks = 2;
    }

    // ── 보조 ──

    private Vec3 eye() {
        return this.hero.position().add(0.0D, this.hero.getEyeHeight(), 0.0D);
    }

    private boolean isClear(ServerLevel level, Vec3 from, Vec3 to) {
        return clip(level, from, to).getType() == HitResult.Type.MISS;
    }

    private HitResult clip(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.hero));
    }

    /** way 쪽으로 far만큼 뻗은 빛의 끝. 벽에 막히면 거기까지 */
    private Vec3 reach(ServerLevel level, Vec3 from, Vec3 way, double far) {
        return clip(level, from, from.add(way.normalize().scale(far))).getLocation();
    }

    private static List<LivingEntity> inLine(ServerLevel level, Vec3 a, Vec3 b, double width) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(1.0D + width), foe -> {
            AABB body = foe.getBoundingBox().inflate(width);
            return Foes.isEnemy(foe) && (body.contains(a) || body.clip(a, b).isPresent());
        });
    }

    /** 선분 ab에서 떨어진 거리 */
    private static double distance(Vec3 at, Vec3 a, Vec3 b) {
        Vec3 way = b.subtract(a);
        return at.distanceTo(a.add(way.scale(Mth.clamp(at.subtract(a).dot(way) / Math.max(1.0E-6D, way.lengthSqr()), 0.0D, 1.0D))));
    }

    private void strike(LivingEntity foe, double damage, double push, Vec3 from) {
        if (!Foes.isEnemy(foe)) return;
        Foes.hurt(foe, this.hero, this.hero, damage);
        if (push > 0.0D && !Foes.isBoss(foe)) Foes.fling(foe, from, push, push * 0.4D);
        Vec3 at = chest(foe);
        ((ServerLevel) this.hero.level).sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 2, 0.15D, 0.2D, 0.15D, 0.05D);
    }

    private static void stop(LivingEntity foe) {
        Foes.hold(foe);
        Vec3 speed = foe.getDeltaMovement();
        foe.setDeltaMovement(speed.x * 0.4D, Math.min(0.0D, speed.y), speed.z * 0.4D);
    }

    private static void slow(LivingEntity foe, int ticks, int power) {
        foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, power, false, false));
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.hero.playSound(sound, volume, pitch);
    }

    private void soundAt(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, this.hero.getSoundSource(), volume, pitch);
    }

    private static int ticks(double seconds) { return (int) Math.round(seconds * 20.0D); }

    private static Vec3 chest(LivingEntity foe) {
        return foe.position().add(0.0D, foe.getBbHeight() * 0.62D, 0.0D);
    }

    private static Vec3 flat(Vec3 way) {
        Vec3 level = way.multiply(1.0D, 0.0D, 1.0D);
        return level.lengthSqr() < 1.0E-4D ? new Vec3(0.0D, 0.0D, 1.0D) : level.normalize();
    }

    /** 싸우면서 제자리를 벗어날 수 있는 거리 */
    private double leash() {
        return CarryMode.isOn(this.hero) ? LEASH + CarryMode.range(this.hero) : LEASH;
    }

    /** 이 속도(블록/초)로 움직이게 하는 길찾기 배율. 땅의 마찰을 거꾸로 푼 값입니다. */
    private static double modifier(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / 20.0D * (1.0D - 0.546D) / 0.98D);
    }

    /** 적이 가장 많이 모인 자리 */
    private static Vec3 crowd(List<LivingEntity> foes, double radius) {
        Vec3 best = foes.get(0).position();
        double most = -1.0D;
        for (LivingEntity foe : foes) {
            List<LivingEntity> close = foes.stream().filter(other -> other.distanceToSqr(foe) < radius * radius).toList();
            double score = close.size() + (Foes.isBoss(foe) ? 4.0D : 0.0D);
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
        tag.putInt("PrismUltimateIn", Math.max(0, this.ultimateIn));
        tag.putInt("PrismTurn", this.turn);
    }

    void load(CompoundTag tag) {
        this.ultimateIn = tag.getInt("PrismUltimateIn");
        this.turn = tag.getInt("PrismTurn");
    }
}
