package changmin.changmin_villager_turret.seolya;

import net.minecraft.util.RandomSource;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 설야의 스킬이 화면에 남기는 것: 지나간 자리의 얼음, 고드름, 솟은 손, 눈구름과 빙판, 동백, 겨울. 화면 쪽에서만 채워지고 그리는 일은 client 패키지가 합니다.
 * 때는 모두 이 몸의 tickCount로 적습니다. 길이는 도안과 같이 16칸 = 1블록이고, 따로 적지 않으면 초 단위입니다.
 */
public final class SeolyaShow {

    /** 흩어지는 조각의 모양. CUBE는 색을 입힌 칸이고 나머지는 도안의 얼음 조각입니다. */
    public enum Shape { CUBE, CHIP, FLAKE, PETAL }

    /** 튀어 나가는 조각 하나. 땅에 닿으면 튕깁니다. */
    public final class Bit {

        public final Shape shape;
        public final int colour;
        public final double size;
        public final double spin;
        private final double drop;
        private final double floor;
        private final int from;
        private final double life;
        private Vec3 old;
        private Vec3 at;
        private Vec3 speed;

        private Bit(Shape shape, Vec3 at, Vec3 speed, int colour, double size, double life, double drop, double floor) {
            this.shape = shape;
            this.old = this.at = at;
            this.speed = speed;
            this.colour = colour;
            this.size = size;
            this.life = life;
            this.drop = drop;
            this.floor = floor;
            this.from = now();
            this.spin = SeolyaShow.this.random.nextDouble() * 6.0D;
        }

        public double age(float partialTick) { return (now() + partialTick - this.from) / 20.0D; }

        /** 사라지기 직전에 작아집니다. */
        public double grown(float partialTick) { return Mth.clamp((this.life - age(partialTick)) * 4.0D, 0.0D, 1.0D); }

        public Vec3 at(float partialTick) { return this.old.lerp(this.at, partialTick); }

        /** 다 사라졌으면 true */
        private boolean tick() {
            this.old = this.at;
            this.speed = this.speed.add(0.0D, -this.drop * 0.05D, 0.0D);
            if (this.shape == Shape.PETAL) this.speed = new Vec3(this.speed.x * 0.918D, Math.max(this.speed.y * 0.918D, -0.7D), this.speed.z * 0.918D);
            Vec3 next = this.at.add(this.speed.scale(0.05D));
            if (next.y < this.floor && this.at.y >= this.floor) {
                next = new Vec3(next.x, this.floor, next.z);
                this.speed = this.speed.multiply(0.7D, -0.35D, 0.7D);
            }
            this.at = next;
            return age(0.0F) >= this.life;
        }
    }

    /** 허공에 퍼지는 고리. size는 지름(칸) */
    public record Hoop(Vec3 at, Vec3 way, double size, int from, double life) {}

    /** 땅을 훑고 퍼지는 눈안개. size는 반지름(칸) */
    public record Surge(Vec3 at, double size, int from, double life) {}

    /** 땅에 솟은 얼음 하나. kind는 도안의 spike 번호, tall은 키, turn은 도는 각도, tilt는 기운 각도, wait는 솟는 때(틱) */
    public record Spike(int kind, Vec3 at, double tall, double turn, double tilt, double size, double after) {}

    /** 지나간 자리에 남는 얼음과 서리 */
    public record Step(List<Spike> spikes, Vec3 at, int frost, double turn, int from) {}

    public record Frost(List<Spike> spikes, int from) {}

    /** 깨진 고드름의 조각이 부채꼴로 튀는 것 */
    public record Fan(Vec3 at, Vec3 way, int from) {}

    /** 날아가는 고드름 */
    public record Flight(Vec3 from, int foe, int start, int ticks) {}

    /** 땅에서 솟아 적을 붙잡는 손 */
    public final class Hand {

        public final int foe;
        public final int from;
        /** 1이거나 -1. 손마다 번갈아 뒤집습니다. */
        public final int side;
        public Vec3 at;
        public float yaw;
        public double size;
        public List<Spike> spikes = List.of();

        private Hand(Entity foe, int from, int side) {
            this.foe = foe.getId();
            this.from = from;
            this.side = side;
            this.at = foe.position();
            this.yaw = foe instanceof LivingEntity living ? living.yBodyRot : foe.getYRot();
            this.size = 0.84D * size(foe);
        }
    }

