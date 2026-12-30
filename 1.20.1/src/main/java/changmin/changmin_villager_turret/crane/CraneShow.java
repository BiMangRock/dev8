package changmin.changmin_villager_turret.crane;

import net.minecraft.util.RandomSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 구름학의 스킬이 화면에 남기는 것: 꽂힌 깃털, 구름, 깃털 왕관, 약점, 회복하는 꽃. 화면 쪽에서만 채워지고 그리는 일은 client 패키지가 합니다.
 * 때는 모두 이 몸의 tickCount로 적습니다. 아직 없으면 아주 먼 옛날입니다.
 */
public final class CraneShow {

    /** 적에게 꽂힌 깃털 하나. 터지기 시작한 때는 gone(꽂혀 있는 동안은 0) */
    public record Quill(int foe, int seat, float yaw, int from, int gone) {}

    /** 흩어지는 조각 하나. at에서 speed(블록/초)로 떠나 life(초) 뒤에 사라집니다. */
    public record Bit(Kind kind, Vec3 at, Vec3 speed, double drop, double size, int from, double life) {

        public enum Kind { MIST, JADE, GOLD }

        /** 떠난 뒤 t초가 흘렀을 때의 자리. 바람에 밀려 차츰 느려집니다. */
        public Vec3 at(double t) {
            return this.at.add(this.speed.scale((1.0D - Math.exp(-2.2D * t)) / 2.2D)).add(0.0D, -this.drop * t * t / 2.0D, 0.0D);
        }
    }

    /** 검끝이 지나간 빛줄기 */
    public record Beam(Vec3 a, Vec3 b, int colour, double width, int from, double life) {}

    /** 꿰뚫린 자리에 퍼지는 고리. size는 지름(블록) */
    public record Hoop(Vec3 at, Vec3 way, double size, int from, double life) {}

    /** 땅을 훑고 퍼지는 구름 물결. size는 반지름(블록) */
    public record Surge(Vec3 at, double size, int from, double life) {}

    public static final int CREST_COUNT = 4;
    private static final int NEVER = -1000;

    private final CloudCraneEntity hero;
    private final RandomSource random = RandomSource.create();

    public final List<Quill> quills = new ArrayList<>();
    public final List<Bit> bits = new ArrayList<>();
    public final List<Beam> beams = new ArrayList<>();
    public final List<Hoop> hoops = new ArrayList<>();
    public final List<Surge> surges = new ArrayList<>();
    /** 기절한 적과 기절한 때 */
    public final Map<Integer, Integer> dizzy = new HashMap<>();

    public int resetAt = NEVER;
    public int guardAt = NEVER;
    /** 학 내림을 시작한 때와 내리꽂을 자리 */
    public int fallAt = NEVER;
    public Vec3 fallTo = Vec3.ZERO;
    public int crownAt = NEVER;
    public int evadeAt = NEVER;
    public Vec3 evadeFrom = Vec3.ZERO;
    public float evadeYaw;

    private int boss = -1;
    private float vitalYaw;
    private Vec3 bossAt = Vec3.ZERO;
    private double bossWide = 1.0D;
    private double bossTall = 2.0D;
    public int vitalAt = NEVER;
    /** 약점마다 찔린 때. 아직이면 NEVER */
    public final int[] pierced = new int[CREST_COUNT];

    public Vec3 bloom = Vec3.ZERO;
    public int bloomAt = NEVER;
    public int bloomEnd = NEVER;

    CraneShow(CloudCraneEntity hero) {
        this.hero = hero;
    }

    private int now() { return this.hero.tickCount; }

    boolean isBusy() {
        return this.boss >= 0 || now() < this.bloomEnd + 20 || now() - this.fallAt < 60 || !this.quills.isEmpty() || !this.beams.isEmpty() || !this.surges.isEmpty();
    }

    /** 몸이 이름표보다 높이 떠 있는 동안인지 */
    public boolean isAloft() {
        int evade = now() - this.evadeAt, fall = now() - this.fallAt;
        return evade > CraneMove.tick(0.24D) && evade < CraneMove.tick(1.62D) || fall > CraneMove.tick(0.2D) && fall < CraneMove.tick(0.98D);
    }

    public boolean hasVitals() { return this.boss >= 0; }

    public boolean isPierced(int index) { return this.pierced[index] != NEVER; }

    /** 약점 하나가 떠 있는 자리. 보스를 따라갑니다. */
    public Vec3 crest(int index, float partialTick) {
        Entity foe = this.hero.level().getEntity(this.boss);
        if (foe != null) {
            this.bossAt = foe.getPosition(partialTick);
            this.bossWide = foe.getBbWidth();
            this.bossTall = foe.getBbHeight();
        }
        Vec3 way = out(index);
        double far = this.bossWide * 0.5D + 1.1D, high = Mth.clamp(this.bossTall * 0.55D, 1.0D, 2.4D) + (index % 2 == 0 ? 0.0D : 0.35D);
        return this.bossAt.add(way.x * far, high, way.z * far);
    }

