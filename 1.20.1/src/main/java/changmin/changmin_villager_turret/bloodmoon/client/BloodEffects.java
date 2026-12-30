package changmin.changmin_villager_turret.bloodmoon.client;

import changmin.changmin_villager_turret.bloodmoon.BloodMoonEntity;
import changmin.changmin_villager_turret.bloodmoon.BloodMove;
import changmin.changmin_villager_turret.bloodmoon.BloodScene;
import changmin.changmin_villager_turret.bloodmoon.BloodShow;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static changmin.changmin_villager_turret.bloodmoon.client.BloodBrush.clamp;
import static changmin.changmin_villager_turret.bloodmoon.client.BloodBrush.ease;
import static changmin.changmin_villager_turret.bloodmoon.client.BloodBrush.fire;
import static changmin.changmin_villager_turret.bloodmoon.client.BloodBrush.noise;
import static changmin.changmin_villager_turret.bloodmoon.client.BloodBrush.out;

/** 적월의 스킬 효과를 입체로 그립니다. 시각(t)은 동작이 시작한 뒤의 초이고, 바닥에 그리는 그림은 하나도 없습니다. */
final class BloodEffects {

    private static final double TAU = Math.PI * 2.0D;
    private static final double SKY_RADIUS = 56.0D;
    private static final double SLAM = BloodMove.ECLIPSE.beatSeconds(4);

    private final BloodBrush brush;
    private final BloodMoonEntity hero;
    private final BloodShow show;
    private final Vec3 origin;
    private final Vec3 eye;
    private final Vec3 core;
    private final Vec3 hand;
    private final float partialTick;
    private final double now;

    /** @param core 가슴의 불씨, @param hand 사슬이 감긴 왼손, 모두 지금 그려진 자리 */
    BloodEffects(BloodMoonEntity hero, BloodBrush brush, Vec3 origin, Vec3 eye, Vec3 core, Vec3 hand, float partialTick) {
        this.hero = hero;
        this.show = hero.show;
        this.brush = brush;
        this.origin = origin;
        this.eye = eye;
        this.core = core;
        this.hand = hand;
        this.partialTick = partialTick;
        this.now = hero.tickCount + partialTick;
    }

    private double since(double tick) { return (this.now - tick) / 20.0D; }

    void draw() {
        for (BloodShow.Bit bit : this.show.bits) bit(bit);
        for (BloodShow.Slab slab : this.show.slabs) slab(slab);
        for (BloodShow.Burst burst : this.show.bursts) burst(burst.at(), since(burst.from()));
        double eclipse = -1.0D;
        for (BloodShow.Act act : this.show.acts) {
            BloodScene scene = act.scene();
            double t = since(act.from() + BloodShow.LEAD);
            switch (scene.move()) {
                case SLASH3 -> this.brush.puff(scene.to().add(scene.ahead().scale(2.4D)).add(0.0D, 0.12D, 0.0D), t - scene.move().beatSeconds(0), 0.5D, 15.0D, 140, 0.7D, scene.to().y);
                case WAVE -> crescent(scene, (t - scene.move().beatSeconds(0)) * 20.0D);
                case CHAIN -> chains(scene, t);
                case GLIDE -> flight(scene, t);
                case ECLIPSE -> {
                    eclipse = t;
                    eclipse(scene, t);
                }
                default -> {}
            }
        }
        moon(eclipse);
    }

    // ── 조각과 돌 ──

    private void bit(BloodShow.Bit bit) {
        double t = since(bit.from());
        if (t < 0.0D || t >= bit.life()) return;
        int seed = System.identityHashCode(bit) & 255;
        this.brush.glow(bit.at(t), bit.size() * 16.0D * clamp((bit.life() - t) * 4.0D), bit.colour(), BloodBrush.turn(seed + t * 3.0D, seed * 0.7D + t * 2.0D, 0.0D));
    }

