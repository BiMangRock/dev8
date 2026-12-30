package changmin.changmin_villager_turret.dawn;

import net.minecraft.util.RandomSource;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 여명의 스킬이 화면에 남기는 것: 날아가는 해, 돌기둥과 바늘, 장막, 하루해, 터지는 빛. 화면 쪽에서만 채워지고 그리는 일은 client 패키지가 합니다.
 * 때는 모두 이 몸의 tickCount로 적습니다. 도안의 길이는 16칸 = 1블록이고, 앞은 -z, 오른쪽은 +x입니다.
 */
public final class DawnShow {

    /** 날려 보내는 것: 작은 해, 큰 해, 초승달 햇살, 장막의 빛 조각 */
    public enum Kind { ORB, BIG, MOON, SHARD }

    /** 흩어지는 조각 하나. at에서 speed(블록/초)로 떠나 life(초) 뒤에 사라집니다. */
    public record Bit(Vec3 at, Vec3 speed, double drop, int colour, double size, int from, double life) {

        /** 떠난 뒤 t초가 흘렀을 때의 자리 */
        public Vec3 at(double t) {
            return this.at.add(this.speed.scale((1.0D - Math.exp(-1.6D * t)) / 1.6D)).add(0.0D, -this.drop * t * t / 2.0D, 0.0D);
        }
    }

    /** 허공에 퍼지는 고리. size는 지름(블록) */
    public record Hoop(Vec3 at, Vec3 way, double size, int from, double life) {}

    /** 둥글게 부푸는 빛 돔과 튀어 나가는 작은 해들. size는 반지름(블록) */
    public record Dome(Vec3 at, double size, int count, int from, double life) {}

    /** 땅을 훑고 퍼지는 빛 알갱이. size는 반지름(블록) */
    public record Surge(Vec3 at, double size, int from, double life) {}

    /** 터렛이 받는 한낮의 햇볕 */
    public record Noon(int turret, int from, int end) {}

    /** 적을 따라 날아가는 빛 하나 */
    public final class Flight {

        public final Kind kind;
        public final Vec3 from;
        public final Vec3 bend;
        public final int start;
        public final int ticks;
        private final int foe;
        private final Vec3 offset;
        private Vec3 to;

        private Flight(Kind kind, Vec3 from, Entity foe, Vec3 offset, Vec3 bend, int start, int ticks) {
            this.kind = kind;
            this.from = from;
            this.foe = foe.getId();
            this.offset = offset;
            this.bend = bend;
            this.start = start;
            this.ticks = ticks;
            this.to = foe.position().add(0.0D, foe.getBbHeight() * 0.6D, 0.0D).add(offset);
        }

        public double progress(float partialTick) { return (now() + partialTick - this.start) / (double) this.ticks; }

        public Vec3 target(float partialTick) {
            Entity foe = DawnShow.this.hero.level().getEntity(this.foe);
            if (foe != null && foe.isAlive()) this.to = foe.getPosition(partialTick).add(0.0D, foe.getBbHeight() * 0.6D, 0.0D).add(this.offset);
            return this.to;
        }

        public Vec3 at(double k, float partialTick) {
            return this.from.lerp(target(partialTick), k).add(this.bend.scale(Math.sin(Math.PI * k)));
        }
    }

    public static final double SWEEP_FROM = 0.62D;
    public static final double SWEEP_TO = 1.02D;
    private static final double SPAN = 1.45D;
    public static final double DIAL_REACH = 66.0D;
    public static final int STONES = 9;
    public static final double PLANT = 0.34D;
    public static final double BOOM = 2.98D;

    private static final int[] GOLD = {0xFFE68A, 0xFFD04E, 0xFFFFFF, 0xFFB03A};
    private static final int[] ROSE = {0xFFA278, 0xFFD860, 0xFFFFFF, 0xEE8474};
    private static final int[] DUST = {0xF6EEDA, 0xFFFFFF, 0xD8DFF4};
    private static final int NEVER = -1000;

    private final DawnMageEntity hero;
    private final RandomSource random = RandomSource.create();