    /** 약점이 바라보는 바깥쪽 */
    public Vec3 out(int index) {
        double angle = this.vitalYaw + index * Math.PI * 0.5D;
        return new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
    }

    // ── 서버가 알린 것 ──

    void feathers(CompoundTag tag) {
        int[] list = tag.getIntArray("q");
        Map<Integer, Integer> count = new HashMap<>();
        for (int i = 0; i + 1 < list.length; i += 2) count.put(list[i], list[i + 1]);
        for (int i = 0; i < this.quills.size(); i++) {
            Quill quill = this.quills.get(i);
            if (quill.gone == 0 && quill.seat >= count.getOrDefault(quill.foe, 0)) this.quills.set(i, new Quill(quill.foe, quill.seat, quill.yaw, quill.from, now()));
        }
        count.forEach((id, wanted) -> {
            Entity foe = this.hero.level().getEntity(id);
            if (foe == null) return;
            Vec3 way = this.hero.position().subtract(foe.position());
            for (int seat = (int) this.quills.stream().filter(quill -> quill.foe == id && quill.gone == 0).count(); seat < wanted; seat++) {
                this.quills.add(new Quill(id, seat, (float) Math.atan2(way.x, way.z), now(), 0));
            }
        });
        Map<Integer, Integer> before = new HashMap<>(this.dizzy);
        this.dizzy.clear();
        for (int id : tag.getIntArray("s")) this.dizzy.put(id, before.getOrDefault(id, now()));
    }

    void vitals(CompoundTag tag) {
        if (tag.isEmpty()) {
            this.boss = -1;
            return;
        }
        int done = tag.getInt("done");
        if (this.boss < 0) {
            this.vitalAt = now();
            Arrays.fill(this.pierced, NEVER);
            for (int i = 0; i < done; i++) this.pierced[i] = now() - 20;
        }
        this.boss = tag.getInt("boss");
        this.vitalYaw = tag.getFloat("yaw");
        if (done == 0 || isPierced(done - 1)) return;
        this.pierced[done - 1] = now();
        Vec3 at = crest(done - 1, 1.0F), in = out(done - 1).scale(-1.0D);
        burst(at, 26, 3.2D, Bit.Kind.GOLD, 0.1D, 0.7D);
        burst(at, 14, 2.6D, Bit.Kind.JADE, 0.1D, 0.55D);
        lance(at.add(in.scale(-1.2D)), in, this.bossWide + 3.6D, 2.1D);
        CraneFeather.scatter(this.hero.level(), at, 8, 0.25D);
    }

    void bloom(CompoundTag tag) {
        if (tag.isEmpty()) {
            this.bloomEnd = Math.min(this.bloomEnd, now());
            return;
        }
        // 화면의 시각이 서버보다 조금 늦을 수 있습니다
        int age = (int) Math.max(0L, this.hero.level().getGameTime() - tag.getLong("t")), all = tag.getInt("n");
        if (age >= all) return;
        this.bloom = CraneLeap.get(tag, "");
        this.bloomAt = now() - age;
        this.bloomEnd = this.bloomAt + all;
        if (age > 10) return;
        surge(this.bloom, 6.0D, 0.75D);
        burst(this.bloom.add(0.0D, 0.3D, 0.0D), 26, 3.6D, Bit.Kind.JADE, 0.11D, 0.8D);
        burst(this.bloom.add(0.0D, 0.3D, 0.0D), 16, 3.6D, Bit.Kind.GOLD, 0.11D, 0.8D);
    }

    void event(byte event) {
        switch (event) {
            case CloudCraneEntity.EVENT_RESET -> this.resetAt = now();
            case CloudCraneEntity.EVENT_GUARD -> this.guardAt = now();
            case CloudCraneEntity.EVENT_CLASH -> {
                Vec3 way = ahead(), at = this.hero.position().add(way.scale(0.95D)).add(0.0D, 1.6D, 0.0D);
                burst(at, 16, 2.4D, Bit.Kind.GOLD, 0.09D, 0.45D);
                this.hoops.add(new Hoop(at, way, 1.8D, now(), 0.34D));
            }
            case CloudCraneEntity.EVENT_THRUST -> thrust(0.0D, 1.2D, 0.0D);
            case CloudCraneEntity.EVENT_THRUST_UP -> thrust(0.25D, 1.3D, 0.0D);
            case CloudCraneEntity.EVENT_THRUST_DEEP -> thrust(0.0D, 1.7D, 1.0D);
            default -> {}
        }
    }