    /** 얼어붙은 적을 휘감은 얼음 */
    public record Ice(Vec3 at, float yaw, double size, int from) {}

    /** 작은 동백으로 감싼 터렛 */
    public record Mend(int ally, int from) {}

    /** 땅에 쌓이는 눈의 자리. ground는 블록마다의 땅 높이(없으면 NaN)입니다. */
    public static final class Zone {

        public final Vec3 at;
        /** 블록 단위 */
        public final double radius;
        public final int from;
        public final int end;
        private final int x0;
        private final int z0;
        private final int side;
        private final double[] ground;
        /** 눈구름이 뜨는 높이(칸) */
        public final double sky;

        private Zone(Level level, Vec3 at, double radius, int from, int end) {
            this.at = at;
            this.radius = radius;
            this.from = from;
            this.end = end;
            this.x0 = Mth.floor(at.x - radius) - 1;
            this.z0 = Mth.floor(at.z - radius) - 1;
            this.side = Mth.ceil(radius) * 2 + 4;
            this.ground = new double[this.side * this.side];
            for (int i = 0; i < this.side; i++) for (int j = 0; j < this.side; j++) this.ground[i * this.side + j] = top(level, this.x0 + i, at.y, this.z0 + j);
            int free = 0;
            while (free < 7 && level.getBlockState(BlockPos.containing(at.x, at.y + free + 0.5D, at.z)).getCollisionShape(level, BlockPos.containing(at.x, at.y + free + 0.5D, at.z)).isEmpty()) free++;
            this.sky = Math.min(88.0D, Math.max(40.0D, free * 16.0D - 24.0D));
        }

        /** 이 자리의 땅 높이. 눈이 쌓일 땅이 없으면 NaN */
        public double ground(double x, double z) {
            int i = Mth.floor(x) - this.x0, j = Mth.floor(z) - this.z0;
            return i < 0 || j < 0 || i >= this.side || j >= this.side ? Double.NaN : this.ground[i * this.side + j];
        }
    }

    public static final int[] ICES = {0xE6F8FF, 0xFFFFFF, 0xB6E6FA, 0x78C2EA};
    private static final int[] DARK = {0x30508E, 0x5484C4, 0xB6E6FA, 0xFFFFFF};
    private static final int[] MIST = {0xFFFFFF, 0xEEF4FD, 0xD4E2F8};
    private static final int[] GOLDEN = {0xE6F8FF, 0xFFFFFF, 0xB6E6FA, 0x78C2EA, 0xFFEC98, 0xF8CC50};
    private static final int NEVER = -1000;
    private static final int MOST_BITS = 500;
    private static final double TAU = Math.PI * 2.0D;

    /** 지금 빙판에 넘어져 있는 적과 넘어진 게임 시각. 몹을 그릴 때 몸을 눕히는 데 씁니다. 화면에서만 채웁니다. */
    public static final Map<Integer, Long> LYING = new ConcurrentHashMap<>();

    private final SeolyaEntity hero;
    private final RandomSource random = RandomSource.create();

    public final List<Bit> bits = new ArrayList<>();
    public final List<Hoop> hoops = new ArrayList<>();
    public final List<Surge> surges = new ArrayList<>();
    public final List<Fan> fans = new ArrayList<>();
    public final List<Flight> flights = new ArrayList<>();
    public final List<Hand> hands = new ArrayList<>();
    public final List<Frost> frosts = new ArrayList<>();
    public final List<Mend> mends = new ArrayList<>();
    public final Deque<Step> steps = new ArrayDeque<>();
    public final Map<Integer, Ice> iced = new HashMap<>();
    /** 눈 위에 있는 적과 눈에 닿은 때(tickCount) */
    public final Map<Integer, Integer> cold = new HashMap<>();
    public final Map<Integer, Integer> fallen = new HashMap<>();
    @Nullable
    public Zone snow;
    @Nullable
    public Zone winter;
    /** 동백이 돋기 시작한 때와 자리 */
    public int budAt = NEVER;
    public Vec3 budSpot = Vec3.ZERO;
    private int skillAt = NEVER;
    @Nullable
    private SeolyaMove skill;
    @Nullable
    private Vec3 lastStep;
    private int stepCount;