    public final List<Bit> bits = new ArrayList<>();
    public final List<Hoop> hoops = new ArrayList<>();
    public final List<Dome> domes = new ArrayList<>();
    public final List<Surge> surges = new ArrayList<>();
    public final List<Flight> flights = new ArrayList<>();
    public final List<Noon> noons = new ArrayList<>();
    /** 장막이 받아 낸 자리와 받은 때 */
    public final List<Vec3> caught = new ArrayList<>();
    public final List<Integer> caughtAt = new ArrayList<>();

    @Nullable
    private DawnMove skill;
    private int skillAt = NEVER;
    public float yaw;
    public Vec3 stage = Vec3.ZERO;
    /** 하루해가 떨어질 자리. 도중에 바뀌면 before에서 부드럽게 옮겨 갑니다. */
    private Vec3 spot = Vec3.ZERO;
    /** 지팡이 안의 해가 지금 있는 자리. 그릴 때마다 적어 둡니다. */
    @Nullable
    public Vec3 orb;

    DawnShow(DawnMageEntity hero) {
        this.hero = hero;
    }

    static void put(CompoundTag tag, String key, Vec3 at) {
        tag.putDouble(key + "x", at.x);
        tag.putDouble(key + "y", at.y);
        tag.putDouble(key + "z", at.z);
    }

    static Vec3 get(CompoundTag tag, String key) {
        return new Vec3(tag.getDouble(key + "x"), tag.getDouble(key + "y"), tag.getDouble(key + "z"));
    }

    private int now() { return this.hero.tickCount; }

    boolean isBusy() {
        return this.skill != null || !this.flights.isEmpty() || !this.domes.isEmpty() || !this.surges.isEmpty() || !this.hoops.isEmpty() || !this.noons.isEmpty();
    }

    /** 바늘이 가리키는 쪽. 오른쪽이 +이고 앞이 0입니다. t는 동작의 시각(초) */
    public static double needle(double t) {
        double k = Mth.clamp((t - SWEEP_FROM) / (SWEEP_TO - SWEEP_FROM), 0.0D, 1.0D);
        return SPAN - 2.0D * SPAN * k * k * (3.0D - 2.0D * k);
    }

    /** 바늘이 이 쪽을 지나는 때(초) */
    public static double needleTime(double angle) {
        for (double t = SWEEP_FROM; t < SWEEP_TO; t += 0.004D) if (needle(t) <= angle) return t;
        return SWEEP_TO;
    }

    public static double stone(int index) { return 1.5D - index * 3.0D / (STONES - 1); }

    /** 지금 보여 줄 기술의 시각(초). 그 기술이 아니면 -1 */
    private double time(DawnMove move, float partialTick) {
        return this.skill == move ? (now() + partialTick - this.skillAt - DawnMove.tick(0.0D)) / 20.0D : -1.0D;
    }

    public double dial(float partialTick) { return time(DawnMove.DIAL, partialTick); }
    public double veil(float partialTick) { return time(DawnMove.VEIL, partialTick); }
    public double leap(float partialTick) { return time(DawnMove.LEAP, partialTick); }
    public double day(float partialTick) { return time(DawnMove.DAY, partialTick); }

    /** 서 있던 자리에서 본 도안의 자리(16칸 = 1블록)를 월드의 자리로 */
    public Vec3 world(double x, double y, double z) {
        double angle = Math.toRadians(this.yaw), s = Math.sin(angle), c = Math.cos(angle);
        return this.stage.add((-c * x + s * z) / 16.0D, y / 16.0D, (-s * x - c * z) / 16.0D);
    }

