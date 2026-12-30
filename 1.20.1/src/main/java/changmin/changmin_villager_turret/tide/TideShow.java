package changmin.changmin_villager_turret.tide;

import net.minecraft.util.RandomSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 너울의 스킬이 화면에 남기는 것: 촉수, 물보라, 밀려 나가는 물결, 끌려 나온 영혼. 화면 쪽에서만 채워지고 그리는 일은 client 패키지가 합니다.
 * 때는 모두 이 몸의 tickCount로 적습니다. 아직 없으면 아주 먼 옛날입니다.
 */
public final class TideShow {

    public static final int NEVER = -1000;
    /** 가라앉는 데 걸리는 틱 */
    public static final int SINK = 14;

    /** 촉수 하나. 보는 쪽은 내리칠 때마다 바뀝니다. */
    public static final class Arm {
        public final Vec3 at;
        public final float size;
        public final int born;
        /** 이미 서 있던 촉수를 뒤늦게 본 경우에는 솟는 모습을 건너뜁니다. */
        public final boolean old;
        public float yaw;
        public float yawBefore;
        public int struck = NEVER;
        public int gone;
        private long serverStruck;

        Arm(Vec3 at, float size, float yaw, int born, boolean old) {
            this.at = at;
            this.size = size;
            this.yaw = yaw;
            this.yawBefore = yaw;
            this.born = born;
            this.old = old;
        }

        public boolean isGiant() { return this.size >= TideArms.GIANT; }

        /** 내리치기 시작해서 땅에 닿기까지의 틱 */
        public int fall() { return isGiant() ? TideArms.GIANT_STRIKE : TideArms.STRIKE; }
    }

    /** 흩어지는 조각 하나. at에서 speed(블록/초)로 떠나 life(초) 뒤에 사라집니다. */
    public record Bit(int colour, Vec3 at, Vec3 speed, double drop, double size, int from, double life) {

        /** 떠난 뒤 t초가 흘렀을 때의 자리. 바람에 밀려 차츰 느려집니다. */
        public Vec3 at(double t) {
            return this.at.add(this.speed.scale((1.0D - Math.exp(-1.6D * t)) / 1.6D)).add(0.0D, -this.drop * t * t / 2.0D, 0.0D);
        }
    }

    /** 둥근 물보라. wide와 high는 1/16블록 */
    public record Splash(Vec3 at, double wide, double high, int from, double life) {}

    /** 밖으로 밀려 나가는 물벽. tide면 온 둘레로 퍼지는 해일, 아니면 yaw 쪽 부채꼴 */
    public record Swell(Vec3 at, float yaw, boolean tide, int from, double life) {}

    /** 맞은 적에게서 너울에게 돌아오는 체력 */
    public record Heal(Vec3 at, int order, int from) {}

    private static final int[] WET = {0xFFFFFF, 0xB8F4E8, 0x5CD0C8, 0x22A0A6};
    private static final int[] SPIRIT = {0xC8FFE0, 0x7CF0B8, 0x54D89C};
    private static final int[] DUST = {0x9AA8AC, 0x74858C, 0xB8F4E8};

    private final TideAnchorEntity hero;
    private final RandomSource random = RandomSource.create();

    public final Map<Integer, Arm> arms = new LinkedHashMap<>();
    public final List<Arm> sinking = new ArrayList<>();
    public final List<Bit> bits = new ArrayList<>();
    public final List<Splash> splashes = new ArrayList<>();
    public final List<Swell> swells = new ArrayList<>();
    public final List<Heal> heals = new ArrayList<>();

    /** 영혼을 낚는 적(없으면 -1), 손을 뻗기 시작한 때, 영혼의 자리, 영혼이 돌아가는 때 */
    public int soulFoe = -1;
    public int soulAt = NEVER;
    public boolean pulled;
    public Vec3 soul = Vec3.ZERO;
    public int soulBack = NEVER;
    public int soulHit = NEVER;
    /** 마지막으로 그린 적의 자리 */
    public Vec3 body = Vec3.ZERO;

    private int aloftFrom = NEVER;
    private int aloftTo = NEVER;

    TideShow(TideAnchorEntity hero) {
        this.hero = hero;
    }

    private int now() { return this.hero.tickCount; }

    boolean isBusy() {
        return !this.arms.isEmpty() || !this.sinking.isEmpty() || this.soulFoe >= 0 || !this.swells.isEmpty() || !this.splashes.isEmpty();
    }

    /** 몸이 이름표보다 높이 떠 있는 동안인지 */
    public boolean isAloft() { return now() > this.aloftFrom && now() < this.aloftTo; }

    // ── 서버가 알린 것 ──