    SeolyaShow(SeolyaEntity hero) {
        this.hero = hero;
    }

    // ── 주고받는 꾸러미 ──

    static void put(CompoundTag tag, String key, Vec3 at) {
        tag.putDouble(key + "x", at.x);
        tag.putDouble(key + "y", at.y);
        tag.putDouble(key + "z", at.z);
    }

    private static Vec3 get(CompoundTag tag, String key) {
        return new Vec3(tag.getDouble(key + "x"), tag.getDouble(key + "y"), tag.getDouble(key + "z"));
    }

    /** 적들과 저마다의 게임 시각 */
    static CompoundTag pack(Map<LivingEntity, Long> marks) {
        CompoundTag tag = new CompoundTag();
        if (marks.isEmpty()) return tag;
        tag.putIntArray("i", marks.keySet().stream().mapToInt(LivingEntity::getId).toArray());
        tag.putLongArray("t", marks.values().stream().mapToLong(Long::longValue).toArray());
        return tag;
    }

    private Map<Integer, Integer> unpack(CompoundTag tag) {
        Map<Integer, Integer> marks = new HashMap<>();
        int[] ids = tag.getIntArray("i");
        long[] times = tag.getLongArray("t");
        for (int i = 0; i < Math.min(ids.length, times.length); i++) marks.put(ids[i], tick(times[i]));
        return marks;
    }

    static CompoundTag zone(Vec3 at, double radius, long from, long end) {
        CompoundTag tag = new CompoundTag();
        put(tag, "a", at);
        tag.putDouble("r", radius);
        tag.putLong("t", from);
        tag.putLong("e", end);
        return tag;
    }

    private Zone unpackZone(CompoundTag tag) {
        return new Zone(this.hero.level(), get(tag, "a"), tag.getDouble("r"), tick(tag.getLong("t")), tick(tag.getLong("e")));
    }

    /** 게임 시각을 이 몸의 tickCount로 */
    private int tick(long time) { return now() + (int) (time - this.hero.level().getGameTime()); }

    private int now() { return this.hero.tickCount; }

    /** 적의 크기. 좀비가 1 */
    public static double size(Entity foe) { return Math.max(0.6D, Math.max(foe.getBbHeight() / 1.95D, foe.getBbWidth() / 0.7D)); }

    /** 겨울이 시작된 뒤 t초에 눈이 덮인 반지름 */
    public static double reach(double t, double radius) {
        double k = Mth.clamp(t / 1.3D, 0.0D, 1.0D);
        return radius * k * k * (3.0D - 2.0D * k);
    }

    /** 이 칸의 땅 높이. y의 위아래 3블록 안에서 찾습니다. */
    static double top(Level level, int x, double y, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        boolean open = false;
        for (int j = Mth.floor(y + 0.01D) + 3; j >= Mth.floor(y) - 4; j--) {
            BlockState state = level.getBlockState(at.set(x, j, z));
            if (!state.getFluidState().isEmpty()) return Double.NaN;
            VoxelShape shape = state.getCollisionShape(level, at);
            if (shape.isEmpty()) {
                open = true;
                continue;
            }
            if (open) return j + shape.max(net.minecraft.core.Direction.Axis.Y);
        }
        return Double.NaN;
    }

    private double floor(Vec3 at) {
        double y = top(this.hero.level(), Mth.floor(at.x), at.y, Mth.floor(at.z));
        return Double.isNaN(y) ? at.y : y;
    }

    boolean isBusy() {
        return this.snow != null || this.winter != null || now() - this.budAt < 140 || !this.iced.isEmpty() || !this.hands.isEmpty() || !this.flights.isEmpty() || !this.steps.isEmpty() || !this.frosts.isEmpty() || !this.bits.isEmpty();
    }

    // ── 서버가 알린 것 ──

    void skill(CompoundTag tag) {
        this.skill = null;
        if (tag.isEmpty()) return;
        // 멀리서 다가온 사람에게 이미 지난 기술을 다시 보이지 않습니다
        int at = tick(tag.getLong("t"));
        if (now() - at > 12) return;
        this.skill = SeolyaMove.values()[tag.getByte("k")];
        this.skillAt = at + SeolyaMove.tick(0.0D);
        if (this.skill != SeolyaMove.BUD) return;
        this.budAt = at + SeolyaMove.tick(0.35D);
        this.budSpot = get(tag, "a");
    }

