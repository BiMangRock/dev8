package changmin.changmin_villager_turret.rock;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * 화면에 흩어지는 돌 조각, 먼지, 호박빛 알갱이와 빛줄기. 화면 쪽에서만 채워지고 그리는 일은 client 패키지가 합니다.
 * 길이는 블록, 빠르기는 초당 블록이고 때는 주인의 tickCount로 적습니다.
 */
public final class RockShow {

    public enum Kind { ROCK, DUST, AMBER, STREAK }

    /**
     * 조각 하나
     *
     * @param drop  아래로 끌리는 정도(초당 초당 블록)
     * @param size  크기(블록). 빛줄기는 굵기
     * @param length 빛줄기의 길이(블록)
     * @param floor 닿으면 한 번 튀고 멈추는 땅의 높이
     */
    public record Bit(Kind kind, int look, Vec3 at, Vec3 speed, double drop, double size, double length, double floor, int from, double life) {

        /** 떠난 뒤 t초가 흘렀을 때의 자리 */
        public Vec3 at(double t) {
            if (this.kind == Kind.STREAK) return this.at.add(this.speed.scale(t));
            if (this.kind == Kind.DUST) return this.at.add(this.speed.scale((1.0D - Math.exp(-3.0D * t)) / 3.0D));
            double land = landing();
            if (t < land) return this.at.add(this.speed.x * t, this.speed.y * t - this.drop * t * t / 2.0D, this.speed.z * t);
            double after = t - land, hop = (this.drop * land - this.speed.y) * 0.32D, end = 2.0D * hop / this.drop, slid = land + 0.45D * Math.min(after, end);
            return new Vec3(this.at.x + this.speed.x * slid, this.floor + (after < end ? hop * after - this.drop * after * after / 2.0D : 0.0D), this.at.z + this.speed.z * slid);
        }

        /** 땅에 닿는 때(초) */
        public double landing() {
            double high = Math.max(0.0D, this.at.y - this.floor);
            return (this.speed.y + Math.sqrt(this.speed.y * this.speed.y + 2.0D * this.drop * high)) / this.drop;
        }
    }

    private final Entity owner;
    private final RandomSource random = RandomSource.create();
    public final List<Bit> bits = new ArrayList<>();

    RockShow(Entity owner) {
        this.owner = owner;
    }

    private int now() { return this.owner.tickCount; }

    void tick() {
        this.bits.removeIf(bit -> now() - bit.from > bit.life * 20.0D);
    }

    double next(double least, double most) { return least + this.random.nextDouble() * (most - least); }

    private Vec3 around(double out, double up) {
        double turn = next(0.0D, Math.PI * 2.0D), far = out * next(0.35D, 1.1D);
        return new Vec3(Math.cos(turn) * far, up * next(0.3D, 1.3D), Math.sin(turn) * far);
    }

    private void add(Kind kind, Vec3 at, Vec3 speed, double drop, double size, double life) {
        this.bits.add(new Bit(kind, this.random.nextInt(256), at, speed, drop, size, 0.0D, this.owner.getY() + size * 0.35D, now(), life));
    }

    /** 사방으로 튀는 돌 조각 */
    void chips(Vec3 at, int count, double out, double up, double size, double life) {
        for (int i = 0; i < count; i++) add(Kind.ROCK, at, around(out, up), 9.4D, size * next(0.5D, 1.4D), life * next(0.6D, 1.3D));
    }

    /** 낮게 퍼지는 먼지 */
    void dust(Vec3 at, int count, double out, double size, double life) {
        for (int i = 0; i < count; i++) add(Kind.DUST, at.add(next(-0.2D, 0.2D), next(0.0D, 0.12D), next(-0.2D, 0.2D)), around(out * 1.8D, 0.9D), 1.0D, size * next(0.4D, 1.0D), life * next(0.6D, 1.3D));
    }

    /** 호박빛 알갱이 */
    void sparks(Vec3 at, int count, double out, double size, double life) {
        for (int i = 0; i < count; i++) add(Kind.AMBER, at, around(out, out), 4.0D, size * next(0.6D, 1.4D), life * next(0.6D, 1.2D));
    }

    /** 둥글게 고르게 퍼지는 돌과 먼지 */
    void hoop(Vec3 at, int count, double radius, double out, double up, double size, double life) {
        for (int i = 0; i < count; i++) {
            double turn = (i + next(0.0D, 0.5D)) / count * Math.PI * 2.0D, c = Math.cos(turn), s = Math.sin(turn);
            Vec3 from = at.add(c * radius, 0.0D, s * radius);
            if (i % 2 == 0) add(Kind.DUST, from, new Vec3(c * out * 2.2D, next(0.3D, 1.0D), s * out * 2.2D), 1.0D, size * 0.8D, life * 0.8D);
            else add(Kind.ROCK, from, new Vec3(c * out, up * next(0.7D, 1.3D), s * out), 9.4D, size * next(0.7D, 1.3D), life);
        }
    }

    /** 곧게 뻗어 나가는 빛줄기 */
    void streak(Vec3 at, Vec3 speed, double length, double width, double life) {
        this.bits.add(new Bit(Kind.STREAK, this.random.nextInt(256), at, speed, 1.0D, width, length, -1.0E6D, now(), life));
    }

    /** 사방으로 터지는 빛줄기 */
    void rays(Vec3 at, int count, double speed, double rise, double length, double width, double life) {
        for (int i = 0; i < count; i++) {
            double turn = (i + next(0.0D, 0.4D)) / count * Math.PI * 2.0D;
            streak(at, new Vec3(Math.cos(turn) * speed, (0.15D + i * 7 % 10 / 9.0D) * rise, Math.sin(turn) * speed), length * next(0.7D, 1.4D), width, life * next(0.8D, 1.2D));
        }
    }
}