    private void thrust(double rise, double size, double more) {
        Vec3 way = ahead();
        lance(this.hero.position().add(way.scale(1.0D)).add(0.0D, 1.45D, 0.0D), way.add(0.0D, rise, 0.0D).normalize(), 3.0D + more, size);
    }

    /** 가는 빛줄기 셋과, 꿰뚫린 자리의 고리 둘 */
    private void lance(Vec3 from, Vec3 way, double length, double size) {
        Vec3 side = new Vec3(way.z, 0.0D, -way.x);
        this.beams.add(new Beam(from, from.add(way.scale(length)), 0xFFFFFF, 0.085D, now(), 0.3D));
        this.beams.add(new Beam(from.add(side.scale(0.2D)).add(0.0D, 0.13D, 0.0D), from.add(way.scale(length * 0.8D)).add(side.scale(0.32D)).add(0.0D, 0.17D, 0.0D), 0x80DCD0, 0.045D, now(), 0.26D));
        this.beams.add(new Beam(from.add(side.scale(-0.19D)).add(0.0D, -0.15D, 0.0D), from.add(way.scale(length * 0.8D)).add(side.scale(-0.28D)).add(0.0D, -0.2D, 0.0D), 0xFFE8A4, 0.045D, now(), 0.26D));
        Vec3 at = from.add(way.scale(Math.min(length * 0.45D, 1.6D)));
        this.hoops.add(new Hoop(at, way, size, now(), 0.3D));
        this.hoops.add(new Hoop(at.add(way.scale(0.6D)), way, size * 0.62D, now() + 1, 0.3D));
        burst(at, 9, 1.9D, Bit.Kind.JADE, 0.08D, 0.45D);
    }