    /** 하루해가 지나는 길: 등 뒤 땅속에서 떠올라 머리 위를 지나 적들에게 집니다. */
    public Vec3 sun(double t) {
        double noon = Math.PI / 2.0D, a;
        if (t < 1.7D) a = Mth.lerp(1.0D - Math.pow(1.0D - Mth.clamp((t - 0.35D) / 1.35D, 0.0D, 1.0D), 1.7D), -0.42D, noon - 0.12D);
        else if (t < 2.35D) a = noon - 0.12D + 0.24D * (t - 1.7D) / 0.65D;
        else a = Mth.lerp(Math.pow(Mth.clamp((t - 2.35D) / (BOOM - 2.35D), 0.0D, 1.0D), 1.9D), noon + 0.12D, Math.PI - 0.02D);
        double fall = Mth.clamp((t - 2.35D) / (BOOM - 2.35D), 0.0D, 1.0D);
        Vec3 path = world(0.0D, 104.0D * Math.sin(a) + 4.0D, -14.0D + 78.0D * Math.cos(a));
        return path.add(this.spot.add(0.0D, 0.4D, 0.0D).subtract(world(0.0D, 6.0D, -92.0D)).scale(fall * fall * (3.0D - 2.0D * fall)));
    }

    // ── 서버가 알린 것 ──

    void skill(CompoundTag tag) {
        if (tag.isEmpty()) {
            this.skill = null;
            return;
        }
        DawnMove move = DawnMove.values()[tag.getByte("k")];
        // 화면의 시각이 서버보다 조금 늦을 수 있습니다
        int age = (int) Math.max(0L, this.hero.level().getGameTime() - tag.getLong("t"));
        this.spot = get(tag, "s");
        if (move == this.skill && Math.abs(now() - age - this.skillAt) < 12) return;
        // 멀리서 다가온 사람에게 이미 지난 기술을 다시 보이지 않습니다
        if (age > 12) return;
        this.skill = move;
        this.skillAt = now() - age;
        this.yaw = tag.getFloat("y");
        this.stage = get(tag, "a");
        this.caught.clear();
        this.caughtAt.clear();
    }

    void blocked(CompoundTag tag) {
        for (int i = this.caught.size(); i < tag.getInt("n"); i++) {
            Vec3 at = get(tag, "p" + i);
            this.caught.add(at);
            this.caughtAt.add(now());
            sparks(at, 16, 26, GOLD, 1.4D, 0.45D);
            hoop(at, ahead(), 20, 0.4D);
        }
    }

    void thrown(CompoundTag tag) {
        if (tag.isEmpty() || Math.abs(this.hero.level().getGameTime() - tag.getLong("t")) > 8L) return;
        Kind kind = Kind.values()[tag.getByte("k")];
        int[] ids = tag.getIntArray("i"), ticks = tag.getIntArray("n");
        Vec3 tip = this.orb == null || this.orb.distanceToSqr(this.hero.position()) > 36.0D ? this.hero.position().add(0.0D, 1.8D, 0.0D) : this.orb;
        int count = kind == Kind.MOON ? Math.max(14, ids.length) : ids.length;
        for (int i = 0; i < count; i++) {
            Entity foe = this.hero.level().getEntity(ids[i % ids.length]);
            if (foe == null) continue;
            Vec3 way = foe.position().subtract(tip), side = new Vec3(way.z, 0.0D, -way.x).normalize(), offset = Vec3.ZERO, from = tip;
            double j = (i * 5 % 7) / 7.0D - 0.43D;
            Vec3 bend = switch (kind) {
                case ORB -> side.scale(this.random.nextDouble() - 0.5D).add(0.0D, 0.35D, 0.0D);
                case BIG -> new Vec3(0.0D, 0.3D, 0.0D);
                case MOON -> side.scale(j * 3.0D).add(0.0D, 0.6D, 0.0D);
                case SHARD -> side.scale((i % 5 - 2) * 0.35D).add(0.0D, 0.5D, 0.0D);
            };
            if (kind == Kind.MOON && i >= ids.length) offset = side.scale(j * 2.2D).add(this.random.nextDouble() - 0.5D, -0.5D, this.random.nextDouble() - 0.5D);
            if (kind == Kind.SHARD) from = i < this.caught.size() ? this.caught.get(i) : world(0.0D, 20.0D, -22.0D);
            this.flights.add(new Flight(kind, from, foe, offset, bend, now(), ticks[i % ids.length]));
        }
        switch (kind) {
            case ORB -> sparks(tip, 10, 22, GOLD, 1.2D, 0.4D);
            case BIG -> {
                Entity foe = this.hero.level().getEntity(ids[0]);
                Vec3 way = foe == null ? ahead() : foe.position().add(0.0D, 1.0D, 0.0D).subtract(tip).normalize();
                sparks(tip, 22, 34, GOLD, 1.2D, 0.4D);
                hoop(tip.add(way.scale(0.5D)), way, 26, 0.35D);
            }
            case MOON -> {
                sparks(tip, 34, 44, GOLD, 1.8D, 0.5D);
                hoop(tip, ahead().add(0.0D, -0.6D, 0.0D), 36, 0.4D);
            }
            case SHARD -> {
                sparks(world(0.0D, 20.0D, -22.0D), 40, 54, GOLD, 1.8D, 0.6D);
                hoop(world(0.0D, 22.0D, -26.0D), ahead(), 62, 0.4D);
            }
        }
    }