    void thrown(CompoundTag tag) {
        if (tag.isEmpty() || Math.abs(this.hero.level().getGameTime() - tag.getLong("t")) > 8L) return;
        Vec3 from = local(tag.getBoolean("r") ? 7.0D : -7.0D, 31.0D, -13.0D);
        this.flights.add(new Flight(from, tag.getInt("i"), now(), tag.getInt("n")));
        burst(from, 6, 18.0D, ICES, 1.2D, 0.35D);
    }

    void hands(CompoundTag tag) {
        Map<Integer, Integer> marks = unpack(tag);
        int n = 0;
        for (int id : tag.getIntArray("i")) {
            Entity foe = this.hero.level().getEntity(id);
            int at = marks.getOrDefault(id, NEVER);
            if (foe != null && now() - at < 20) this.hands.add(new Hand(foe, at, n++ % 2 == 0 ? 1 : -1));
        }
    }

    void snow(CompoundTag tag) {
        if (!tag.isEmpty()) this.snow = unpackZone(tag);
        else if (this.snow != null && now() < this.snow.end - 5) this.snow = null;
    }

    void winter(CompoundTag tag) {
        if (tag.isEmpty()) {
            if (this.winter != null && now() < this.winter.end - 5) this.winter = null;
            return;
        }
        this.winter = unpackZone(tag);
        if (now() - this.winter.from > 10) return;
        Vec3 at = this.winter.at;
        puff(at, 40, 60.0D, 3.6D, 1.0D);
        burst(at.add(0.0D, 0.4D, 0.0D), 30, 56.0D, ICES, 1.9D, 0.7D);
        this.surges.add(new Surge(at, Math.min(130.0D, this.winter.radius * 16.0D), now(), 0.9D));
    }

    void mend(CompoundTag tag) {
        if (tag.isEmpty()) return;
        int at = tick(tag.getLong("t"));
        if (now() - at > 60) return;
        for (int id : tag.getIntArray("i")) this.mends.add(new Mend(id, at));
    }

    void cold(CompoundTag tag) {
        this.cold.clear();
        this.cold.putAll(unpack(tag));
    }

    void iced(CompoundTag tag) {
        Map<Integer, Integer> marks = unpack(tag);
        this.iced.entrySet().removeIf(entry -> {
            if (marks.containsKey(entry.getKey())) return false;
            Vec3 at = entry.getValue().at;
            burst(at.add(0.0D, 0.9D, 0.0D), 14, 24.0D, ICES, 1.5D, 0.5D);
            fling(Shape.CHIP, at.add(0.0D, 0.7D, 0.0D), 6, 32.0D, 0.9D, 0.8D, 70.0D);
            return true;
        });
        marks.forEach((id, from) -> {
            Entity foe = this.hero.level().getEntity(id);
            if (foe == null || this.iced.containsKey(id)) return;
            this.iced.put(id, new Ice(foe.position(), foe instanceof LivingEntity living ? living.yBodyRot : foe.getYRot(), size(foe), from));
            if (now() - from < 10) burst(foe.position().add(0.0D, 1.0D, 0.0D), 16, 28.0D, ICES, 1.6D, 0.5D);
        });
    }

    void fallen(CompoundTag tag) {
        Map<Integer, Integer> marks = unpack(tag);
        this.fallen.keySet().forEach(id -> { if (!marks.containsKey(id)) LYING.remove(id); });
        this.fallen.clear();
        this.fallen.putAll(marks);
        int[] ids = tag.getIntArray("i");
        long[] times = tag.getLongArray("t");
        for (int i = 0; i < Math.min(ids.length, times.length); i++) LYING.put(ids[i], times[i]);
    }

    /** 몸을 떠날 때 넘어진 적의 기록을 지웁니다. */
    void clear() { this.fallen.keySet().forEach(LYING::remove); }

