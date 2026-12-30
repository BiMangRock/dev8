package changmin.changmin_villager_turret.storm.client;

import changmin.changmin_villager_turret.storm.StormStrikes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static changmin.changmin_villager_turret.storm.client.Bolt.clamp;
import static changmin.changmin_villager_turret.storm.client.Bolt.rnd;

/** 튀어 오르는 흙덩이. 땅에 떨어져 한 번 튕깁니다. */
final class Rubble {

    interface Ground {
        float height(double x, double z);
    }

    /** 잔 조각과 큰 덩이의 수, 퍼지는 빠르기, 솟는 빠르기, 잔 조각과 큰 덩이의 크기, 보이는 시간(초) */
    record Force(int small, int big, double out, double up, double grit, double lump, double life) {}

    static final Force STRIKE = new Force(24, 5, 3.1D, 5.6D, 0.12D, 0.3D, 1.35D), SLAM = new Force(46, 10, 3.7D, 6.6D, 0.17D, 0.42D, 1.9D);
    private static final float WARN = StormStrikes.WARN / 20.0F;

    private static final float[][] UNIT = {{1, 1, 1}, {1, 1, -1}, {1, -1, -1}, {1, -1, 1}, {-1, 1, -1}, {-1, 1, 1}, {-1, -1, 1}, {-1, -1, -1}};
    private static final int[][] SIDES = {{0, 1, 2, 3}, {4, 5, 6, 7}, {4, 1, 0, 5}, {6, 3, 2, 7}, {5, 0, 3, 6}, {1, 4, 7, 2}};

    static void draw(VertexConsumer out, PoseStack.Pose at, Vec3 o, double a, int seed, StormGround.Skin skin, Ground ground, Force force) {
        if (a < 0.0D) { // 떨어지기 전: 잔돌이 먼저 떠오릅니다
            double k = 1.0D + a / WARN;
            for (int j = 0; j < 9; j++) {
                double h = j * 2.4D, r = 0.35D + rnd(j, seed) * 0.6D;
                box(out, at, o, Math.cos(h) * r, k * k * (0.25D + rnd(j, seed + 2) * 0.7D) + 0.04D, Math.sin(h) * r, 0.05D + rnd(j, 7) * 0.05D, 1.0D, k * 3.0D + j, j, j % 3 == 0 ? skin.top() : skin.inner(), j % 3 == 0 ? skin.color() : 0xFFFFFF, skin.light(), 1.0F);
            }
            return;
        }
        double life = force.life;
        for (int i = 0; i < force.small + force.big && a < life; i++) {
            boolean huge = i >= force.small;
            double h = rnd(i, 31 + seed) * Math.PI * 2, v = force.out * (0.35D + rnd(i, 32 + seed) * 0.75D) * (huge ? 0.8D : 1.0D), vy = force.up * (0.5D + rnd(i, 33 + seed) * 0.6D) * (huge ? 0.85D : 1.0D), land = vy / 5.5D;
            double b = a - land, y = b < 0.0D ? vy * a - 5.5D * a * a : b < 0.3D ? Math.sin(b / 0.3D * Math.PI) * vy * 0.05D : 0.0D, f = Math.min(a, land + 0.15D), turn = Math.min(a, land) * (3.0D + rnd(i, 35) * 5.0D);
            double x = Math.cos(h) * v * f, z = Math.sin(h) * v * f, k = clamp((life - a) * 3.5D), g = Math.max(-0.6D, ground.height(x, z));
            if (huge) { // 풀이 붙은 채 뜯겨 나온 덩이: 위에서 아래로 좁아집니다
                double s = force.lump * k, up = Math.max(g + 0.2D, y + 0.25D), lean = turn * 0.35D;
                box(out, at, o, x, up, z, s, 0.45D, lean, i, skin.top(), skin.color(), skin.light(), 1.0F);
                box(out, at, o, x, up - s * 0.42D, z, s * 0.86D, 0.5D, lean, i, skin.inner(), 0xFFFFFF, skin.light(), 0.95F);
                box(out, at, o, x, up - s * 0.8D, z, s * 0.55D, 0.6D, lean, i, skin.deep(), 0xFFFFFF, skin.light(), 0.9F);
            } else {
                double t = rnd(i, 34 + seed), s = 0.05D + force.grit * t * t;
                boolean sod = i % 4 == 2;
                box(out, at, o, x, Math.max(g + s / 2.0D, y + s / 2.0D), z, s * k, 1.0D, turn + i, i * 1.3D, sod ? skin.top() : i % 4 == 3 ? skin.deep() : skin.inner(), sod ? skin.color() : 0xFFFFFF, skin.light(), i % 4 == 1 ? 0.45F : 1.0F);
            }
        }
    }

    private static void box(VertexConsumer out, PoseStack.Pose at, Vec3 o, double x, double y, double z, double size, double flat, double pitch, double yaw, TextureAtlasSprite sprite, int color, int light, float shade) {
        if (size < 0.01D) return;
        double sp = Math.sin(pitch), cp = Math.cos(pitch), sy = Math.sin(yaw), cy = Math.cos(yaw), half = size / 2.0D;
        float[][] p = new float[8][3];
        for (int i = 0; i < 8; i++) {
            double u = UNIT[i][0] * half, v = UNIT[i][1] * half * flat, w = UNIT[i][2] * half, v1 = v * cp - w * sp, w1 = v * sp + w * cp;
            p[i][0] = (float) (o.x + x + u * cy + w1 * sy);
            p[i][1] = (float) (o.y + y + v1);
            p[i][2] = (float) (o.z + z - u * sy + w1 * cy);
        }
        float uv = (float) Mth.clamp(size * 16.0D, 1.0D, 8.0D);
        for (int n = 0; n < 6; n++) {
            float[] a = p[SIDES[n][0]], b = p[SIDES[n][1]], c = p[SIDES[n][2]], d = p[SIDES[n][3]];
            float face = shade * (n == 2 ? 1.0F : n == 3 ? 0.55F : n < 2 ? 0.7F : 0.85F);
            StormGround.quad(out, at, sprite, n, n, uv, uv, color, face, face, light, a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]);
        }
    }
}