    private void slab(BloodShow.Slab slab) {
        double k = (this.now - slab.from()) / slab.life();
        if (k <= 0.0D || k >= 1.0D) return;
        int seed = slab.seed();
        double high = slab.rise() * Math.pow(Math.sin(Math.PI * Math.min(1.0D, k * 1.05D)), 0.8D), tilt = Math.sin(Math.PI * k) * 0.7D, size = slab.size() * Math.min(1.0D, (1.0D - k) * 5.0D);
        this.brush.solid(slab.at().add(0.0D, (high - 1.2D) / 16.0D, 0.0D), size, size * 0.55D, size, BloodBrush.mix(0, slab.colour(), 0.46D + 0.16D * noise(seed, 3.0D)),
                BloodBrush.turn(tilt * (noise(seed, 4.0D) - 0.5D) * 1.6D, noise(seed, 6.0D), tilt * (noise(seed, 8.0D) - 0.5D) * 1.6D));
    }

    // ── 차오르는 달 ──

    /** 머리 뒤에 뜬 달. 적을 맞힐 때마다 톡 부풀고, 다 차면 가슴으로 내려앉아 터집니다. */
    private void moon(double eclipse) {
        double size = this.show.grown(this.partialTick), fill = this.show.fill(this.partialTick);
        if (size <= 0.0D) return;
        double pop = since(this.show.filledAt), ripe = since(this.show.ripeAt), yaw = Math.toRadians(this.hero.yBodyRotO + (this.hero.yBodyRot - this.hero.yBodyRotO) * this.partialTick);
        size *= 1.0D + 0.14D * Math.sin(Math.PI * clamp(pop / 0.35D));
        Vec3 behind = new Vec3(Math.sin(yaw), 0.0D, -Math.cos(yaw)), at = this.origin.add(behind.scale(1.0D)).add(0.0D, 3.35D + 0.05D * Math.sin(this.now * 0.1D), 0.0D);
        double heat = 0.0D, sink = 0.0D;
        if (eclipse >= 0.0D && eclipse < 4.2D) {
            // 월식 동안에는 떠오른 몸 위에 머물다가 마검과 함께 떨어집니다
            at = at.lerp(this.core.add(0.0D, 2.4D, 0.0D), ease((eclipse - 0.4D) / 0.6D));
            sink = ease((eclipse - SLAM + 0.2D) / 0.18D);
            heat = 0.3D * ease((eclipse - 1.5D) / 0.4D) + 0.5D * sink;
        } else if (ripe < 5.0D) {
            sink = ease((ripe - 0.2D) / 0.3D);
            heat = ease(ripe / 0.4D);
            size *= 1.0D + 0.08D * heat * Math.sin(ripe * 40.0D);
        }
        BloodMoonBall.draw(this.brush, at.lerp(this.origin.add(0.0D, 1.5D, 0.0D), sink), 8.5D * size, fill, heat, this.eye);
    }

    /** 보름달이 터집니다. 불덩이가 부풀고, 남은 불방울은 가슴으로 돌아옵니다. */
    private void burst(Vec3 at, double t) {
        Vec3 middle = at.add(0.0D, 1.4D, 0.0D);
        this.brush.puff(middle, t, 0.85D, 46.0D, 560, 0.7D, at.y);
        this.brush.puff(middle, t - 0.06D, 0.6D, 28.0D, 260, 0.8D, at.y);
        this.brush.roll(at, t, 0.8D, 58.0D, 9);
        for (int i = 0; i < 7; i++) {
            double angle = i * TAU / 7.0D + 0.3D;
            this.brush.drain(at.add(Math.cos(angle) * 2.5D, 0.4D + 0.6D * noise(i, 0.0D), Math.sin(angle) * 2.5D), this.core, t, 0.45D, 0.95D, i);
        }
    }

    // ── 초승달 검기 ──