    /** 서리가 겹겹의 고리로 솟으며 퍼집니다. */
    void frost() {
        Vec3 here = this.hero.position();
        double radius = SeolyaConfig.FROST_RADIUS.get() * 16.0D;
        List<Spike> spikes = new ArrayList<>();
        for (int r = 0; r < 4; r++) {
            double far = radius * (0.23D + r * 0.22D);
            int count = 12 + r * 5;
            for (int i = 0; i < count; i++) {
                double a = (i + 0.5D * (r % 2) + 0.2D * roll()) / count * TAU;
                Vec3 at = here.add(Math.sin(a) * far / 16.0D, 0.0D, Math.cos(a) * far / 16.0D);
                spikes.add(new Spike(i % 5 == 0 ? 3 : i % 3, new Vec3(at.x, floor(at), at.z), 0.8D + 0.3D * roll(), a, 0.0D, 1.5D, r * 2.2D));
            }
        }
        this.frosts.add(new Frost(spikes, now()));
        this.surges.add(new Surge(here, radius, now(), 0.8D));
        puff(here, 34, 46.0D, 4.0D, 0.8D);
        burst(here.add(0.0D, 1.6D, 0.0D), 26, 44.0D, ICES, 1.7D, 0.55D);
    }

    // ── 매 틱 ──

    void tick() {
        int now = now();
        this.bits.removeIf(Bit::tick);
        this.hoops.removeIf(hoop -> now - hoop.from > hoop.life * 20.0D);
        this.surges.removeIf(surge -> now - surge.from > surge.life * 20.0D);
        this.fans.removeIf(fan -> now - fan.from > 5);
        this.frosts.removeIf(frost -> now - frost.from > 28);
        this.mends.removeIf(mend -> now - mend.from > 90);
        while (!this.steps.isEmpty() && now - this.steps.peekFirst().from > 92) this.steps.removeFirst();
        for (Flight flight : List.copyOf(this.flights)) {
            if (now - flight.start < flight.ticks) {
                Vec3 at = at(flight, 0.0F);
                bit(at, spread(4.0D), pick(ICES), 1.5D, 0.4D, 8.0D);
                continue;
            }
            this.flights.remove(flight);
            shatter(flight);
        }
        for (Hand hand : List.copyOf(this.hands)) handTick(hand, now - hand.from);
        if (this.hero.isDeadOrDying()) {
            this.skill = null;
            return;
        }
        trail();
        if (this.skill == SeolyaMove.SNOW && now - this.skillAt == 19 && this.snow != null) {
            Vec3 up = this.snow.at.add(0.0D, this.snow.sky / 16.0D - 0.3D, 0.0D);
            fling(Shape.FLAKE, up, 14, 46.0D, 1.3D, 1.1D, 10.0D);
            burst(up, 20, 44.0D, ICES, 1.5D, 0.6D);
        }
        if (this.skill == SeolyaMove.SNOW && now - this.skillAt < 18 && now - this.skillAt > 8) bit(local(0.0D, 46.0D, -8.0D).add(spread(6.0D).scale(0.06D)), new Vec3(0.0D, 3.0D, 0.0D), pick(ICES), 1.6D, 0.5D, 0.0D);
        if (this.snow != null) snowTick(this.snow, now - this.snow.from);
        if (this.winter != null) winterTick(this.winter, now);
        budTick(now - this.budAt);
        for (Mend mend : this.mends) mendTick(mend, now - mend.from);
        for (Map.Entry<Integer, Integer> entry : this.fallen.entrySet()) fallTick(entry.getKey(), now - entry.getValue());
        if (this.hero.isAlive() && now % 7 == 0) bit(this.hero.position().add(this.random.nextDouble() * 2.4D - 1.2D, 2.6D, this.random.nextDouble() * 2.4D - 1.2D), new Vec3(0.1D, -0.45D, 0.1D), 0xFFFFFF, 1.0D, 2.4D, 0.0D);
    }