    private Vec3 ahead() {
        float yaw = this.hero.yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yaw), 0.0D, Mth.cos(yaw));
    }

    // ── 움직이는 동안 ──

    void leaping(CraneLeap leap) {
        switch (leap.kind()) {
            case FALL -> {
                this.fallAt = now();
                this.fallTo = leap.to();
                this.crownAt = now() + CraneMove.tick(0.98D);
            }
            case EVADE -> {
                this.evadeAt = now();
                this.evadeFrom = leap.from();
                this.evadeYaw = leap.yaw();
            }
            default -> {}
        }
    }

    /** 회피할 때 밟는 구름: 밟는 때(초), 앞을 -z로 본 자리(16칸 = 1블록), 흩어지는 때 */
    public static final double[][] CLOUD_STEPS = {{0.24D, -2.0D, 11.0D, -4.0D, 0.5D}, {0.4D, 2.0D, 24.0D, -4.0D, 0.68D}, {0.57D, 0.0D, 37.0D, 0.0D, 1.38D}};

    /** 회피 구름의 월드 자리 */
    public Vec3 cloudStep(int index) {
        double yaw = Math.toRadians(180.0D - this.evadeYaw), c = Math.cos(yaw), s = Math.sin(yaw);
        double[] step = CLOUD_STEPS[index];
        return this.evadeFrom.add((step[1] * c + step[3] * s) / 16.0D, step[2] / 16.0D, (step[3] * c - step[1] * s) / 16.0D);
    }

    void tick() {
        int now = now();
        this.quills.removeIf(quill -> quill.gone != 0 && now - quill.gone > 3 || this.hero.level().getEntity(quill.foe) == null);
        this.bits.removeIf(bit -> now - bit.from > bit.life * 20.0D);
        this.beams.removeIf(beam -> now - beam.from > beam.life * 20.0D);
        this.hoops.removeIf(hoop -> now - hoop.from > hoop.life * 20.0D);
        this.surges.removeIf(surge -> now - surge.from > surge.life * 20.0D);
        if (this.hero.isDeadOrDying()) return;
        CraneLeap leap = this.hero.leap();
        if (leap != null) rush(leap, this.hero.leapTick(1.0F));
        if (now == this.fallAt + CraneMove.tick(0.2D)) puff(this.hero.position(), 14, 1.9D, 0.27D);
        if (now == this.crownAt) land();
        for (int i = 0; i < CLOUD_STEPS.length; i++) {
            Vec3 at = cloudStep(i);
            if (now == this.evadeAt + CraneMove.tick(CLOUD_STEPS[i][0])) puff(at, 7, 1.3D, 0.17D);
            if (now == this.evadeAt + CraneMove.tick(CLOUD_STEPS[i][4])) {
                puff(at, 9, 1.0D, 0.21D);
                CraneFeather.scatter(this.hero.level(), at, 2, 0.12D);
            }
        }
        if (now == this.evadeAt + CraneMove.tick(1.62D)) puff(this.hero.position(), 12, 1.6D, 0.22D);
        if (now > this.bloomAt && now < this.bloomEnd - 8 && now % 2 == 0) mote();
        if (this.hero.isRunning() && now % 4 == 0) puff(this.hero.position(), 1, 0.6D, 0.13D);
    }

    private void rush(CraneLeap leap, double tick) {
        if (leap.kind() == CraneLeap.Kind.DASH && tick >= leap.start() && tick - 1.0D < leap.start()) {
            puff(leap.from(), 16, 1.7D, 0.26D);
            surge(leap.from(), 1.6D, 0.4D);
            Vec3 up = new Vec3(0.0D, 1.3D, 0.0D);
            this.beams.add(new Beam(leap.from().add(up), leap.to().add(up), 0xFFFFFF, 0.1D, now(), 0.45D));
            Vec3 way = leap.to().subtract(leap.from()).normalize(), side = new Vec3(way.z, 0.0D, -way.x);
            for (int i = 0; i < 4; i++) {
                Vec3 off = side.scale(new double[]{-0.4D, 0.34D, -0.2D, 0.45D}[i]).add(0.0D, new double[]{0.7D, 1.1D, 1.75D, 2.0D}[i], 0.0D);
                this.beams.add(new Beam(leap.from().add(off), leap.to().add(off), i % 2 == 0 ? 0x80DCD0 : 0xD4DEF4, 0.045D, now() + i % 2, 0.4D));
            }
        }
        if (!leap.isRushing(tick)) return;
        puff(this.hero.position(), leap.kind() == CraneLeap.Kind.DASH ? 3 : 2, 0.5D, 0.24D);
        CraneFeather.scatter(this.hero.level(), this.hero.position().add(0.0D, 1.2D, 0.0D), 1, 0.1D);
    }

    private void land() {
        surge(this.fallTo, 5.3D, 0.6D);
        puff(this.fallTo.add(0.0D, 0.1D, 0.0D), 30, 3.6D, 0.3D);
        burst(this.fallTo.add(0.0D, 0.3D, 0.0D), 16, 3.8D, Bit.Kind.JADE, 0.12D, 0.6D);
        burst(this.fallTo.add(0.0D, 0.3D, 0.0D), 12, 3.8D, Bit.Kind.GOLD, 0.12D, 0.6D);
        CraneFeather.scatter(this.hero.level(), this.fallTo.add(0.0D, 0.5D, 0.0D), 16, 0.4D);
    }

    /** 회복하는 꽃에서 떠오르는 빛 알갱이 */
    private void mote() {
        double turn = this.random.nextDouble() * Math.PI * 2.0D, far = CraneConfig.BLOOM_RADIUS.get() * 0.8D * Math.sqrt(this.random.nextDouble());
        this.bits.add(new Bit(this.random.nextBoolean() ? Bit.Kind.JADE : Bit.Kind.GOLD, this.bloom.add(Math.cos(turn) * far, 0.1D, Math.sin(turn) * far),
                new Vec3(0.0D, 1.5D + this.random.nextDouble(), 0.0D), -0.4D, 0.08D, now(), 1.2D));
    }

    private void surge(Vec3 at, double size, double life) {
        this.surges.add(new Surge(at, size, now(), life));
    }

    /** 바닥에서 뭉게뭉게 이는 구름 */
    private void puff(Vec3 at, int count, double speed, double size) {
        for (int i = 0; i < count; i++) {
            double turn = this.random.nextDouble() * Math.PI * 2.0D, out = speed * (0.3D + this.random.nextDouble() * 0.7D);
            this.bits.add(new Bit(Bit.Kind.MIST, at.add(this.random.nextGaussian() * 0.15D, 0.1D, this.random.nextGaussian() * 0.15D),
                    new Vec3(Math.cos(turn) * out, 0.3D + this.random.nextDouble() * 0.7D, Math.sin(turn) * out), 0.4D, size * (0.6D + this.random.nextDouble() * 0.8D), now(), 0.45D + this.random.nextDouble() * 0.5D));
        }
    }

    private void burst(Vec3 at, int count, double speed, Bit.Kind kind, double size, double life) {
        for (int i = 0; i < count; i++) {
            Vec3 way = new Vec3(this.random.nextGaussian(), this.random.nextGaussian() + 0.4D, this.random.nextGaussian()).normalize();
            this.bits.add(new Bit(kind, at, way.scale(speed * (0.4D + this.random.nextDouble() * 0.8D)), 5.0D, size * (0.6D + this.random.nextDouble() * 0.8D), now(), life * (0.6D + this.random.nextDouble() * 0.6D)));
        }
    }
}
