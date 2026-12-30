package changmin.changmin_villager_turret.storm.client;

import changmin.changmin_villager_turret.combat.fx.FxEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static changmin.changmin_villager_turret.storm.client.Bolt.rnd;

/** 철골렘이 내려찍은 자리: 달아오른 구덩이, 날아가는 땅덩이, 불똥, 흙먼지 */
final class Slam {

    private static final double DETAIL = 40.0D;

    final FxEntity fx;
    private final Crater shape;
    private final double size;
    private final int seed;

    Slam(FxEntity fx) {
        this.fx = fx;
        this.size = fx.size();
        this.seed = fx.getId() % 997;
        this.shape = Crater.slam(fx.getId(), this.size);
    }

    private double age(float partialTick) {
        return (this.fx.tickCount + partialTick) / 20.0D;
    }

    void dig(StormGround ground, float partialTick) {
        ground.add(this.shape, this.fx.position(), this.age(partialTick));
    }

    void rubble(VertexConsumer out, PoseStack.Pose pose, Vec3 eye, float partialTick, StormGround ground, ClientLevel level) {
        Vec3 at = this.fx.position();
        if (at.distanceToSqr(eye) > DETAIL * DETAIL) return;
        Rubble.draw(out, pose, at.subtract(eye), this.age(partialTick), this.seed, ground.skin(level, at), (x, z) -> ground.height(at.x + x, at.z + z), Rubble.SLAM);
    }

    void dust(Paint paint, float partialTick, double lum) {
        Vec3 at = this.fx.position();
        double a = this.age(partialTick), s = this.size;
        paint.move(at.x, at.y, at.z);
        StormScene.puffs(paint, 18, a - 0.02D, 2.7D * s, 1.25D, 1.15D * s, 0.8D, new int[]{0xC4AB87, 0xDCC8A8, 0xA58D6B}, this.seed, 0.5D, lum);
        StormScene.puffs(paint, 9, a - 0.05D, 0.8D * s, 0.9D, 1.1D * s, 2.4D, new int[]{0xB79C78, 0x8C7658, 0xD3BD9B}, this.seed + 9, 0.5D, lum);
    }

    void light(Paint paint, float partialTick) {
        Vec3 at = this.fx.position();
        double a = this.age(partialTick), s = this.size;
        paint.move(at.x, at.y, at.z);
        if (a < 0.22D) {
            double k = 1.0D - a / 0.22D;
            paint.light(Paint.GLOW, 0.0D, 0.4D, 0.0D, 4.2D * s, 0xFF8A2A, 0.6D * k);
            paint.light(Paint.STAR, 0.0D, 0.5D, 0.0D, (1.8D + a * 12.0D) * s, 0xFFE2A8, 0.8D * k, 0.4D + this.seed, 0.3D);
        }
        if (a < 0.5D) {
            double k = 1.0D - a / 0.5D, r = this.shape.radius * 0.6D + 3.0D * s * (1.0D - k * k * k);
            paint.flat(Paint.RING, 0.0D, 0.3D, 0.0D, r, 0xFFC988, 0.4D * k);
        }
        paint.flat(Paint.GLOW, 0.0D, 0.1D, 0.0D, this.shape.radius * 1.5D, 0xFF6A1A, 0.35D * Math.max(0.0D, 1.0D - a / 1.4D));
        for (int j = 0; j < 30 && a < 1.0D; j++) {
            double life = 0.5D + rnd(j, this.seed + 3) * 0.5D, k = 1.0D - a / life;
            if (k <= 0.0D) continue;
            double[] tip = this.spark(j, a, 1.0D);
            paint.beam(Paint.BEAM, List.of(this.spark(j, Math.max(0.0D, a - 0.06D), 0.2D), tip), 0.12D, j % 2 == 0 ? 0xFF8A2A : 0xFFC05A, k);
            paint.beam(Paint.CORE, List.of(this.spark(j, Math.max(0.0D, a - 0.04D), 0.2D), tip), 0.035D, 0xFFF4DC, k);
        }
    }

    private double[] spark(int j, double a, double width) {
        double h = rnd(j, this.seed + 5) * Math.PI * 2, v = (1.6D + rnd(j, this.seed + 6) * 3.4D) * this.size;
        return new double[]{Math.cos(h) * v * a, Math.max(0.03D, 0.25D + (2.4D + rnd(j, this.seed + 7) * 4.0D) * a - 6.5D * a * a), Math.sin(h) * v * a, width};
    }
}