    /** 지나간 자리의 땅에 얼음이 솟습니다. 몸이 아니라 땅에 남습니다. */
    private void trail() {
        Vec3 here = this.hero.position();
        if (this.lastStep == null || this.lastStep.distanceToSqr(here) > 9.0D) this.lastStep = here;
        if (!this.hero.isRunning()) return;
        Vec3 way = here.subtract(this.lastStep);
        double far = way.horizontalDistance(), gap = 7.0D / 16.0D;
        if (far < gap) return;
        Vec3 go = new Vec3(way.x / far, 0.0D, way.z / far), side = new Vec3(go.z, 0.0D, -go.x);
        for (double d = gap; d <= far; d += gap) {
            Vec3 at = this.lastStep.add(go.scale(d));
            at = new Vec3(at.x, floor(at.add(0.0D, 0.3D, 0.0D)), at.z);
            List<Spike> spikes = new ArrayList<>();
            for (int s = -1; s <= 1; s += 2) {
                int g = this.stepCount++;
                spikes.add(new Spike(g % 7 == 0 ? 3 : g % 3, at.add(side.scale(s * (4.8D + 3.4D * this.random.nextDouble()) / 16.0D)).add(go.scale(s * 0.1D)),
                        0.72D + 0.4D * roll(), roll() * 3.0D, 0.28D + 0.2D * roll(), 1.12D, s < 0 ? 0.0D : 1.0D));
            }
            this.steps.addLast(new Step(spikes, at.add(roll() * 0.1D, 0.0D, roll() * 0.1D), this.stepCount % 3, roll() * 3.0D, now()));
            bit(at.add(0.0D, 0.1D, 0.0D), side.scale(roll()).add(0.0D, 0.7D + this.random.nextDouble() * 0.4D, 0.0D), pick(ICES), 1.5D, 0.6D, 16.0D);
        }
        this.lastStep = this.lastStep.add(go.scale(Math.floor(far / gap) * gap));
        this.lastStep = new Vec3(this.lastStep.x, here.y, this.lastStep.z);
    }

    private void shatter(Flight flight) {
        Vec3 at = at(flight, 1.0F), way = at.subtract(flight.from).multiply(1.0D, 0.0D, 1.0D).normalize();
        burst(at, 18, 44.0D, DARK, 2.0D, 0.6D);
        fling(Shape.CHIP, at, 5, 40.0D, 1.0D, 0.8D, 70.0D);
        this.hoops.add(new Hoop(at, way, 26.0D, now(), 0.3D));
        this.fans.add(new Fan(at, way, now()));
    }

    /** 고드름이 지금 있는 자리 */
    public Vec3 at(Flight flight, float partialTick) {
        Entity foe = this.hero.level().getEntity(flight.foe);
        Vec3 to = foe == null ? flight.from.add(local(0.0D, 23.0D, -60.0D).subtract(local(0.0D, 23.0D, 0.0D))) : foe.getPosition(partialTick).add(0.0D, foe.getBbHeight() * 0.65D, 0.0D);
        return flight.from.lerp(to, Math.min(1.0D, (now() + partialTick - flight.start) / flight.ticks));
    }

    private void handTick(Hand hand, int age) {
        if (age > 70) {
            this.hands.remove(hand);
            return;
        }
        Entity foe = this.hero.level().getEntity(hand.foe);
        if (age < SeolyaBrain.GRAB_TICK + 2 && foe != null && foe.isAlive()) {
            hand.at = foe.position();
            hand.yaw = foe instanceof LivingEntity living ? living.yBodyRot : foe.getYRot();
        }
        double a = Math.toRadians(hand.yaw), sx = -Math.sin(a), cz = Math.cos(a);
        // 손목이 나오는 자리: 적의 등 뒤, 조금 옆
        Vec3 back = hand.at.add((-sx * 19.0D + hand.side * cz * 7.0D) / 16.0D * hand.size, 0.0D, (-cz * 19.0D - hand.side * sx * 7.0D) / 16.0D * hand.size);
        if (age == 0) {
            List<Spike> spikes = new ArrayList<>();
            for (int j = 0; j < 9; j++) {
                double turn = j / 9.0D * TAU, far = (5.4D + roll()) / 16.0D;
                spikes.add(new Spike(j % 3, back.add(Math.sin(turn) * far, 0.0D, Math.cos(turn) * far), 0.62D + 0.25D * roll(), turn, 0.0D, 0.85D, j * 0.4D));
            }
            hand.spikes = spikes;
            burst(back.add(0.0D, 0.1D, 0.0D), 14, 34.0D, DARK, 1.5D, 0.5D);
            puff(back, 6, 14.0D, 2.0D, 0.5D);
        }
        Vec3 middle = hand.at.add(0.0D, 1.0D, 0.0D);
        if (age == 8) burst(middle, 9, 26.0D, ICES, 1.3D, 0.4D);
        if (age > 8 && age < 22) bit(hand.at.add(spread(0.45D)).add(0.0D, 1.0D, 0.0D), new Vec3(0.0D, 0.4D, 0.0D), pick(ICES), 1.2D, 0.6D, 0.0D);
        if (age == 62) burst(back.add(0.0D, 0.3D, 0.0D), 10, 20.0D, DARK, 1.4D, 0.5D);
    }