    private void landed(Flight flight) {
        Vec3 at = flight.target(1.0F);
        switch (flight.kind) {
            case ORB -> {
                sparks(at, 20, 34, GOLD, 1.5D, 0.45D);
                hoop(at, at.subtract(flight.from), 20, 0.35D);
            }
            case BIG -> {
                Vec3 floor = Foes.ground(this.hero.level(), at, null);
                double size = DawnConfig.BURST_RADIUS.get();
                sparks(at, 56, 62, ROSE, 2.2D, 0.8D);
                hoop(at, at.subtract(flight.from), 44, 0.4D);
                this.domes.add(new Dome(floor, size, 12, now(), 0.85D));
                this.surges.add(new Surge(floor, size * 1.25D, now(), 0.55D));
            }
            case MOON -> sparks(at, 11, 34, this.random.nextBoolean() ? ROSE : GOLD, 1.7D, 0.5D);
            case SHARD -> {
                sparks(at, 26, 42, ROSE, 1.8D, 0.6D);
                hoop(at, at.subtract(flight.from), 22, 0.4D);
            }
        }
    }

    // ── 움직이는 동안 ──

    void tick() {
        int now = now();
        this.bits.removeIf(bit -> now - bit.from > bit.life * 20.0D);
        this.hoops.removeIf(hoop -> now - hoop.from > hoop.life * 20.0D);
        this.domes.removeIf(dome -> now - dome.from > dome.life * 20.0D);
        this.surges.removeIf(surge -> now - surge.from > surge.life * 20.0D);
        this.noons.removeIf(noon -> now > noon.end);
        for (Flight flight : new ArrayList<>(this.flights)) {
            if (flight.progress(0.0F) >= 1.0D) {
                this.flights.remove(flight);
                landed(flight);
            } else trail(flight);
        }
        if (this.hero.isDeadOrDying()) {
            this.skill = null;
            return;
        }
        if (this.skill != null) {
            double t = time(this.skill, 0.0F);
            switch (this.skill) {
                case DIAL -> dialTick(t);
                case VEIL -> {
                    if (hit(t, 0.24D)) {
                        dust(world(0.0D, 1.0D, -22.0D), 26, 34);
                        sparks(world(0.0D, 4.0D, -22.0D), 24, 34, ROSE, 1.6D, 0.7D);
                    }
                    if (t > 2.2D) this.skill = null;
                }
                case LEAP -> leapTick(t);
                case DAY -> dayTick(t);
                default -> this.skill = null;
            }
        }
        if (this.hero.isRunning() && now % 3 == 0) dust(this.hero.position(), 1, 10);
        else if (now % 4 == 0 && this.orb != null && this.hero.isAlive()) bit(this.orb.add(spread(0.2D)), new Vec3(0.0D, 0.35D, 0.0D), -0.1D, pick(GOLD), 0.8D, 0.7D);
    }

    /** 이번 틱에 그 때를 지났는지 */
    private static boolean hit(double t, double at) { return t >= at && t - 0.05D < at; }