    /** 땅을 가르며 달리는 초승달 */
    private void crescent(BloodScene scene, double tick) {
        double far = BloodShow.waveAt(tick);
        if (tick <= 0.0D || far >= scene.far()) return;
        double grown = ease(tick / 2.0D) * (1.0D - ease((far - scene.far() + 1.2D) / 1.2D)), radius = 25.0D * grown;
        if (radius < 0.5D) return;
        Vec3 ahead = scene.ahead(), side = new Vec3(-ahead.z, 0.0D, ahead.x), at = scene.from().add(ahead.scale(far - 0.75D));
        double floor = changmin.changmin_villager_turret.combat.Foes.ground(this.hero.level(), at.add(ahead.scale(0.6D)).add(0.0D, 0.8D, 0.0D), this.hero).y;
        for (int i = 0; i < 46; i++) {
            double angle = -1.42D + 2.84D * i / 45.0D, wide = Math.pow(Math.cos(angle / 1.42D * Math.PI / 2.0D), 0.8D);
            Vec3 y = new Vec3(0.0D, Math.cos(angle), 0.0D).add(ahead.scale(-Math.sin(angle))), z = side.cross(y);
            double[] turn = BloodBrush.axes(side, y, z);
            for (int j = 0; j < 5; j++) {
                double r = radius - (j + 0.5D) * 2.6D * wide * grown, high = 21.0D * grown + Math.sin(angle) * r, size = 2.9D * wide * grown + 0.5D;
                if (high < 0.0D || Double.isNaN(size)) continue;
                Vec3 spot = at.add(ahead.scale(Math.cos(angle) * r / 16.0D)).add(side.scale(Math.sin(angle) * 5.0D / 16.0D));
                this.brush.glow(spot.x, floor + high / 16.0D, spot.z, (5.4D - j * 0.8D) * wide + 0.6D, size, size * 1.05D, fire(j * 0.19D + 0.1D * noise(i >> 1, j)), turn);
            }
        }
    }

    // ── 봉인 사슬 ──

    private void chains(BloodScene scene, double t) {
        BloodMove move = scene.move();
        double thrown = move.beatSeconds(0), caught = move.beatSeconds(1), free = move.beatSeconds(4);
        if (t < thrown || t > free + 0.12D) return;
        for (int id : scene.foes()) {
            Entity foe = this.hero.level().getEntity(id);
            if (foe == null) continue;
            Vec3 feet = foe.getPosition(this.partialTick), chest = feet.add(0.0D, foe.getBbHeight() * 0.58D, 0.0D);
            double reach = clamp((t - thrown) / (caught - thrown)) * (1.0D - ease((t - free) / 0.12D));
            boolean flying = t < caught;
            this.brush.chain(this.hand, this.hand.lerp(chest, reach), flying ? 0.0D : 0.19D * (1.0D - Math.sin(Math.PI * clamp((t - 0.8D) / 0.4D))), flying ? 0.14D : 0.03D, t);
            if (!flying) bind(feet, foe, ease((t - caught) / 0.16D) * (1.0D - ease((t - free) / 0.12D)));
        }
    }

    /** 몸을 두 겹으로 감는 사슬 */
    private void bind(Vec3 feet, Entity foe, double k) {
        double body = foe.getBbWidth() * 0.5D + 0.16D, far = body + (1.0D - k) * 0.4D;
        int count = Math.max(8, (int) Math.round(body * 27.0D));
        for (int ring = 0; ring < 2; ring++) for (int i = 0; i < count * k; i++) {
            double angle = (double) i / count * TAU + ring;
            this.brush.link(feet.add(Math.cos(angle) * far, foe.getBbHeight() * (0.45D + ring * 0.2D) + Math.sin(angle + ring * 2.0D) * 0.1D, Math.sin(angle) * far), new Vec3(-Math.sin(angle), 0.1D, Math.cos(angle)), i, 0.95D);
        }
    }

    // ── 붉은 활공 ──

    /** 박차는 불과, 두 날개 끝이 남기는 불띠 */
    private void flight(BloodScene scene, double t) {
        this.brush.puff(scene.from().add(0.0D, 0.06D, 0.0D), t - scene.move().beatSeconds(0), 0.5D, 15.0D, 120, 0.4D, scene.from().y);
        Vec3 ahead = scene.ahead(), side = new Vec3(-ahead.z, 0.0D, ahead.x);
        double length = scene.from().distanceTo(scene.to());
        int count = (int) Math.round(length * 9.0D);
        for (int i = 0; i < count; i++) {
            double tick = scene.start() + (scene.end() - scene.start()) * (i + 0.5D) / count, age = (t + BloodShow.LEAD / 20.0D - tick / 20.0D) / 0.34D;
            if (age < 0.0D || age > 1.0D) continue;
            double seconds = tick / 20.0D, size = 4.6D * Math.pow(1.0D - age, 0.8D) * ease(i / 8.0D);
            Vec3 at = scene.at(tick).subtract(ahead.scale(0.6D));
            for (int wing = -1; wing <= 1; wing += 2) for (int j = 0; j < 3; j++) {
                Vec3 spot = at.add(side.scale(wing * (31.0D - j * 8.0D - 4.0D * Math.sin(seconds * 9.0D)) / 16.0D)).add(0.0D, (25.0D + 5.0D * Math.sin(seconds * 10.0D) - j * 2.0D + 3.0D * age) / 16.0D, 0.0D);
                this.brush.glow(spot, size * (1.0D - j * 0.2D), fire(age * 0.8D + j * 0.16D), BloodBrush.turn(i, j, age * 3.0D));
            }
        }
    }