    private void snowTick(Zone zone, int age) {
        if (now() > zone.end + 18) {
            this.snow = null;
            return;
        }
        double r = zone.radius;
        if (age > 74 && age < 92) for (int i = 0; i < 3; i++) {
            double a = this.random.nextDouble() * TAU, far = (age - 74) / 18.0D * 1.3D * r;
            if (far < r * 0.85D) bit(zone.at.add(Math.cos(a) * far, 0.15D, Math.sin(a) * far), new Vec3(Math.cos(a) * 0.55D, 0.75D + this.random.nextDouble() * 0.5D, Math.sin(a) * 0.55D), pick(ICES), 1.3D, 0.5D, 26.0D);
        }
        if (age > 90 && now() < zone.end && age % 2 == 0) {
            double a = this.random.nextDouble() * TAU, far = r * 0.8D * Math.sqrt(this.random.nextDouble());
            bit(zone.at.add(Math.cos(a) * far, 0.1D, Math.sin(a) * far), new Vec3(0.0D, 0.2D, 0.0D), 0xFFFFFF, 1.1D, 0.5D, 0.0D);
        }
    }

    private void fallTick(int id, int age) {
        Entity foe = this.hero.level().getEntity(id);
        if (foe == null) return;
        if (age == 7) puff(foe.position(), 10, 18.0D, 2.2D, 0.5D);
        if (age > 7 && age < 24) bit(foe.position().add(0.0D, 0.1D, 0.0D), new Vec3(roll() * 0.45D, 0.45D, roll() * 0.45D), pick(ICES), 1.2D, 0.5D, 24.0D);
    }

    private void winterTick(Zone zone, int now) {
        if (now > zone.end + 22) {
            this.winter = null;
            return;
        }
        this.cold.forEach((id, from) -> {
            Entity foe = this.hero.level().getEntity(id);
            if (foe != null && this.random.nextInt(9) == 0) bit(foe.position().add(roll() * 0.25D, foe.getEyeHeight(), roll() * 0.25D), new Vec3(0.0D, 0.35D, 0.0D), 0xFFFFFF, 1.3D, 0.7D, 0.0D);
        });
    }

    private void budTick(int age) {
        Vec3 at = this.budSpot;
        if (age == 1) {
            puff(at, 22, 32.0D, 2.8D, 0.7D);
            burst(at.add(0.0D, 0.12D, 0.0D), 26, 44.0D, DARK, 1.8D, 0.6D);
        }
        if (age == 40) {
            fling(Shape.PETAL, at.add(0.0D, 1.5D, 0.0D), 30, 54.0D, 1.25D, 2.6D, 16.0D);
            burst(at.add(0.0D, 1.5D, 0.0D), 26, 56.0D, GOLDEN, 1.6D, 0.8D);
            this.surges.add(new Surge(at, 84.0D, now(), 0.8D));
        }
        if (age == 69) fling(Shape.PETAL, at.add(0.0D, 1.0D, 0.0D), 26, 34.0D, 1.2D, 2.0D, 8.0D);
    }

    private void mendTick(Mend mend, int age) {
        Entity ally = this.hero.level().getEntity(mend.ally);
        if (ally == null) return;
        if (age == 15) burst(ally.position().add(0.0D, 0.2D, 0.0D), 10, 24.0D, ICES, 1.3D, 0.5D);
        if (age != 37) return;
        burst(ally.position().add(0.0D, 0.9D, 0.0D), 16, 30.0D, GOLDEN, 1.4D, 0.6D);
        fling(Shape.PETAL, ally.position().add(0.0D, 0.9D, 0.0D), 10, 26.0D, 0.9D, 1.6D, 14.0D);
    }