    private void dialTick(double t) {
        if (hit(t, PLANT)) {
            dust(world(4.0D, 1.0D, -6.0D), 16, 26);
            sparks(world(4.0D, 2.0D, -8.0D), 18, 30, GOLD, 1.4D, 0.5D);
            this.surges.add(new Surge(world(0.0D, 0.0D, -4.0D), 3.9D, now(), 0.5D));
        }
        for (int i = 0; i < STONES; i++) {
            Vec3 at = world(Math.sin(stone(i)) * DIAL_REACH, 1.0D, -Math.cos(stone(i)) * DIAL_REACH);
            if (hit(t, PLANT + 0.06D + i * 0.022D)) dust(at, 6, 14);
            if (hit(t, needleTime(stone(i)))) sparks(at.add(0.0D, 1.3D, 0.0D), 7, 20, GOLD, 1.4D, 0.5D);
        }
        if (t > SWEEP_FROM && t < SWEEP_TO) for (int i = 0; i < 10; i++) {
            double a = needle(t - this.random.nextDouble() * 0.05D), far = 18.0D + this.random.nextDouble() * 50.0D;
            bit(world(Math.sin(a) * far, 17.0D, -Math.cos(a) * far), spread(0.6D).add(0.0D, 0.5D, 0.0D), 1.2D, pick(GOLD), 1.6D, 0.5D);
        }
        if (t > 2.5D) this.skill = null;
    }

    private void leapTick(double t) {
        if (hit(t, 0.2D)) dust(this.stage, 22, 30);
        if (hit(t, 1.2D)) dust(this.hero.position(), 18, 24);
        if (t > 0.24D && t < 0.8D) for (int i = 0; i < 3; i++) {
            bit(world(this.random.nextDouble() * 90.0D - 45.0D, this.random.nextDouble() * 20.0D, 24.0D), new Vec3(0.0D, 1.5D + this.random.nextDouble() * 1.5D, 0.0D), 0.0D, ROSE[i & 1], 1.7D, 0.9D);
        }
        if (t > 1.7D) this.skill = null;
    }

    private void dayTick(double t) {
        Vec3 sun = sun(t);
        if (t > 0.45D && t < BOOM) for (int i = 0; i < 3; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0D;
            Vec3 out = world(Math.cos(a), Math.sin(a), 0.0D).subtract(this.stage).scale(16.0D);
            bit(sun.add(out.scale(1.7D)), out.scale(0.6D), 0.0D, pick(i == 0 ? ROSE : GOLD), 2.8D, 0.8D);
        }
        if (t > 0.4D && t < 0.95D) dust(world(this.random.nextDouble() * 50.0D - 25.0D, 1.0D, 58.0D), 2, 18);
        if (hit(t, 1.3D)) shine();
        if (hit(t, BOOM)) {
            Vec3 at = this.spot.add(0.0D, 0.6D, 0.0D);
            double size = DawnConfig.DAY_RADIUS.get();
            sparks(at, 90, 92, ROSE, 3.4D, 1.1D);
            sparks(at, 60, 60, GOLD, 2.6D, 0.9D);
            dust(this.spot, 40, 70);
            hoop(at, ahead(), 110, 0.5D);
            this.domes.add(new Dome(this.spot, size * 1.05D, 12, now(), 1.4D));
            this.domes.add(new Dome(this.spot, size * 0.65D, 8, now() + 2, 1.2D));
            this.surges.add(new Surge(this.spot, size * 1.45D, now(), 0.8D));
            this.surges.add(new Surge(this.spot, size * 0.95D, now() + 2, 0.8D));
        }
        if (t > BOOM + 0.1D && t < 5.0D) {
            bit(this.spot.add(this.random.nextDouble() * 8.0D - 4.0D, 2.5D + this.random.nextDouble() * 2.0D, this.random.nextDouble() * 8.0D - 4.0D), new Vec3(0.0D, -0.3D, 0.0D), 0.2D, pick(this.random.nextBoolean() ? GOLD : ROSE), 1.6D, 1.6D);
        }
        if (t > 5.0D) this.skill = null;
    }