    // ── 월식 ──

    private void eclipse(BloodScene scene, double t) {
        sky(t);
        for (int i = 0; i < this.show.drained.size(); i++) {
            Entity foe = this.hero.level().getEntity(this.show.drained.get(i));
            if (foe != null) this.brush.drain(foe.getPosition(this.partialTick).add(0.0D, foe.getBbHeight() * 0.6D, 0.0D), this.core, t, 1.75D, 2.75D, i);
        }
        Vec3 at = scene.from().add(scene.ahead().scale(0.55D)), low = at.add(0.0D, 0.2D, 0.0D);
        this.brush.puff(low, t - SLAM, 0.95D, 48.0D, 600, 0.72D, at.y);
        this.brush.puff(low, t - SLAM - 0.08D, 0.7D, 26.0D, 260, 0.9D, at.y);
        this.brush.roll(at, t - SLAM, 0.95D, 80.0D, 12);
    }

    /** 하늘의 붉은 달을 검은 달이 가리고, 그 둘레로 불이 일렁입니다. */
    private void sky(double t) {
        double radius = SKY_RADIUS * ease((t - 0.3D) / 0.7D) * (1.0D - ease((t - 4.9D) / 0.6D));
        if (radius < 0.5D) return;
        if (this.show.sky == null) {
            Vec3 away = this.origin.subtract(this.eye).multiply(1.0D, 0.0D, 1.0D);
            away = away.lengthSqr() < 0.01D ? new Vec3(0.0D, 0.0D, 1.0D) : away.normalize();
            this.show.sky = this.origin.add(away.scale(11.0D)).add(-away.z * 4.0D, 7.5D, away.x * 4.0D);
        }
        Vec3 at = this.show.sky, toEye = this.eye.subtract(at).normalize(), right = new Vec3(0.0D, 1.0D, 0.0D).cross(toEye).normalize(), up = toEye.cross(right);
        double over = ease((t - 0.75D) / 0.8D) * (1.0D - ease((t - 4.0D) / 0.8D)), shown = ease((t - 0.6D) / 0.3D) * (1.0D - ease((t - 4.6D) / 0.4D));
        BloodMoonBall.draw(this.brush, at, radius, 1.0D, 0.1D, this.eye);
        BloodMoonBall.shadow(this.brush, at.add(toEye.scale(2.7D)).add(right.scale(8.4D * (1.0D - over))), radius * 0.88D * shown, this.eye);
        for (int i = 0; i < 220; i++) {
            double angle = i / 220.0D * TAU;
            int layer = i % 2;
            double far = radius * (1.0D + 0.05D * Math.sin(angle * 6.0D + t * 3.0D) + layer * (0.07D + 0.05D * Math.sin(angle * 9.0D - t * 4.0D))) * (0.9D + 0.1D * over) / 16.0D;
            double size = radius * (0.15D - layer * 0.05D) * (0.8D + 0.3D * noise(i, 0.0D)) * over;
            Vec3 x = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle))), y = up.scale(Math.cos(angle)).subtract(right.scale(Math.sin(angle)));
            this.brush.glow(at.add(x.scale(far)), size, fire(layer != 0 ? 0.6D + 0.2D * Math.sin(angle * 5.0D + t * 6.0D) : 0.16D + 0.16D * Math.sin(angle * 8.0D - t * 5.0D)), BloodBrush.axes(x, y, toEye));
        }
    }
}