    void arms(CompoundTag tag) {
        long time = this.hero.level().getGameTime();
        ListTag list = tag.getList("l", Tag.TAG_COMPOUND);
        Set<Integer> alive = new HashSet<>();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag one = list.getCompound(i);
            int id = one.getInt("i");
            alive.add(id);
            Arm arm = this.arms.get(id);
            if (arm == null) {
                boolean old = time - one.getLong("b") > 10L;
                arm = new Arm(TideLeap.get(one, ""), one.getFloat("s"), one.getFloat("w"), now(), old);
                arm.serverStruck = old ? one.getLong("k") : 0L;
                this.arms.put(id, arm);
                if (!old) {
                    burst(arm.at.add(0.0D, 0.2D, 0.0D), (int) (16 * arm.size), 2.3D * arm.size, WET, 0.11D, 0.6D);
                    burst(arm.at.add(0.0D, 0.15D, 0.0D), 9, 1.7D, DUST, 0.13D, 0.6D);
                }
            }
            if (one.getLong("k") == arm.serverStruck) continue;
            arm.serverStruck = one.getLong("k");
            arm.yawBefore = arm.yaw;
            arm.yaw = one.getFloat("w");
            arm.struck = now();
        }
        this.arms.entrySet().removeIf(entry -> {
            if (alive.contains(entry.getKey())) return false;
            entry.getValue().gone = now();
            this.sinking.add(entry.getValue());
            return true;
        });
    }

    void soul(CompoundTag tag) {
        if (tag.isEmpty()) {
            if (this.soulFoe >= 0) this.soulBack = Math.min(this.soulBack, now());
            if (!this.pulled) this.soulFoe = -1;
            return;
        }
        long late = this.hero.level().getGameTime() - tag.getLong("t");
        this.soulFoe = tag.getInt("foe");
        this.pulled = tag.contains("n");
        this.soulBack = Integer.MAX_VALUE - 1000;
        if (!this.pulled) {
            this.soulAt = now();
            return;
        }
        if (Math.abs(now() - late - this.soulAt) > 6) this.soulAt = (int) (now() - late);
        this.soul = TideLeap.get(tag, "");
        Entity foe = this.hero.level().getEntity(this.soulFoe);
        if (foe != null) burst(foe.position().add(0.0D, foe.getBbHeight() * 0.65D, 0.0D), 26, 2.0D, SPIRIT, 0.1D, 0.6D);
    }

    void event(byte event) {
        Vec3 here = this.hero.position(), way = TideLeap.ahead(this.hero.yBodyRot);
        switch (event) {
            case TideAnchorEntity.EVENT_SWEEP -> this.swells.add(new Swell(here.add(way.scale(0.35D)), this.hero.yBodyRot, false, now(), 0.62D));
            case TideAnchorEntity.EVENT_SLAM -> crash(here.add(way.scale(2.4D)), 17.0D, 24.0D, 18);
            case TideAnchorEntity.EVENT_LEAP_SLAM -> crash(here.add(way.scale(1.5D)), 19.0D, 25.0D, 20);
            case TideAnchorEntity.EVENT_THUMP -> {
                Vec3 at = here.add(way.scale(0.55D)).add(new Vec3(way.z, 0.0D, -way.x).scale(0.55D));
                this.splashes.add(new Splash(at, 13.0D, 15.0D, now(), 0.5D));
                burst(at.add(0.0D, 0.15D, 0.0D), 14, 1.6D, DUST, 0.12D, 0.5D);
            }
            case TideAnchorEntity.EVENT_HEAL -> {
                for (int i = 0; i < 6; i++) this.heals.add(new Heal(here.add(way.scale(2.0D + i % 3 * 0.9D)), i, now() + 4 + i * 2));
            }
            case TideAnchorEntity.EVENT_RISE -> {
                this.aloftFrom = now() + TideMove.tick(0.4D);
                this.aloftTo = now() + TideMove.tick(1.2D);
            }
            case TideAnchorEntity.EVENT_WAVE -> {
                Vec3 at = here.add(way.scale(0.35D));
                this.swells.add(new Swell(at, this.hero.yBodyRot, true, now(), 1.12D));
                this.splashes.add(new Splash(at, 24.0D, 44.0D, now(), 0.8D));
                burst(at.add(0.0D, 0.4D, 0.0D), 50, 3.9D, WET, 0.16D, 0.7D);
                burst(at.add(0.0D, 0.2D, 0.0D), 24, 2.9D, DUST, 0.17D, 0.8D);
            }
            case TideAnchorEntity.EVENT_SOUL_HIT -> {
                this.soulHit = now();
                burst(this.soul.add(0.0D, 1.3D, 0.0D), 22, 2.3D, SPIRIT, 0.11D, 0.6D);
                burst(this.body.add(0.0D, 1.3D, 0.0D), 14, 1.7D, SPIRIT, 0.1D, 0.5D);
            }
            default -> {}
        }
    }

    /** 닻이 땅에 박히며 이는 물보라 */
    private void crash(Vec3 at, double wide, double high, int dust) {
        this.splashes.add(new Splash(at, wide, high, now(), 0.6D));
        burst(at.add(0.0D, 0.15D, 0.0D), dust, 2.1D, DUST, 0.14D, 0.6D);
        burst(at.add(0.0D, 0.5D, 0.0D), dust, 2.5D, WET, 0.11D, 0.6D);
    }

    void leaping(TideLeap leap) {
        if (!leap.high()) return;
        this.aloftFrom = now() + (int) leap.start();
        this.aloftTo = now() + (int) leap.end();
        burst(leap.from().add(0.0D, 0.15D, 0.0D), 14, 1.5D, DUST, 0.12D, 0.5D);
    }

    /** 몸이 물이 되어 무너집니다. */
    void melt() {
        Vec3 at = this.hero.position();
        this.splashes.add(new Splash(at, 15.0D, 20.0D, now(), 0.8D));
        burst(at.add(0.0D, 0.4D, 0.0D), 46, 2.2D, WET, 0.13D, 0.9D);
    }

    // ── 매 틱 ──

    void tick() {
        int now = now();
        this.bits.removeIf(bit -> now - bit.from > bit.life * 20.0D);
        this.splashes.removeIf(splash -> now - splash.from > splash.life * 20.0D);
        this.swells.removeIf(swell -> now - swell.from > swell.life * 20.0D);
        this.heals.removeIf(heal -> now - heal.from > 22);
        this.sinking.removeIf(arm -> now - arm.gone > SINK + 8);
        for (Arm arm : this.arms.values()) if (now == arm.struck + arm.fall()) land(arm);
        tickSoul(now);
        if (!this.hero.isRunning() || this.hero.isDeadOrDying() || now % 3 != 0) return;
        Vec3 way = TideLeap.ahead(this.hero.yBodyRot);
        this.bits.add(new Bit(WET[this.random.nextInt(3)], this.hero.position().add(this.random.nextGaussian() * 0.25D, 0.08D, this.random.nextGaussian() * 0.25D),
                way.scale(-1.6D).add(0.0D, 0.7D, 0.0D), 3.0D, 0.1D, now, 0.4D));
    }

    private void land(Arm arm) {
        Vec3 way = TideLeap.ahead(arm.yaw);
        if (arm.isGiant()) {
            for (int i = 0; i < 3; i++) this.splashes.add(new Splash(arm.at.add(way.scale(1.7D + i * 1.2D)), 16.0D, 26.0D - i * 2.0D, now() + i, 0.65D));
            burst(arm.at.add(way.scale(3.0D)).add(0.0D, 0.6D, 0.0D), 30, 2.8D, WET, 0.13D, 0.7D);
            return;
        }
        Vec3 at = arm.at.add(way.scale(arm.size * 1.55D));
        this.splashes.add(new Splash(at, 12.0D, 16.0D, now(), 0.5D));
        burst(at.add(0.0D, 0.5D, 0.0D), 14, 2.0D, WET, 0.11D, 0.55D);
    }

    private void tickSoul(int now) {
        if (this.soulFoe < 0) return;
        if (now > this.soulBack + 9 || this.hero.level().getEntity(this.soulFoe) == null || !this.pulled && now - this.soulAt > 40) {
            this.soulFoe = -1;
            this.pulled = false;
            return;
        }
        if (this.pulled && now < this.soulBack && now % 3 == 0) {
            this.bits.add(new Bit(SPIRIT[this.random.nextInt(3)], this.soul.add(this.random.nextGaussian() * 0.25D, 0.5D + this.random.nextDouble(), this.random.nextGaussian() * 0.25D),
                    new Vec3(0.0D, 0.7D, 0.0D), 0.0D, 0.08D, now, 0.6D));
        }
    }

    private void burst(Vec3 at, int count, double speed, int[] colours, double size, double life) {
        for (int i = 0; i < count; i++) {
            double turn = this.random.nextDouble() * Math.PI * 2.0D, up = this.random.nextDouble() * 1.6D - 0.4D, out = speed * (0.4D + this.random.nextDouble() * 0.7D);
            this.bits.add(new Bit(colours[i % colours.length], at, new Vec3(Math.cos(turn) * out, up * out, Math.sin(turn) * out), 3.8D,
                    size * (0.6D + this.random.nextDouble() * 0.8D), now(), life * (0.6D + this.random.nextDouble() * 0.6D)));
        }
    }

    /** 촉수가 지금 보는 쪽 */
    public static float yaw(Arm arm, double now) {
        return Mth.rotLerp((float) Mth.clamp((now - arm.struck) / 4.0D, 0.0D, 1.0D), arm.yawBefore, arm.yaw);
    }
}