    private void shine() {
        int end = now() + this.hero.noonTicks();
        for (LivingEntity ally : Foes.around(this.hero.level(), this.hero.position(), DawnConfig.NOON_RADIUS.get(), 6.0D, false)) {
            if (!(ally instanceof AbstractTurretEntity) || ally == this.hero) continue;
            this.noons.add(new Noon(ally.getId(), now(), end));
            sparks(ally.position().add(0.0D, 1.0D, 0.0D), 12, 20, GOLD, 1.4D, 0.6D);
        }
    }

    private void trail(Flight flight) {
        double k = flight.progress(0.0F);
        if (k < 0.0D) return;
        int count = flight.kind == Kind.BIG ? 6 : flight.kind == Kind.ORB ? 3 : 1;
        for (int i = 0; i < count; i++) {
            Vec3 at = flight.at(Math.max(0.0D, k - this.random.nextDouble() / flight.ticks), 1.0F);
            bit(at.add(spread(0.15D)), spread(0.35D), 0.0D, pick(flight.kind == Kind.MOON && this.random.nextInt(3) == 0 ? ROSE : GOLD), flight.kind == Kind.BIG ? 2.4D : 1.6D, 0.35D);
        }
    }

    /** 쓰러진 몸이 빛 알갱이로 흩어집니다. */
    void scatter() {
        for (int i = 0; i < 60; i++) {
            Vec3 at = this.hero.position().add(this.random.nextGaussian() * 0.25D, this.random.nextDouble() * 1.5D, this.random.nextGaussian() * 0.25D);
            bit(at, spread(0.5D).add(0.0D, 0.8D + this.random.nextDouble(), 0.0D), -0.5D, pick(i % 3 == 0 ? ROSE : GOLD), 1.6D, 0.9D + this.random.nextDouble() * 0.6D);
        }
    }

    // ── 보조 ──

    private Vec3 ahead() {
        double angle = Math.toRadians(this.hero.yBodyRot);
        return new Vec3(-Math.sin(angle), 0.0D, Math.cos(angle));
    }

    private int pick(int[] colours) { return colours[this.random.nextInt(colours.length)]; }

    private Vec3 spread(double size) {
        return new Vec3(this.random.nextDouble() * 2.0D - 1.0D, this.random.nextDouble() * 2.0D - 1.0D, this.random.nextDouble() * 2.0D - 1.0D).scale(size);
    }

    private void hoop(Vec3 at, Vec3 way, double size, double life) {
        this.hoops.add(new Hoop(at, way.lengthSqr() < 1.0E-4D ? new Vec3(0.0D, 0.0D, 1.0D) : way.normalize(), size / 16.0D, now(), life));
    }

    /** size는 도안의 칸 */
    private void bit(Vec3 at, Vec3 speed, double drop, int colour, double size, double life) {
        this.bits.add(new Bit(at, speed, drop, colour, size, now(), life));
    }

    /** 사방으로 튀는 빛. speed는 도안의 칸/초 */
    private void sparks(Vec3 at, int count, double speed, int[] colours, double size, double life) {
        for (int i = 0; i < count; i++) {
            Vec3 way = new Vec3(this.random.nextGaussian(), this.random.nextGaussian() + 0.4D, this.random.nextGaussian()).normalize();
            bit(at, way.scale(speed / 16.0D * (0.4D + this.random.nextDouble() * 0.8D)), 5.0D, colours[i % colours.length], size * (0.6D + this.random.nextDouble() * 0.8D), life * (0.6D + this.random.nextDouble() * 0.6D));
        }
    }

    private void dust(Vec3 at, int count, double speed) {
        for (int i = 0; i < count; i++) {
            double turn = this.random.nextDouble() * Math.PI * 2.0D, out = speed / 16.0D * (0.3D + this.random.nextDouble() * 0.7D);
            bit(at.add(this.random.nextGaussian() * 0.15D, 0.1D, this.random.nextGaussian() * 0.15D),
                    new Vec3(Math.cos(turn) * out, 0.2D + this.random.nextDouble() * 0.5D, Math.sin(turn) * out), 0.5D, DUST[i % 3], 3.2D * (0.5D + this.random.nextDouble() * 0.7D), 0.4D + this.random.nextDouble() * 0.4D);
        }
    }
}
