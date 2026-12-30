package changmin.changmin_villager_turret.prism.client;

import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.prism.PrismFrame;
import changmin.changmin_villager_turret.prism.PrismMageEntity;
import changmin.changmin_villager_turret.prism.PrismSpell;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static changmin.changmin_villager_turret.prism.client.PrismInk.GLASS;
import static changmin.changmin_villager_turret.prism.client.PrismInk.RAINBOW;
import static changmin.changmin_villager_turret.prism.client.PrismInk.WHITE;
import static changmin.changmin_villager_turret.prism.client.PrismInk.clamp;
import static changmin.changmin_villager_turret.prism.client.PrismInk.ease;
import static changmin.changmin_villager_turret.prism.client.PrismInk.out;

/** 스킬마다의 빛. 시각은 스킬을 시작한 뒤의 초이고, 자리는 스킬의 자리표({@link PrismSpell#frame})에서 16칸 = 1블록입니다. */
final class PrismScenes {

    private static final double TAU = Math.PI * 2.0D;
    /** 구 위에 점을 고르게 놓는 각도 */
    private static final double GOLDEN = 2.39996D;
    private static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);
    private static final int SKY = 0x5CC8FF;
    private static final int PALE = 0x9FE8FF;
    private static final int LILAC = 0xCDB8FF;
    private static final int[] EMBER = {0xFF6A7A, 0xFFA24C, 0xFFE45C};
    private static final int[] SPARKLE = {0xCCF4FF, 0xFFFFFF, 0x86DCF8, 0xFF6A7A, 0xFFA24C, 0xFFE45C, 0x7CF08C, 0x5CC8FF, 0xB48CFF};
    private static final int[] BRIGHT = {WHITE, 0xFF6A7A, 0xFFA24C, 0xFFE45C, 0x7CF08C, 0x5CC8FF, 0xB48CFF};
    private static final int SPIKES = 46;

    private final PrismStage stage;
    private final PrismMageEntity hero;
    private final PrismBits bits;
    /** 날아가는 중이거나 앞에 띄운 프리즘의 자리 */
    final Vec3[] flying = {Vec3.ZERO, Vec3.ZERO, Vec3.ZERO};

    // 지금 그리는 장면
    private PrismInk ink;
    private PrismFrame frame;
    private double t;
    private double dt;
    private long seen = Long.MIN_VALUE;
    private double last;
    private double firedAt;
    private double lastDeath = -1.0D;
    private List<PrismSpell.Hop> hops = List.of();
    /** 하늘의 눈이 훑는 길의 땅 높이(칸) */
    private final double[] ground = new double[SPIKES];
    private static final double GIANT_HIGH = 62.0D;

    /** 얼어붙은 적과 마지막으로 본 자리, 크기 */
    private record Ice(Vec3 at, float wide, float tall, double from) {}
    private final Map<Integer, Ice> ices = new HashMap<>();
    private final Map<Integer, Double> dazed = new HashMap<>();

    PrismScenes(PrismStage stage) {
        this.stage = stage;
        this.hero = stage.hero;
        this.bits = stage.bits;
    }

    /** 새 스킬이면 그 스킬에서만 쓰는 것을 미리 셈해 둡니다. */
    void open() {
        PrismSpell spell = this.hero.spell();
        if (spell == null || spell.time() == this.seen) return;
        double t = this.hero.spellTime(this.stage.partialTick);
        this.seen = spell.time();
        this.last = t < 1.0D ? -1.0D : t;
        this.firedAt = -1.0D;
        if (spell.kind() == PrismSpell.Kind.CAGE) this.hops = PrismSpell.hops(spell.seed());
        if (spell.kind() != PrismSpell.Kind.GAZE) return;
        for (int i = 0; i < SPIKES; i++) {
            Vec3 at = spell.frame().world(PrismSpell.sweep((i >> 1) / 22.5D));
            this.ground[i] = (Foes.ground(this.hero.level(), at.add(0.0D, 1.2D, 0.0D), null).y - spell.to().y) * 16.0D;
        }
    }

    // ── 보조 ──

    private boolean hit(double at) { return this.last < at && this.t >= at; }

    private static Vec3 v(double x, double y, double z) { return new Vec3(x, y, z); }

    private static double hump(double a, double b, double t) { return Math.sin(Math.PI * clamp((t - a) / (b - a))); }

    private Vec3 in(Vec3 world) { return this.frame.local(world); }

    /** at부터 until까지 나가는 빛. grow 동안 뻗고 fade 동안 가늘어집니다. */
    private void ray(Vec3 a, Vec3 b, double at, double until, double width, int colour, double grow, double fade) {
        if (this.t < at || this.t > until + fade) return;
        double left = 1.0D - clamp((this.t - until) / fade);
        this.ink.beam(a, a.lerp(b, clamp((this.t - at) / grow)), width * (0.35D + 0.65D * left) * (1.0D + 0.7D * clamp(1.0D - (this.t - at) / 0.1D)), colour, left);
    }

    /** 눈에서 터지는 발사 섬광: 여덟 갈래 빛살과 고리 */
    private void muzzle(Vec3 at, Vec3 to, double k, int colour, double size) {
        if (k <= 0.0D || k >= 1.0D) return;
        Vec3 way = to.subtract(at).normalize(), x = PrismInk.side(way), y = way.cross(x);
        double g = out(k), f = 1.0D - k;
        this.ink.ball(at, (3.5D + 5.0D * g) * size, colour, f);
        for (int i = 0; i < 8; i++) {
            double a = i * TAU / 8.0D + 0.2D, length = (i % 2 == 1 ? 8.0D : 15.0D) * size;
            Vec3 out = x.scale(Math.cos(a)).add(y.scale(Math.sin(a))).add(way.scale(0.35D)).normalize();
            this.ink.beam(at.add(out.scale(length * g * 0.55D)), at.add(out.scale(length * (0.35D + 0.8D * g))), 1.5D * f * size, i % 2 == 1 ? RAINBOW[i * 2 % 6] : WHITE, f * 1.6D);
        }
        this.ink.hoop(at.add(way.scale(3.0D + 9.0D * g)), to, (2.0D + 9.0D * g) * size, colour, f * 1.2D, 1.0D);
    }

    /** 빛줄기를 감고 앞으로 나아가는 여섯 빛깔 조각 */
    private void wind(Vec3 a, Vec3 b, double head, double radius, double k) {
        if (k <= 0.02D) return;
        double length = a.distanceTo(b);
        Vec3 way = b.subtract(a).normalize(), x = PrismInk.side(way), y = way.cross(x);
        int count = (int) Mth.clamp(length * 0.75D, 36.0D, 160.0D);
        for (int i = 0; i < count; i++) {
            double s = (i * length / count + this.t * 95.0D) % length;
            if (s > head * length) continue;
            double turn = (i % 6) * TAU / 6.0D + s * 0.075D - this.t * 5.0D, far = radius * (1.0D + 0.16D * Math.sin(i * 5.3D)) * clamp(s / 14.0D), size = 1.05D * k * (0.65D + 0.5D * Math.abs(Math.sin(i * 3.7D)));
            this.ink.spark(a.add(way.scale(s)).add(x.scale(Math.cos(turn) * far)).add(y.scale(Math.sin(turn) * far)), x.scale(size), y.scale(size), way.scale(size * 3.4D), i % 11 == 0 ? WHITE : RAINBOW[i % 6]);
        }
    }

    /** 사방에서 at으로 빨려 드는 알갱이 */
    private void charge(Vec3 at, double from, double until, double far, int[] colours) {
        if (this.t < from || this.t > until) return;
        for (int n = this.bits.count(120.0D, this.dt); n > 0; n--) {
            Vec3 off = v(this.bits.spread(1.0D), this.bits.spread(1.0D), this.bits.spread(1.0D)).normalize().scale(far);
            this.bits.bit(at.add(off), off.scale(-4.0D), colours[(int) (this.bits.roll() * colours.length)], 1.1D, 0.24D, 0.0D);
        }
    }

    /** 한 점에서 공처럼 고르게 뻗어 나가는 빛 */
    private void rays(Vec3 at, int count, double low, double far, double width, double k, double alpha) {
        for (int i = 0; i < count; i++) {
            double y = 1.0D - (1.0D - low) * (i + 0.5D) / count, a = i * GOLDEN, r = Math.sqrt(Math.max(0.0D, 1.0D - y * y)), g = out(k), reach = far * (0.75D + 0.25D * Math.sin(i * 7.0D));
            Vec3 way = v(Math.cos(a) * r, y, Math.sin(a) * r), from = at.add(way.scale(5.0D + (reach - 5.0D) * clamp(g * 1.9D - 0.95D))), to = at.add(way.scale(5.0D + (reach - 5.0D) * g));
            if (to.y > 0.5D) this.ink.beam(from, to, width * (1.0D - k * 0.6D), RAINBOW[i % 6], alpha);
        }
    }

    // ── 그리기 ──

    void draw(PrismInk ink, double dt) {
        this.ink = ink;
        this.dt = dt;
        marks();
        if (this.hero.isDeadOrDying()) {
            death((this.hero.deathTime + this.stage.partialTick - 3.0D) / 20.0D);
            return;
        }
        if (this.hero.isRunning()) trail();
        PrismSpell spell = this.hero.spell();
        if (spell == null) return;
        this.t = this.hero.spellTime(this.stage.partialTick);
        if (this.t > 7.0D) return;
        if (this.t < this.last) this.last = this.t;
        this.frame = spell.kind() == PrismSpell.Kind.BEAM || spell.kind() == PrismSpell.Kind.RAYS || spell.kind() == PrismSpell.Kind.PRISMS || spell.kind() == PrismSpell.Kind.FLASH
                ? new PrismFrame(spell.from(), 0.0D) : spell.frame();
        ink.frame(this.frame);
        this.bits.frame(this.frame);
        Vec3 eye = in(this.stage.eye);
        switch (spell.kind()) {
            case BEAM -> beam(spell, eye);
            case RAYS -> sixRays(spell, eye);
            case SPLIT -> split(spell, eye);
            case PRISMS -> prisms();
            case FLASH -> flash();
            case CAGE -> cage(eye);
            case CLONE -> clone(spell);
            case GAZE -> gaze(spell);
        }
        this.last = this.t;
    }

    /** 날아갈 때 옷자락에서 떨어지는 빛 */
    private void trail() {
        PrismFrame here = PrismFrame.facing(this.hero.getPosition(this.stage.partialTick), Vec3.directionFromRotation(0.0F, this.hero.yBodyRot));
        this.bits.frame(here);
        for (int n = this.bits.count(36.0D, this.dt); n > 0; n--) this.bits.bit(v(this.bits.spread(5.0D), 3.0D + this.bits.roll() * 14.0D, 6.0D), v(this.bits.spread(3.0D), 2.0D, 12.0D), this.bits.rainbow(), 1.2D, 0.6D, 0.0D);
    }

    // ── 빛줄기 ──

    private void beam(PrismSpell spell, Vec3 eye) {
        double fire = PrismSpell.BEAM_FIRE, end = PrismSpell.BEAM_END;
        Vec3 aim = in(spell.to()).add(0.0D, 18.0D, 0.0D);
        if (spell.fired()) {
            if (this.firedAt < 0.0D) this.firedAt = Math.max(fire, Math.min(this.t, fire + 0.15D));
            aim = in(spell.points().get(0));
        }
        Vec3 way = aim.subtract(eye).normalize();
        // 모으기: 여섯 빛깔 실이 눈으로 빨려 들고 빛 덩이가 커집니다
        if (this.t > 0.06D && this.t < fire && this.firedAt < 0.0D) {
            double k = clamp((this.t - 0.06D) / 0.36D);
            Vec3 at = eye.add(way.scale(1.5D));
            this.ink.ball(at, 1.0D + 5.5D * k * k + 0.5D * Math.sin(this.t * 60.0D), SKY, k);
            this.ink.hoop(at, aim, 13.0D * (1.0D - k) + 2.5D, 0xBFEFFF, k * 0.9D, 1.0D);
            for (int i = 0; i < 12; i++) {
                double u = (this.t * 3.4D + i * 0.381D) % 1.0D, a = i * 2.4D + u * 1.6D, far = 15.0D * Math.pow(1.0D - u, 1.3D) + 1.5D;
                Vec3 x = PrismInk.side(way), out = x.scale(Math.cos(a)).add(way.cross(x).scale(Math.sin(a))).add(way.scale(0.25D + 0.25D * (i % 3))).normalize();
                this.ink.beam(at.add(out.scale(far + 4.5D * (1.0D - u))), at.add(out.scale(far)), 0.95D, RAINBOW[i % 6], k * 1.4D * Math.sin(Math.PI * u));
            }
        }
        if (this.firedAt < 0.0D) return;
        double from = this.firedAt;
        muzzle(eye.add(way.scale(1.5D)), aim, (this.t - from) / 0.3D, PALE, 1.15D);
        if (spell.via().length > 0) {
            bent(spell, eye, from);
            return;
        }
        // 발사: 가늘게 뻗은 뒤 굵어지고, 끝날 때는 실처럼 가늘어집니다
        double left = 1.0D - ease((this.t - end) / 0.2D);
        if (this.t >= from && this.t < end + 0.22D) {
            double width = (1.6D + 4.9D * out((this.t - from - 0.03D) / 0.1D) + 2.4D * hump(from + 0.05D, from + 0.2D, this.t)) * (0.12D + 0.88D * left);
            this.ink.beam(eye, eye.lerp(aim, clamp((this.t - from) / 0.09D)), width, SKY, 0.25D + 0.75D * left);
            wind(eye, aim, clamp((this.t - from) / 0.09D), 5.6D + 5.0D * (1.0D - left), clamp((this.t - from) / 0.08D) * left);
            this.ink.ball(eye.add(way), 4.0D * left + 0.5D * Math.sin(this.t * 70.0D), SKY, 0.8D * left);
            for (int i = 0; i < 4; i++) {
                double u = (this.t - from - 0.02D - i * 0.095D) / 0.3D;
                if (u > 0.0D && u < 1.0D) this.ink.hoop(eye.lerp(aim, u * 0.92D), aim, 4.5D + 6.5D * u, i % 2 == 0 ? PALE : WHITE, 1.5D * (1.0D - u), 3.0D);
            }
            if (this.t > from + 0.09D) end(aim, way, left);
        }
        double length = eye.distanceTo(aim);
        for (int i = 0; i < spell.foes().length; i++) {
            Entity foe = this.hero.level().getEntity(spell.foes()[i]);
            if (foe != null) pierced(foe, i, eye, way, length, from + 0.03D + i * 0.022D, end);
        }
        // 사라지기: 빛이 지나간 자리에 알갱이가 남아 떠오릅니다
        if (hit(end + 0.06D)) for (int i = 0; i < 60; i++) {
            Vec3 at = eye.lerp(aim, 0.03D + 0.9D * this.bits.roll()).add(this.bits.spread(3.5D), this.bits.spread(3.5D), this.bits.spread(3.5D));
            this.bits.bit(at, v(this.bits.spread(4.0D), 4.0D + this.bits.roll() * 9.0D, this.bits.spread(4.0D)).add(way.scale(6.0D)), i % 4 == 0 ? WHITE : RAINBOW[i % 6], 0.9D + this.bits.roll() * 0.7D, 0.5D + this.bits.roll() * 0.6D, -4.0D);
        }
    }

    /** 빛이 벽이나 땅에 닿은 자리 */
    private void end(Vec3 at, Vec3 way, double left) {
        this.ink.ball(at.subtract(way), (5.0D + Math.sin(this.t * 55.0D)) * left, PALE, 0.8D * left);
        for (int n = this.bits.count(70.0D * left, this.dt); n > 0; n--) this.bits.bit(at.subtract(way), v(this.bits.spread(24.0D), this.bits.roll() * 28.0D, this.bits.spread(24.0D)).subtract(way.scale(14.0D)), this.bits.rainbow(), 1.1D, 0.4D, 60.0D);
    }

    /** 꿰뚫린 적: 빛이 들어간 자리에서 고리와 빛살이 튑니다. */
    private void pierced(Entity foe, int i, Vec3 eye, Vec3 way, double length, double from, double end) {
        double k = this.t - from;
        if (k <= 0.0D || this.t > end + 0.05D && k > 0.32D) return;
        Vec3 middle = in(foe.getPosition(this.stage.partialTick)).add(0.0D, foe.getBbHeight() * 9.0D, 0.0D);
        Vec3 at = eye.add(way.scale(Math.min(length, Math.max(0.0D, middle.subtract(eye).dot(way) - foe.getBbWidth() * 8.0D)))), x = PrismInk.side(way), y = way.cross(x);
        if (k < 0.32D) {
            double u = k / 0.32D;
            this.ink.hoop(at, at.add(way), 4.0D + 13.0D * out(u), RAINBOW[i * 2 % 6], 1.5D * (1.0D - u), 1.6D);
            this.ink.ball(at, 4.0D + 5.0D * out(u), SKY, 1.0D - u);
        }
        if (this.t < end + 0.05D) {
            this.ink.ball(at, 3.8D + 0.8D * Math.sin(this.t * 55.0D + i), SKY, 0.6D);
            for (int n = 0; n < 6; n++) {
                double a = n * TAU / 6.0D + i + Math.floor(this.t * 22.0D) * 1.7D, u = (this.t * 7.0D + n * 0.37D) % 1.0D;
                Vec3 out = x.scale(Math.cos(a)).add(y.scale(Math.sin(a))).subtract(way.scale(0.55D)).normalize();
                this.ink.beam(at.add(out.scale(3.0D + 9.0D * u)), at.add(out.scale(6.0D + 12.0D * u)), 1.1D * (1.0D - u), RAINBOW[(n + i) % 6], 1.5D * (1.0D - u));
            }
            for (int n = this.bits.count(60.0D, this.dt); n > 0; n--) this.bits.bit(at, v(this.bits.spread(22.0D), this.bits.roll() * 34.0D, this.bits.spread(22.0D)).subtract(way.scale(18.0D)), this.bits.roll() < 0.3D ? WHITE : this.bits.rainbow(), 1.2D, 0.4D, 60.0D);
        }
        if (hit(from)) this.bits.burst(at, 16, 40.0D, BRIGHT, 1.4D, 0.5D, 60.0D);
    }

    /** 프리즘을 차례로 거치며 꺾이고, 프리즘마다 색을 나눠 적을 맞히는 빛 */
    private void bent(PrismSpell spell, Vec3 eye, double from) {
        Vec3[] at = {eye, in(spell.points().get(0)), in(spell.points().get(1)), in(spell.points().get(2))};
        int[] colours = {0xBFF0FF, 0xDCF8FF, 0xDCF8FF};
        for (int i = 0; i < 3; i++) {
            ray(at[i], at[i + 1], from + i * 0.07D, from + 0.42D, 4.0D, colours[i], 0.06D, 0.14D);
            double k = this.t - from - 0.07D * (i + 1);
            if (k <= 0.0D || k >= 0.5D) continue;
            this.ink.ball(at[i + 1], 7.5D + Math.sin(this.t * 40.0D), LILAC, 2.0D - 4.0D * k);
            this.ink.hoop(at[i + 1], at[i], 5.0D + 26.0D * k, WHITE, 1.0D - 2.0D * k, 1.0D);
        }
        for (int i = 0; i < spell.via().length && 3 + i < spell.points().size(); i++) {
            int prism = spell.via()[i];
            double start = from + 0.07D * (prism + 1);
            Vec3 end = in(spell.points().get(3 + i));
            int colour = RAINBOW[(i * 2 + prism + 1) % 6];
            ray(at[prism + 1], end, start, from + 0.46D, 4.4D, colour, 0.06D, 0.16D);
            Entity foe = i < spell.foes().length ? this.hero.level().getEntity(spell.foes()[i]) : null;
            Vec3 spot = foe == null ? end : in(foe.getPosition(this.stage.partialTick)).add(0.0D, foe.getBbHeight() * 10.0D, 0.0D);
            if (hit(start + 0.05D)) this.bits.burst(spot, 22, 38.0D, new int[]{colour, colour, WHITE}, 1.8D, 0.55D, 60.0D);
            double k = (this.t - start - 0.05D) / 0.35D;
            if (k > 0.0D && k < 1.0D) this.ink.hoop(spot, at[prism + 1], 4.0D + 12.0D * out(k), colour, 1.4D * (1.0D - k), 1.6D);
        }
    }

    // ── 여섯 갈래 빛 ──

    private void sixRays(PrismSpell spell, Vec3 eye) {
        double fire = PrismSpell.RAYS_FIRE;
        if (!spell.fired()) {
            charge(eye, 0.1D, fire, 13.0D, RAINBOW);
            double k = ease((this.t - 0.1D) / 0.8D);
            this.ink.ball(eye, 1.0D + 6.0D * k + 0.5D * Math.sin(this.t * 60.0D), WHITE, k);
            // 여섯 조각에서 눈으로 색실이 이어집니다
            for (int i = 0; i < 6; i++) this.ink.beam(in(this.stage.orbs[i]), eye, 1.1D * k, RAINBOW[i], 0.9D * k);
            return;
        }
        if (this.firedAt < 0.0D) {
            this.firedAt = Math.max(fire, Math.min(this.t, fire + 0.15D));
            this.bits.burst(eye, 34, 46.0D, BRIGHT, 1.8D, 0.6D, 40.0D);
        }
        Vec3 middle = Vec3.ZERO;
        for (int i = 0; i < 6; i++) {
            Vec3 end = in(spell.points().get(i));
            middle = middle.add(end.subtract(eye).normalize());
            ray(eye, end, this.firedAt, PrismSpell.RAYS_END, 5.0D, RAINBOW[i], 0.08D, 0.25D);
            if (hit(this.firedAt + 0.08D)) this.bits.burst(end, 10, 30.0D, new int[]{RAINBOW[i], WHITE}, 1.6D, 0.5D, 60.0D);
        }
        muzzle(eye, eye.add(middle), (this.t - this.firedAt) / 0.4D, WHITE, 1.4D);
        for (int i = 0; i < spell.foes().length; i++) {
            Entity foe = this.hero.level().getEntity(spell.foes()[i]);
            if (foe == null) continue;
            Vec3 at = in(foe.getPosition(this.stage.partialTick)).add(0.0D, foe.getBbHeight() * 10.0D, 0.0D);
            if (hit(this.firedAt + 0.06D)) this.bits.burst(at, 22, 44.0D, new int[]{RAINBOW[i % 6], RAINBOW[i % 6], WHITE}, 2.0D, 0.6D, 60.0D);
            double k = (this.t - this.firedAt - 0.06D) / 0.4D;
            if (k > 0.0D && k < 1.0D) this.ink.hoop(at, eye, 4.0D + 14.0D * out(k), RAINBOW[i % 6], 1.5D * (1.0D - k), 1.6D);
        }
    }

    // ── 빛 나누기 ──

    private void split(PrismSpell spell, Vec3 eye) {
        double fire = PrismSpell.SPLIT_FIRE, end = PrismSpell.SPLIT_END;
        Vec3 hold = Vec3.ZERO, prism = in(this.flying[0]);
        charge(prism, 0.1D, 0.5D, 13.0D, RAINBOW);
        if (hit(2.24D)) this.bits.burst(hold, 26, 30.0D, SPARKLE, 1.8D, 0.6D, 60.0D);
        ray(eye, hold, fire, end, 4.0D, 0xBFF0FF, 0.06D, 0.12D);
        muzzle(eye, hold, (this.t - fire) / 0.28D, PALE, 0.8D);
        if (this.t > fire + 0.07D && this.t < end) {
            double u = this.t * 2.6D % 1.0D;
            this.ink.ball(hold, 8.5D + Math.sin(this.t * 40.0D), LILAC, 1.0D);
            this.ink.hoop(hold, eye, 6.0D + 14.0D * u, WHITE, 0.8D * (1.0D - u), 1.0D);
        }
        if (!spell.fired()) return;
        double open = fire + 0.07D;
        for (int i = 0; i < 6; i++) {
            // 한 줄로 나왔다가 부채처럼 벌어집니다
            Vec3 to = in(spell.points().get(i));
            double angle = Math.atan2(to.x, -to.z) * ease((this.t - open) / 0.22D), far = to.horizontalDistance();
            ray(hold, v(Math.sin(angle) * far, to.y, -Math.cos(angle) * far), open, end, 5.2D, RAINBOW[i], 0.07D, 0.2D);
            if (this.t > open + 0.2D && this.t < end) end(to, to.normalize(), 0.6D);
        }
        for (int id : spell.foes()) {
            Entity foe = this.hero.level().getEntity(id);
            if (foe == null || this.t > end) continue;
            Vec3 at = in(foe.getPosition(this.stage.partialTick)).add(0.0D, foe.getBbHeight() * 10.0D, 0.0D);
            int colour = RAINBOW[Mth.clamp((int) Math.round(Math.atan2(at.x, -at.z) / PrismSpell.FAN_ANGLE + 2.5D), 0, 5)];
            for (int n = this.bits.count(60.0D, this.dt); n > 0; n--) this.bits.bit(at, v(this.bits.spread(18.0D), this.bits.roll() * 26.0D, this.bits.roll() * 30.0D), colour, 1.5D, 0.32D, 60.0D);
        }
    }

    // ── 떠다니는 프리즘 ──

    private void prisms() {
        for (int i = 0; i < 3; i++) {
            double k = (this.t - 0.5D - i * 0.06D) / 0.5D;
            Vec3 at = in(this.flying[i]);
            if (k > 0.0D && k < 0.8D) for (int n = this.bits.count(60.0D, this.dt); n > 0; n--) this.bits.bit(at, Vec3.ZERO, RAINBOW[(i * 2 + (int) (this.t * 40.0D)) % 6], 1.5D, 0.35D, 0.0D);
            if (hit(1.02D + i * 0.06D)) this.bits.burst(at, 14, 20.0D, new int[]{GLASS[0], GLASS[1], GLASS[2], RAINBOW[i * 2]}, 1.3D, 0.4D, 10.0D);
        }
    }

    // ── 눈부신 섬광 ──

    private void flash() {
        double pop = PrismSpell.FLASH_POP;
        Vec3 at = v(0.0D, 20.0D, 0.0D);
        if (this.t < pop - 0.08D) for (int n = this.bits.count(180.0D, this.dt); n > 0; n--) {
            Vec3 off = v(this.bits.spread(1.0D), this.bits.spread(1.0D), this.bits.spread(1.0D)).normalize().scale(26.0D);
            this.bits.bit(at.add(off), off.scale(-3.4D), this.bits.rainbow(), 1.6D, 0.28D, 0.0D);
        }
        double k = (this.t - pop) / 0.5D;
        if (k > 0.0D && k < 1.0D) {
            for (int i = 0; i < 54; i++) {
                double y = 1.0D - 2.0D * (i + 0.5D) / 54.0D, a = i * GOLDEN, r = Math.sqrt(1.0D - y * y), g = out(k), far = 74.0D * (0.75D + 0.25D * Math.sin(i * 7.0D));
                Vec3 way = v(Math.cos(a) * r, y * 0.8D + 0.12D, Math.sin(a) * r).normalize(), from = at.add(way.scale(5.0D + (far - 5.0D) * clamp(g * 1.9D - 0.95D))), to = at.add(way.scale(5.0D + (far - 5.0D) * g));
                if (to.y > 0.5D) this.ink.beam(from, to, 3.4D * (1.0D - k * 0.6D), i % 4 == 0 ? 0xDFF8FF : RAINBOW[i % 6], 2.4D - 2.4D * k);
            }
            this.ink.ball(at, 10.0D + 26.0D * out(k), WHITE, 1.2D - 1.6D * k);
            for (int i = 0; i < 2; i++) this.ink.hoop(at, at.add(i == 0 ? UP : v(0.4D, 1.0D, 0.3D)), 10.0D + 62.0D * out(k), i == 0 ? WHITE : PALE, 1.3D - 1.7D * k, 2.0D);
        }
        if (hit(pop)) this.bits.burst(at, 60, 66.0D, BRIGHT, 2.2D, 0.8D, 20.0D);
    }

    // ── 궁극기 1: 거울 감옥 ──

    private void cage(Vec3 eye) {
        double radius = PrismSpell.CAGE_RADIUS, high = PrismSpell.CAGE_HEIGHT, near = radius * Math.cos(Math.PI / 6.0D);
        double fire = PrismSpell.CAGE_FIRE, quiet = PrismSpell.CAGE_HUSH, crack = PrismSpell.CAGE_BREAK, shut = PrismSpell.CAGE_SHUT;
        double heat = clamp((this.t - fire) / (quiet - fire)), hush = this.t > quiet && this.t < crack ? (this.t - quiet) / (crack - quiet) : 0.0D;
        Vec3 middle = v(0.0D, 22.0D, 0.0D);

        // 튕긴 벽은 그 빛의 색으로 달아오릅니다
        double[] glow = new double[6];
        int[] colours = new int[6];
        Arrays.fill(colours, 0x86DCF8);
        for (int i = 0; i < this.hops.size(); i++) {
            PrismSpell.Hop hop = this.hops.get(i);
            double k = this.t - hop.time();
            if (k < 0.0D || this.t > crack) continue;
            int colour = RAINBOW[i % 6];
            if (k < 0.28D) {
                glow[hop.wall()] = Math.max(glow[hop.wall()], 1.0D - k / 0.28D);
                colours[hop.wall()] = colour;
            }
            if (k < 0.3D) {
                double u = k / 0.3D, a = PrismSpell.wall(hop.wall());
                this.ink.hoop(hop.at(), hop.at().add(Math.cos(a), 0.0D, Math.sin(a)), 2.0D + 11.0D * out(u), colour, 1.5D * (1.0D - u), 2.0D);
                this.ink.ball(hop.at(), 4.0D + 3.0D * u, colour, 1.0D - u);
            }
            if (hit(hop.time())) this.bits.burst(hop.at(), 7, 30.0D, new int[]{colour, WHITE}, 1.3D, 0.35D, 60.0D);
            if (i + 1 < this.hops.size() && this.t < quiet + 0.05D) {
                PrismSpell.Hop next = this.hops.get(i + 1);
                ray(hop.at(), next.at(), hop.time(), Math.min(quiet, next.time() + 0.2D + 0.5D * heat), 4.4D, colour, next.time() - hop.time(), 0.1D);
            }
        }
        if (this.t > 0.4D && this.t < crack) walls(radius, high, near, heat, hush, glow, colours);
        if (hit(shut)) for (int i = 0; i < 6; i++) this.bits.burst(v(Math.cos(i * TAU / 6.0D) * radius, high, Math.sin(i * TAU / 6.0D) * radius), 7, 26.0D, GLASS, 1.6D, 0.5D, 60.0D);
        if (this.t > shut && this.t < shut + 0.36D) {
            double u = (this.t - shut) / 0.36D;
            this.ink.hoop(v(0.0D, high, 0.0D), v(0.0D, high + 9.0D, 0.0D), radius + 14.0D * out(u), 0xCCF4FF, 1.3D * (1.0D - u), 3.0D);
        }

        // 눈에서 나간 빛이 벽으로 들어갑니다
        Vec3 door = this.hops.isEmpty() ? middle : this.hops.get(0).at();
        if (this.t > 1.28D && this.t < fire) {
            double k = (this.t - 1.28D) / 0.3D;
            this.ink.ball(eye, 1.0D + 4.0D * k * k, SKY, k);
            this.ink.hoop(eye, door, 13.0D * Math.max(0.0D, 1.0D - k) + 2.0D, 0xBFEFFF, k, 1.0D);
        }
        ray(eye, door, fire, quiet - 0.12D, 4.2D + 1.6D * heat, SKY, 0.08D, 0.1D);
        muzzle(eye, door, (this.t - fire) / 0.3D, PALE, 1.1D);

        // 숨을 죽인 순간: 빛이 모두 한가운데로 모입니다
        if (hush > 0.0D) {
            this.ink.ball(middle, 3.0D + 13.0D * hush * hush + Math.sin(this.t * 70.0D), WHITE, 1.0D);
            for (int i = 0; i < 18; i++) {
                double a = i * 2.4D, far = 36.0D * (1.0D - hush);
                Vec3 out = v(Math.cos(a), (i * 7 % 18 / 9.0D - 1.0D) * 0.7D, Math.sin(a));
                this.ink.beam(middle.add(out.scale(far + 9.0D * (1.0D - hush))), middle.add(out.scale(far)), 2.4D, RAINBOW[i % 6], 1.4D * (1.0D - hush * 0.6D));
            }
        }
        if (hit(crack)) crack(near, high, middle);
        double k = this.t - crack;
        if (k <= 0.0D || k >= 0.8D) return;
        this.ink.ball(middle, 12.0D + 40.0D * out(k / 0.5D), LILAC, 1.2D - 2.0D * k);
        for (int i = 0; i < 3; i++) this.ink.hoop(middle, middle.add(i == 0 ? UP : i == 1 ? v(0.5D, 1.0D, 0.3D) : v(-0.6D, 1.0D, 0.2D)), 14.0D + 70.0D * out(k / 0.7D), i == 0 ? WHITE : RAINBOW[i == 1 ? 4 : 0], 1.4D - 1.9D * k, 2.0D);
        rays(middle, 34, -0.2D, 92.0D, 5.5D * (1.0D - k), k / 0.6D, 2.4D - 3.0D * k);
    }

    /** 육각 유리벽 여섯 장이 차례로 땅에서 솟고, 뾰족한 지붕이 내려와 닫힙니다. */
    private void walls(double radius, double high, double near, double heat, double hush, double[] glow, int[] colours) {
        double size = 1.0D - 0.06D * ease(hush * 1.6D) + 0.05D * clamp((hush - 0.82D) / 0.18D);
        int[] order = {2, 1, 0, 3, 4, 5};
        int edge = 0xDFF8FF;
        for (int i = 0; i < 6; i++) {
            double start = 0.5D + order[i] * 0.08D, k = clamp((this.t - start) / 0.3D), up = 1.0D - Math.pow(1.0D - k, 3.0D) + 0.06D * Math.sin(Math.PI * clamp((this.t - start - 0.3D) / 0.16D));
            if (k <= 0.0D) continue;
            double a = PrismSpell.wall(i), g = Math.max(glow[i], 0.75D * hush), tall = high * clamp(up) * size, half = radius * size / 2.0D;
            Vec3 out = v(Math.cos(a), 0.0D, Math.sin(a)), side = v(-Math.sin(a), 0.0D, Math.cos(a)), foot = out.scale(near * size);
            if (k < 1.0D) for (int n = this.bits.count(180.0D, this.dt); n > 0; n--) this.bits.bit(foot.add(side.scale(this.bits.spread(half))).add(0.0D, 1.0D, 0.0D), v(this.bits.spread(8.0D), 20.0D + this.bits.roll() * 24.0D, this.bits.spread(8.0D)), n % 3 == 0 ? 0x9A8FC0 : 0xCCF4FF, 2.0D, 0.5D, 60.0D);
            this.ink.glass(foot.add(0.0D, tall / 2.0D, 0.0D), side.scale(half * 2.0D), UP.scale(tall), out.scale(1.6D), colours[i], 0.2D + 0.1D * heat + 0.42D * g, 0.7D);
            for (int s = -1; s <= 1; s += 2) this.ink.solid(foot.add(side.scale(s * half)).add(0.0D, tall / 2.0D, 0.0D), side.scale(2.2D), UP.scale(tall), out.scale(2.2D), edge, 0.35D);
            this.ink.solid(foot.add(0.0D, tall, 0.0D), side.scale(half * 2.0D + 1.2D), UP.scale(2.2D), out.scale(2.2D), edge, 0.35D);
            this.ink.solid(foot.add(0.0D, 1.0D, 0.0D), side.scale(half * 2.0D + 1.2D), UP.scale(2.6D), out.scale(2.6D), edge, 0.35D);
            // 유리에 비친 빗금
            double[][] shine = {{-9.0D, 26.0D, 26.0D, 2.4D}, {-4.0D, 23.0D, 18.0D, 1.2D}, {12.0D, 14.0D, 14.0D, 1.8D}};
            for (double[] s : shine) if (tall > s[1] + s[2] / 2.0D) this.ink.glass(foot.add(side.scale(s[0])).add(0.0D, s[1], 0.0D), side.scale(0.83D * s[3]).add(0.0D, -0.56D * s[3], 0.0D), side.scale(0.56D * s[2]).add(0.0D, 0.83D * s[2], 0.0D), out.scale(1.9D), WHITE, 0.34D, 1.0D);
        }
        double down = clamp((this.t - 0.98D) / 0.26D);
        if (down <= 0.0D) return;
        double base = high * size + 46.0D * (1.0D - down * down), wide = (0.7D + 0.3D * down) * size;
        Vec3 top = v(0.0D, base + 27.0D * size, 0.0D);
        for (int i = 0; i < 6; i++) {
            Vec3 a = v(Math.cos(i * TAU / 6.0D) * radius * wide, base, Math.sin(i * TAU / 6.0D) * radius * wide), b = v(Math.cos((i + 1) * TAU / 6.0D) * radius * wide, base, Math.sin((i + 1) * TAU / 6.0D) * radius * wide);
            Vec3 way = top.subtract(a), x = PrismInk.side(way.normalize()), y = way.normalize().cross(x);
            this.ink.solid(a.add(top).scale(0.5D), x.scale(2.0D), y.scale(2.0D), way, edge, 0.35D);
            // 지붕면은 위로 갈수록 좁아지는 유리 띠 다섯 장
            Vec3 across = b.subtract(a), rise = top.subtract(a.add(b).scale(0.5D)), out = across.cross(rise).normalize();
            for (int n = 0; n < 5; n++) this.ink.glass(a.add(b).scale(0.5D).add(rise.scale((n + 0.5D) / 5.0D)), across.scale(1.0D - (n + 0.5D) / 5.0D), rise.scale(0.2D), out.scale(1.2D), 0x9FE4FF, 0.2D + 0.14D * heat + 0.25D * hush, 0.7D);
        }
    }

    /** 통째로 깨집니다: 벽과 지붕이 두께 있는 유리 조각으로 날아갑니다. */
    private void crack(double near, double high, Vec3 middle) {
        for (int i = 0; i < 6; i++) {
            double c = Math.cos(PrismSpell.wall(i)), s = Math.sin(PrismSpell.wall(i));
            for (int n = 0; n < 24; n++) {
                double side = (n % 4 - 1.5D) * 11.0D + this.bits.spread(3.0D), y = 4.0D + n / 4 * 7.0D + this.bits.roll() * 4.0D, speed = 34.0D + this.bits.roll() * 46.0D;
                this.bits.shard(v(c * near - s * side, y, s * near + c * side), v(c * speed - s * side * 1.2D, 12.0D + this.bits.roll() * 46.0D, s * speed + c * side * 1.2D),
                        3.0D + this.bits.roll() * 4.0D, this.bits.roll() < 0.45D ? this.bits.rainbow() : GLASS[n % 3], 1.1D + this.bits.roll() * 0.9D);
            }
        }
        for (int n = 0; n < 40; n++) {
            double a = this.bits.roll() * TAU, far = this.bits.roll() * 36.0D;
            this.bits.shard(v(Math.cos(a) * far, high + 24.0D - far * 0.6D, Math.sin(a) * far), v(Math.cos(a) * (20.0D + far), 34.0D + this.bits.roll() * 40.0D, Math.sin(a) * (20.0D + far)), 3.0D + this.bits.roll() * 4.0D, n % 2 == 0 ? this.bits.rainbow() : GLASS[n % 3], 1.2D + this.bits.roll() * 0.9D);
        }
        this.bits.burst(middle, 60, 84.0D, BRIGHT, 2.4D, 1.0D, 60.0D);
    }

    // ── 궁극기 2: 여섯 빛깔 분신 ──

    static double cloneSpin(double t) { return 2.9D * ease((t - PrismSpell.CLONE_GATHER) / 1.25D) + 0.1D * Math.max(0.0D, t - 1.4D); }

    static double cloneGather(double t) { return ease((t - PrismSpell.CLONE_END) / (PrismSpell.CLONE_JOIN - PrismSpell.CLONE_END - 0.02D)); }

    private void clone(PrismSpell spell) {
        double gather = PrismSpell.CLONE_GATHER, end = PrismSpell.CLONE_END, join = PrismSpell.CLONE_JOIN, spin = cloneSpin(this.t);
        Vec3 middle = v(0.0D, 20.0D, 0.0D), start = in(spell.from()).add(0.0D, 20.0D, 0.0D);
        if (this.t < 0.6D) for (int n = this.bits.count(180.0D, this.dt); n > 0; n--) {
            double a = this.bits.roll() * TAU, c = Math.cos(a), s = Math.sin(a);
            this.bits.bit(start.add(c * 16.0D, -16.0D + this.bits.roll() * 34.0D, s * 16.0D), v(-s * 40.0D - c * 26.0D, 10.0D, c * 40.0D - s * 26.0D), this.bits.rainbow(), 1.7D, 0.35D, 0.0D);
        }
        if (this.t > 0.5D && this.t < 0.9D) {
            double u = (this.t - 0.5D) / 0.4D;
            this.ink.ball(start, 7.0D + 14.0D * out(u), WHITE, 1.2D - 1.2D * u);
            this.ink.hoop(start, start.add(UP), 6.0D + 34.0D * out(u), 0xCCF4FF, 1.3D * (1.0D - u), 2.0D);
        }
        if (hit(0.6D)) this.bits.burst(start, 40, 46.0D, BRIGHT, 2.0D, 0.7D, 60.0D);

        for (int i = 0; i < 6; i++) {
            Vec3 eye = in(this.stage.cloneEyes[i]);
            double k = clamp((this.t - 0.58D - i * 0.035D) / 0.72D), a = i * TAU / 6.0D + Math.PI / 6.0D + spin, shot = PrismSpell.CLONE_SHOT + i * PrismSpell.CLONE_SHOT_GAP;
            if (k > 0.0D && k < 1.0D) for (int n = this.bits.count(120.0D, this.dt); n > 0; n--) this.bits.bit(eye.add(this.bits.spread(4.0D), -this.bits.roll() * 22.0D, this.bits.spread(4.0D)), v(0.0D, 2.0D, 0.0D), RAINBOW[i], 1.7D, 0.45D, 0.0D);
            if (this.t < gather) {
                Vec3 far = v(-Math.cos(a) * 34.0D, 14.0D, -Math.sin(a) * 34.0D);
                ray(eye, far, shot, shot + 0.26D, 4.2D, RAINBOW[i], 0.07D, 0.16D);
                muzzle(eye, far, (this.t - shot) / 0.25D, RAINBOW[i], 0.8D);
                if (this.t > shot - 0.3D && this.t < shot) this.ink.ball(eye, 4.0D * (1.0D - (shot - this.t) / 0.3D), RAINBOW[i], 1.0D);
                if (hit(shot + 0.07D)) this.bits.burst(far.lerp(eye, 0.35D), 12, 34.0D, new int[]{RAINBOW[i], WHITE}, 1.5D, 0.5D, 60.0D);
            } else if (this.t < end + 0.1D) {
                ray(eye, middle, gather, end - 0.02D, 4.6D, RAINBOW[i], 0.1D, 0.1D);
                muzzle(eye, middle, (this.t - gather) / 0.3D, RAINBOW[i], 0.9D);
            }
        }
        // 한데 모인 빛
        if (this.t > gather + 0.08D && this.t < join) {
            double c = clamp((this.t - gather - 0.08D) / (end - gather));
            this.ink.ball(middle, 5.0D + 11.0D * c + Math.sin(this.t * 60.0D), WHITE, 1.0D);
            this.ink.ball(middle, 9.0D + 17.0D * c, RAINBOW[(int) (this.t * 9.0D) % 6], 0.6D);
            for (int i = 0; i < 3; i++) this.ink.hoop(middle, middle.add(Math.sin(i * 2 + this.t * 3.0D), 1.0D, Math.cos(i * 2 + this.t * 3.0D)), 12.0D + 10.0D * c + 4.0D * i, RAINBOW[(i * 2 + 4) % 6], 0.8D, 1.5D);
            for (int n = this.bits.count(180.0D, this.dt); n > 0; n--) {
                double a = this.bits.roll() * TAU;
                this.bits.bit(middle, v(Math.cos(a) * 46.0D, (this.bits.roll() * 2.0D - 0.7D) * 34.0D, Math.sin(a) * 46.0D), this.bits.rainbow(), 1.8D, 0.5D, 60.0D);
            }
        }
        if (hit(join)) for (int colour : RAINBOW) this.bits.burst(middle, 20, 82.0D, new int[]{colour, colour, WHITE}, 2.8D, 1.1D, 60.0D);
        double k = this.t - join;
        if (k <= 0.0D || k >= 0.85D) return;
        this.ink.ball(middle, 14.0D + 34.0D * out(k / 0.5D), LILAC, 1.2D - 2.0D * k);
        for (int i = 0; i < 6; i++) {
            this.ink.hoop(v(0.0D, 5.0D + i * 7.0D, 0.0D), v(0.0D, 100.0D, 0.0D), (18.0D + 66.0D * out((k - i * 0.03D) / 0.6D)) * (1.0D - i * 0.1D), RAINBOW[i], 1.5D - 2.1D * k, 2.0D);
            double a = i * TAU / 6.0D + 1.2D * out(k), far = 26.0D * out(k / 0.5D);
            Vec3 foot = v(Math.cos(a) * far, 1.0D, Math.sin(a) * far);
            this.ink.beam(foot, foot.add(0.0D, 99.0D * out(k / 0.25D), 0.0D), 7.0D * (1.0D - k), RAINBOW[i], 2.2D - 2.7D * k);
        }
    }

    // ── 궁극기 3: 하늘의 눈 ──

    static double gazeUp(double t) { return out((t - 0.4D) / 0.8D) * (1.0D - ease((t - 5.0D) / 0.7D)); }

    static double gazeOpen(double t) {
        double blink = t > 3.68D && t < 3.96D ? Math.pow(hump(3.68D, 3.96D, t), 0.4D) : 0.0D;
        return ease((t - 1.36D) / 0.22D) * (1.0D - hump(1.72D, 1.86D, t)) * (1.0D - blink);
    }

    /** 하늘의 눈이 보는 자리(스킬의 자리표) */
    Vec3 gazeLook(double t) {
        if (t < 1.6D) return v(0.0D, 20.0D, 0.0D);
        if (t < 1.95D) return v(-50.0D + 100.0D * ease((t - 1.62D) / 0.16D), 10.0D, 0.0D);
        if (t < PrismSpell.GAZE_END + 0.1D) return PrismSpell.sweep((t - PrismSpell.GAZE_FIRE) / (PrismSpell.GAZE_END - PrismSpell.GAZE_FIRE));
        return v(10.0D, 5.0D, 0.0D);
    }

    /** 거대한 머리의 자리(월드). 마법사의 뒤쪽 하늘 */
    Vec3 giantAt(PrismFrame frame, PrismSpell spell, double t) {
        return frame.world(frame.local(spell.from()).add(0.0D, GIANT_HIGH + 1.6D * Math.sin(t * 2.2D) - 40.0D * (1.0D - gazeUp(t)), 40.0D));
    }

    private Vec3 spot(double u) {
        double u01 = clamp(u);
        return PrismSpell.sweep(u01).add(0.0D, this.ground[(int) Math.round(u01 * 22.0D) * 2], 0.0D);
    }

    private void gaze(PrismSpell spell) {
        double fire = PrismSpell.GAZE_FIRE, end = PrismSpell.GAZE_END, up = gazeUp(this.t);
        Vec3 giant = in(giantAt(this.frame, spell, this.t)), eye = in(this.stage.skyEye), look = gazeLook(this.t);
        if (up > 0.02D) {
            if (this.t < 1.2D) for (int n = this.bits.count(240.0D, this.dt); n > 0; n--) {
                double a = this.bits.roll() * TAU;
                this.bits.bit(v(giant.x + Math.cos(a) * 46.0D, giant.y - 22.0D + this.bits.roll() * 60.0D, giant.z + Math.sin(a) * 26.0D), v(-Math.cos(a) * 60.0D, 10.0D, -Math.sin(a) * 30.0D), this.bits.rainbow(), 2.6D, 0.5D, 0.0D);
            }
            // 머리 둘레를 도는 여섯 빛깔 기둥
            for (int i = 0; i < 6; i++) {
                double a = i * TAU / 6.0D + this.t * 1.1D;
                Vec3 at = v(giant.x + Math.cos(a) * 60.0D * up, giant.y + 26.0D + 44.0D * Math.sin(a) * up, giant.z + 14.0D);
                this.ink.beam(at.add(0.0D, 7.0D, 0.0D), at.add(0.0D, -7.0D, 0.0D), 5.0D, RAINBOW[i], up);
            }
            if (hit(1.4D)) this.bits.burst(eye, 34, 60.0D, SPARKLE, 2.6D, 0.8D, 10.0D);
            if (this.t > 1.38D && this.t < 1.95D) for (int i = 0; i < 3; i++) this.ink.hoop(eye, look, 10.0D + 60.0D * out((this.t - 1.38D) / 0.57D - i * 0.12D), i == 0 ? WHITE : RAINBOW[i * 2], 1.3D * (1.0D - (this.t - 1.38D) / 0.57D), 1.5D);
            if (this.t > 1.85D && this.t < fire) this.ink.ball(eye, 4.0D + 12.0D * Math.pow((this.t - 1.85D) / (fire - 1.85D), 2.0D), PALE, 1.0D);
        }
        double left = 1.0D - ease((this.t - end) / 0.16D);
        if (this.t >= fire && left > 0.02D) {
            double head = clamp((this.t - fire) / 0.1D);
            Vec3 at = spot((this.t - fire) / (end - fire));
            this.ink.beam(eye, eye.lerp(at, head), (12.0D + 1.5D * Math.sin(this.t * 50.0D)) * (0.15D + 0.85D * left), SKY, left);
            wind(eye, at, head, 10.0D, left);
            this.ink.ball(eye, 9.0D * left, PALE, 1.0D);
            if (this.t > fire + 0.1D) {
                this.ink.ball(at.add(0.0D, 4.0D, 0.0D), 15.0D + Math.sin(this.t * 60.0D), PALE, left);
                for (int i = 0; i < 2; i++) {
                    double q = (this.t * 3.2D + i / 2.0D) % 1.0D;
                    this.ink.hoop(at.add(0.0D, 2.0D + 5.0D * q, 0.0D), at.add(0.0D, 60.0D, 0.0D), 7.0D + 20.0D * q, i == 0 ? PALE : WHITE, (1.0D - q) * left, 3.0D);
                }
                for (int n = this.bits.count(240.0D, this.dt); n > 0; n--) {
                    double a = this.bits.roll() * TAU;
                    this.bits.bit(at.add(0.0D, 2.0D, 0.0D), v(Math.cos(a) * 34.0D, 34.0D + this.bits.roll() * 40.0D, Math.sin(a) * 34.0D), n % 4 == 0 ? WHITE : this.bits.rainbow(), 2.0D, 0.55D, 60.0D);
                }
            }
            muzzle(eye, at, (this.t - fire) / 0.35D, PALE, 2.4D);
        }
        // 지나간 길에 솟은 수정이 차례로 터집니다
        for (int i = 0; i < SPIKES; i++) {
            double u = (i >> 1) / 22.5D + (i & 1) * 0.012D, rise = fire + 0.1D + (end - fire) * u, boom = PrismSpell.GAZE_BOOM + 0.55D * u, side = (i & 1) == 1 ? 1.0D : -1.0D;
            double high = new double[]{13.0D, 20.0D, 9.0D, 16.0D}[i % 4];
            int colour = RAINBOW[(int) (clamp(u) * 5.99D)];
            Vec3 at = PrismSpell.sweep(u).add(side * 1.6D, this.ground[i], side * (3.5D + i % 3));
            if (this.t < boom) spike(at, high * out((this.t - rise) / 0.2D) * (1.0D + 0.12D * clamp((this.t - boom + 0.12D) / 0.12D)), 5.4D + i % 3, colour, 0.32D * side, i * 1.3D);
            if (!hit(boom)) continue;
            this.bits.burst(at.add(0.0D, high * 0.5D, 0.0D), 9, 50.0D, new int[]{colour, colour, WHITE}, 2.4D, 0.8D, 60.0D);
            for (int n = 0; n < 2; n++) this.bits.shard(at.add(0.0D, high * 0.6D, 0.0D), v(this.bits.spread(30.0D), 30.0D + this.bits.roll() * 46.0D, this.bits.spread(30.0D)), 3.4D, colour, 1.4D);
        }
        for (int i = 0; i < 9; i++) {
            double u = i / 8.0D, k = (this.t - PrismSpell.GAZE_BOOM - 0.55D * u) / 0.5D;
            if (k <= 0.0D || k >= 1.0D) continue;
            Vec3 at = spot(u);
            int colour = RAINBOW[(int) (u * 5.99D)];
            this.ink.beam(at, at.add(0.0D, 74.0D * out(k * 1.6D), 0.0D), 9.0D * (1.0D - k), colour, 2.0D - 2.0D * k);
            this.ink.ball(at.add(0.0D, 8.0D, 0.0D), 8.0D + 14.0D * out(k), colour, 1.1D * (1.0D - k));
            this.ink.hoop(at.add(0.0D, 5.0D, 0.0D), at.add(0.0D, 60.0D, 0.0D), 6.0D + 26.0D * out(k), colour, 1.2D * (1.0D - k), 2.0D);
        }
    }

    /** 땅에서 솟는 수정: 층층이 좁아지는 세 덩이. tilt만큼 옆(z)으로 기웁니다. */
    private void spike(Vec3 at, double high, double wide, int colour, double tilt, double turn) {
        if (high < 0.1D) return;
        double[][] tiers = {{1.0D, 0.52D, 0.0D}, {0.72D, 0.3D, 0.5D}, {0.38D, 0.2D, 0.8D}};
        Vec3 up = v(0.0D, Math.cos(tilt), Math.sin(tilt)), side = v(0.0D, -Math.sin(tilt), Math.cos(tilt)), across = v(1.0D, 0.0D, 0.0D);
        for (int i = 0; i < 3; i++) {
            double a = turn + i * 0.3D, size = tiers[i][0] * wide;
            Vec3 x = across.scale(Math.cos(a)).add(side.scale(Math.sin(a))), z = side.scale(Math.cos(a)).subtract(across.scale(Math.sin(a)));
            this.ink.solid(at.add(up.scale(high * (tiers[i][2] + tiers[i][1] / 2.0D) - 0.4D)), x.scale(size), up.scale(high * tiers[i][1]), z.scale(size), colour, 0.45D);
        }
    }

    // ── 불타고, 얼고, 헤매는 적 ──

    private void marks() {
        PrismFrame here = new PrismFrame(this.hero.getPosition(this.stage.partialTick), 0.0D);
        this.ink.frame(here);
        this.bits.frame(here);
        for (int id : this.hero.burning()) {
            Entity foe = this.hero.level().getEntity(id);
            if (foe == null) continue;
            Vec3 at = here.local(foe.getPosition(this.stage.partialTick));
            double wide = foe.getBbWidth() * 10.0D;
            for (int n = this.bits.count(110.0D, this.dt); n > 0; n--) this.bits.bit(at.add(this.bits.spread(wide), 4.0D + this.bits.roll() * foe.getBbHeight() * 12.0D, this.bits.spread(wide)), v(this.bits.spread(3.0D), 18.0D + this.bits.roll() * 16.0D, this.bits.spread(3.0D)), EMBER[(int) (this.bits.roll() * 3.0D)], 2.6D, 0.42D, -20.0D);
        }
        frozen(here);
        int[] dazed = this.hero.dazed();
        this.dazed.keySet().removeIf(id -> Arrays.stream(dazed).noneMatch(other -> other == id));
        for (int id : dazed) {
            Entity foe = this.hero.level().getEntity(id);
            if (foe == null) continue;
            double t = this.stage.now - this.dazed.computeIfAbsent(id, key -> this.stage.now);
            Vec3 at = here.local(foe.getPosition(this.stage.partialTick)).add(0.0D, foe.getBbHeight() * 16.0D + 4.0D, 0.0D);
            for (int n = 0; n < 3; n++) {
                double a = t * 5.0D + n * TAU / 3.0D + id;
                Vec3 star = at.add(Math.cos(a) * 7.0D, Math.sin(a * 2.0D) * 0.7D, Math.sin(a) * 7.0D);
                this.ink.beam(star, star.add(0.0D, 2.2D, 0.0D), 1.7D, RAINBOW[(id + n * 2) % 6], clamp(t * 4.0D));
                this.ink.spark(star.add(0.0D, 1.1D, 0.0D), v(1.1D, 0.0D, 0.0D), v(0.0D, 1.9D, 0.0D), v(0.0D, 0.0D, 1.1D), RAINBOW[(id + n * 2) % 6]);
            }
        }
    }

    private static final double[][] ICE = {{0, 13, 0, 17, 27, 13, 0.1}, {-7, 6, -3, 8, 12, 9, 0.5}, {7, 8, 3, 8, 16, 9, -0.4}, {3, 28, 0, 9, 9, 8, 0.6}, {-4, 4, 6, 9, 8, 7, 0.9}};

    private void frozen(PrismFrame here) {
        int[] ids = this.hero.frozen();
        for (int id : ids) {
            Entity foe = this.hero.level().getEntity(id);
            if (foe == null) continue;
            Ice before = this.ices.get(id);
            if (before == null) this.bits.burst(here.local(foe.position()).add(0.0D, 14.0D, 0.0D), 20, 26.0D, new int[]{0x9FE4FF, WHITE}, 1.8D, 0.5D, 60.0D);
            this.ices.put(id, new Ice(foe.getPosition(this.stage.partialTick), foe.getBbWidth(), foe.getBbHeight(), before == null ? this.stage.now : before.from));
        }
        for (Iterator<Map.Entry<Integer, Ice>> each = this.ices.entrySet().iterator(); each.hasNext(); ) {
            Map.Entry<Integer, Ice> entry = each.next();
            Ice ice = entry.getValue();
            Vec3 at = here.local(ice.at);
            if (Arrays.stream(ids).noneMatch(id -> id == entry.getKey())) {
                for (int n = 0; n < 16; n++) this.bits.shard(at.add(this.bits.spread(7.0D), 3.0D + this.bits.roll() * 24.0D, this.bits.spread(7.0D)), v(this.bits.spread(34.0D), 12.0D + this.bits.roll() * 30.0D, this.bits.spread(34.0D)), 3.0D + this.bits.roll() * 2.5D, n % 3 == 0 ? 0xCCF4FF : 0x9FE4FF, 0.9D);
                this.bits.burst(at.add(0.0D, 15.0D, 0.0D), 30, 42.0D, new int[]{0x9FE4FF, 0xCCF4FF, WHITE}, 2.2D, 0.8D, 60.0D);
                each.remove();
                continue;
            }
            double grown = ease((this.stage.now - ice.from) / 0.16D), wide = Math.max(1.0D, ice.wide / 0.6D) * (0.9D + 0.1D * grown), tall = ice.tall / 1.95D * grown;
            for (double[] b : ICE) {
                double c = Math.cos(b[6]), s = Math.sin(b[6]);
                this.ink.glass(at.add(b[0] * wide, b[1] * tall, b[2] * wide), v(c, 0.0D, -s).scale(b[3] * wide), UP.scale(b[4] * tall), v(s, 0.0D, c).scale(b[5] * wide), 0x9FE4FF, 0.5D, 0.3D);
            }
        }
    }

    // ── 쓰러질 때 ──

    /** 떨어진 머리와 몸이 유리 조각과 여섯 빛깔로 부서집니다. */
    private void death(double t) {
        this.t = t;
        if (this.lastDeath < 0.0D) this.lastDeath = this.t - 0.001D;
        this.last = this.lastDeath;
        this.lastDeath = this.t;
        this.frame = new PrismFrame(this.hero.getPosition(this.stage.partialTick), Math.toRadians(180.0D - this.hero.yBodyRot));
        this.ink.frame(this.frame);
        this.bits.frame(this.frame);
        for (int i = 0; i < 6; i++) if (hit(1.0D + i * 0.12D)) this.bits.burst(in(this.stage.orbs[i]), 9, 15.0D, new int[]{RAINBOW[i], WHITE}, 1.1D, 0.5D, 20.0D);
        if (hit(1.93D)) this.bits.burst(v(-1.0D, 3.0D, -9.0D), 14, 22.0D, GLASS, 1.2D, 0.4D, 60.0D);
        double shatter = (PrismMageEntity.SHATTER_TICK - 3.0D) / 20.0D;
        if (hit(shatter)) {
            this.bits.burst(v(-1.0D, 5.0D, -10.0D), 46, 34.0D, new int[]{GLASS[0], GLASS[1], GLASS[2], 0x3CB0E0}, 2.4D, 1.1D, 60.0D);
            this.bits.burst(v(0.0D, 4.0D, 0.0D), 34, 26.0D, new int[]{0x283878, 0x40549C, 0xF6CC6C}, 2.2D, 0.9D, 60.0D);
            for (int n = 0; n < 14; n++) this.bits.shard(v(-1.0D, 5.0D, -10.0D), v(this.bits.spread(30.0D), 14.0D + this.bits.roll() * 26.0D, this.bits.spread(30.0D)), 3.0D, GLASS[n % 3], 1.0D);
        }
        double k = (this.t - shatter) / 1.2D;
        if (k <= 0.0D || k >= 1.0D) return;
        for (int i = 0; i < 6; i++) {
            double a = i * TAU / 6.0D + k * 2.4D, far = 7.0D + 11.0D * out(k), y = 4.0D + 62.0D * Math.pow(k, 1.3D);
            this.ink.beam(v(Math.cos(a) * far, y, Math.sin(a) * far - 4.0D), v(Math.cos(a - 0.16D) * far, y + 9.0D * (1.0D - k * 0.5D), Math.sin(a - 0.16D) * far - 4.0D), 2.6D * (1.0D - k * 0.5D), RAINBOW[i], 3.0D - 3.0D * k);
        }
    }
}