    /** 언 몸이 얼음과 흰 꽃잎으로 부서집니다. */
    void shatter() {
        Vec3 at = this.hero.position();
        burst(at.add(0.0D, 0.9D, 0.0D), 44, 44.0D, DARK, 2.0D, 0.6D);
        fling(Shape.CHIP, at.add(0.0D, 0.7D, 0.0D), 26, 44.0D, 1.2D, 0.9D, 70.0D);
        fling(Shape.PETAL, at.add(0.0D, 1.0D, 0.0D), 36, 34.0D, 1.0D, 1.0D, 14.0D);
    }

    // ── 보조 ──

    /** 몸을 기준으로 한 도안의 자리(앞이 -z, 오른쪽이 +x)를 월드의 자리로 */
    private Vec3 local(double x, double y, double z) {
        double angle = Math.toRadians(this.hero.yBodyRot), s = Math.sin(angle), c = Math.cos(angle);
        return this.hero.position().add((-c * x + s * z) / 16.0D, y / 16.0D, (-s * x - c * z) / 16.0D);
    }

    /** -1에서 1 */
    private double roll() { return this.random.nextDouble() * 2.0D - 1.0D; }

    private int pick(int[] colours) { return colours[this.random.nextInt(colours.length)]; }

    private Vec3 spread(double size) { return new Vec3(roll(), roll(), roll()).scale(size / (size > 1.0D ? 16.0D : 1.0D)); }

    /** speed는 블록/초, size와 drop은 도안의 칸 */
    private void bit(Vec3 at, Vec3 speed, int colour, double size, double life, double drop) {
        if (this.bits.size() < MOST_BITS) this.bits.add(new Bit(Shape.CUBE, at, speed, colour, size, life, drop / 16.0D, floor(at) + 0.04D));
    }

    /** 사방으로 튀는 가루. speed는 도안의 칸/초 */
    private void burst(Vec3 at, int count, double speed, int[] colours, double size, double life) {
        double floor = floor(at) + 0.04D;
        for (int i = 0; i < count && this.bits.size() < MOST_BITS; i++) {
            double a = this.random.nextDouble() * TAU, u = this.random.nextDouble() * 1.6D - 0.5D, r = speed / 16.0D * (0.4D + this.random.nextDouble() * 0.7D);
            this.bits.add(new Bit(Shape.CUBE, at, new Vec3(Math.cos(a) * r, u * r, Math.sin(a) * r), colours[i % colours.length], size * (0.6D + this.random.nextDouble() * 0.8D), life * (0.6D + this.random.nextDouble() * 0.6D), 3.75D, floor));
        }
    }

    /** 바닥에서 뭉게뭉게 이는 눈안개 */
    private void puff(Vec3 at, int count, double speed, double size, double life) {
        for (int i = 0; i < count && this.bits.size() < MOST_BITS; i++) {
            double a = this.random.nextDouble() * TAU, r = speed / 16.0D * (0.3D + this.random.nextDouble() * 0.7D);
            this.bits.add(new Bit(Shape.CUBE, at.add(roll() * 0.2D, this.random.nextDouble() * 0.12D, roll() * 0.2D), new Vec3(Math.cos(a) * r, 0.2D + this.random.nextDouble() * 0.45D, Math.sin(a) * r), MIST[i % 3],
                    size * (0.6D + this.random.nextDouble() * 0.8D), life * (0.6D + this.random.nextDouble() * 0.7D), 0.4D, at.y + 0.04D));
        }
    }

    /** 도안의 얼음 조각이나 꽃잎이 흩어집니다. */
    private void fling(Shape shape, Vec3 at, int count, double speed, double size, double life, double drop) {
        double floor = floor(at) + 0.04D;
        for (int i = 0; i < count && this.bits.size() < MOST_BITS; i++) {
            double a = this.random.nextDouble() * TAU, r = speed / 16.0D * (0.3D + this.random.nextDouble() * 0.8D);
            this.bits.add(new Bit(shape, at, new Vec3(Math.cos(a) * r, (this.random.nextDouble() * 1.1D + 0.1D) * speed / 16.0D, Math.sin(a) * r), 0xFFFFFF, size * (0.7D + this.random.nextDouble() * 0.6D), life * (0.6D + this.random.nextDouble() * 0.7D), drop / 16.0D, floor));
        }
    }
}
