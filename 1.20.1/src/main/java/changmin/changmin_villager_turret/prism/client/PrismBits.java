package changmin.changmin_villager_turret.prism.client;

import net.minecraft.util.RandomSource;
import changmin.changmin_villager_turret.prism.PrismFrame;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static changmin.changmin_villager_turret.prism.client.PrismInk.clamp;

/** 빛 알갱이와 유리 조각. 스킬이 끝나도 남아서 날아가고, 땅에 닿으면 튑니다. 자리는 월드, 길이는 칸입니다. */
final class PrismBits {

    private static final PrismFrame WORLD = new PrismFrame(Vec3.ZERO, 0.0D);
    private static final int MOST = 1400;

    private static final class Bit {
        /** 월드의 자리(칸) */
        Vec3 at;
        Vec3 speed;
        double left;
        double size;
        double drop;
        double floor;
        int colour;
        double pitch;
        double yaw;
        double spin;
        boolean shard;
        double wide;
        double tall;
    }

    private final List<Bit> bits = new ArrayList<>();
    private final RandomSource random = RandomSource.create();
    private PrismFrame frame = WORLD;

    void frame(PrismFrame frame) { this.frame = frame; }

    double roll() { return this.random.nextDouble(); }

    double spread(double far) { return (this.random.nextDouble() * 2.0D - 1.0D) * far; }

    /** 초당 rate개가 나오게 이번 화면에서 만들 수 */
    int count(double rate, double dt) { return (int) Math.floor(rate * dt + this.random.nextDouble()); }

    int rainbow() { return PrismInk.RAINBOW[this.random.nextInt(6)]; }

    private Bit add(Vec3 at, Vec3 speed, int colour, double size, double life, double drop) {
        Bit bit = new Bit();
        bit.at = this.frame.world(at).scale(16.0D);
        bit.speed = this.frame.way(speed).scale(16.0D);
        bit.colour = colour;
        bit.size = size;
        bit.left = life;
        bit.drop = drop;
        bit.floor = this.frame.origin().y * 16.0D;
        bit.pitch = roll() * 3.0D;
        bit.yaw = roll() * 3.0D;
        if (this.bits.size() < MOST) this.bits.add(bit);
        return bit;
    }

    /** at에서 speed(칸/초)로 떠나는 빛 알갱이 */
    void bit(Vec3 at, Vec3 speed, int colour, double size, double life, double drop) {
        add(at, speed, colour, size, life, drop);
    }

    /** 사방으로 터지는 알갱이 */
    void burst(Vec3 at, int count, double speed, int[] colours, double size, double life, double drop) {
        for (int i = 0; i < count; i++) {
            double a = roll() * Math.PI * 2.0D, up = roll() * 1.6D - 0.5D, v = speed * (0.4D + roll() * 0.7D);
            add(at, new Vec3(Math.cos(a) * v, up * v, Math.sin(a) * v), colours[i % colours.length], size * (0.6D + roll() * 0.8D), life * (0.6D + roll() * 0.6D), drop);
        }
    }

    /** 빙글빙글 도는 유리 조각 */
    void shard(Vec3 at, Vec3 speed, double size, int colour, double life) {
        Bit bit = add(at, speed, colour, 1.0D, life, 62.0D);
        bit.shard = true;
        bit.wide = size * (0.5D + roll() * 0.6D);
        bit.tall = size * (0.8D + roll());
        bit.spin = 3.0D + roll() * 6.0D;
    }

    void draw(PrismInk ink, double dt) {
        ink.frame(WORLD);
        this.bits.removeIf(bit -> (bit.left -= dt) <= 0.0D);
        for (Bit bit : this.bits) {
            bit.speed = bit.speed.add(0.0D, -bit.drop * dt, 0.0D);
            bit.at = bit.at.add(bit.speed.scale(dt));
            if (bit.at.y < bit.floor + 0.6D && bit.at.y > bit.floor - 12.0D) {
                bit.at = new Vec3(bit.at.x, bit.floor + 0.6D, bit.at.z);
                bit.speed = new Vec3(bit.speed.x * 0.7D, Math.abs(bit.speed.y) * 0.35D, bit.speed.z * 0.7D);
            } else if (bit.shard) {
                bit.pitch += bit.spin * dt;
                bit.yaw += bit.spin * 0.7D * dt;
            }
            double k = Math.max(0.01D, clamp(bit.left * 4.0D)), cp = Math.cos(bit.pitch), sp = Math.sin(bit.pitch), cy = Math.cos(bit.yaw), sy = Math.sin(bit.yaw);
            Vec3 x = new Vec3(cy, 0.0D, -sy), y = new Vec3(sy * sp, cp, cy * sp), z = new Vec3(sy * cp, -sp, cy * cp);
            if (bit.shard) ink.glass(bit.at, x.scale(bit.wide * k), y.scale(bit.tall * k), z.scale(0.9D * k), bit.colour, 0.82D, 0.5D);
            else ink.spark(bit.at, x.scale(bit.size * k), y.scale(bit.size * k), z.scale(bit.size * k), bit.colour);
        }
    }
}
