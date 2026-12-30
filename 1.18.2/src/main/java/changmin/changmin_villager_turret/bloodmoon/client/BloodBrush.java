package changmin.changmin_villager_turret.bloodmoon.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * 네모난 덩어리를 하나씩 찍는 붓. 불덩이, 달, 사슬, 바닥돌이 모두 이 붓으로 찍은 덩어리입니다.
 * 자리는 월드의 자리(블록), 크기는 16칸 = 1블록입니다.
 */
final class BloodBrush {

    /** 노란 불에서 검붉은 불까지 */
    private static final int[] RAMP = {0xFFF0B8, 0xFFB43C, 0xFF6A1E, 0xD8202C, 0x8A1226};
    /** 면마다 다른 밝기(-x +x -y +y -z +z). 스스로 빛나는 덩어리도 입체로 보입니다. */
    private static final float[] SHADE = {0.87F, 0.93F, 0.78F, 1.0F, 0.9F, 0.96F};
    /** 네 귀퉁이의 두 축 쪽 부호 */
    private static final int[][] CORNERS = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
    static final double[] UPRIGHT = {1, 0, 0, 0, 1, 0, 0, 0, 1};

    private final VertexConsumer out;
    private final Matrix4f place;
    private final Vec3 origin;
    private final int light;

    /** @param light 돌처럼 스스로 빛나지 않는 것이 받는 빛 */
    BloodBrush(PoseStack pose, VertexConsumer out, Vec3 origin, int light) {
        this.out = out;
        this.place = pose.last().pose();
        this.origin = origin;
        this.light = light;
    }

    // ── 셈 ──

    /** 늘 같은 값이 나오는 0~1의 어림수 */
    static double noise(double a, double b) { return Mth.frac(Math.sin(a * 127.1D + b * 311.7D) * 43758.5453D); }

    static double clamp(double k) { return Mth.clamp(k, 0.0D, 1.0D); }

    static double ease(double k) {
        k = clamp(k);
        return k * k * (3.0D - 2.0D * k);
    }

    static double out(double k) { return 1.0D - Math.pow(1.0D - clamp(k), 3.0D); }

    static int mix(int a, int b, double k) {
        int mixed = 0;
        for (int shift = 0; shift < 24; shift += 8) mixed |= (int) Mth.lerp(k, a >> shift & 255, b >> shift & 255) << shift;
        return mixed;
    }

    /** 0은 흰 불, 1은 식은 불 */
    static int fire(double k) {
        k = clamp(k) * (RAMP.length - 1.001D);
        return mix(RAMP[(int) k], RAMP[(int) k + 1], Mth.frac(k));
    }

    /** x, y, z축 차례로 돌린 방향. 세로줄 셋이 덩어리의 세 축입니다. */
    static double[] turn(double x, double y, double z) {
        double a = Math.cos(x), b = Math.sin(x), c = Math.cos(y), d = Math.sin(y), e = Math.cos(z), f = Math.sin(z);
        return new double[]{c * e, a * f + b * e * d, b * f - a * e * d, -c * f, a * e - b * f * d, b * e + a * f * d, d, -b * c, a * c};
    }

    static double[] axes(Vec3 x, Vec3 y, Vec3 z) { return new double[]{x.x, x.y, x.z, y.x, y.y, y.z, z.x, z.y, z.z}; }

    // ── 찍기 ──

    /** 스스로 빛나는 덩어리 */
    void glow(double x, double y, double z, double wide, double tall, double deep, int colour, double[] turn) {
        cube(x, y, z, wide, tall, deep, colour, turn, LightTexture.FULL_BRIGHT);
    }

    void glow(Vec3 at, double size, int colour, double[] turn) { glow(at.x, at.y, at.z, size, size, size, colour, turn); }

    /** 둘레의 빛을 받는 덩어리 */
    void solid(Vec3 at, double wide, double tall, double deep, int colour, double[] turn) {
        cube(at.x, at.y, at.z, wide, tall, deep, colour, turn, this.light);
    }

    private void cube(double x, double y, double z, double wide, double tall, double deep, int colour, double[] turn, int bright) {
        if (wide < 0.04D) return;
        double[] half = {wide / 32.0D, tall / 32.0D, deep / 32.0D};
        float px = (float) (x - this.origin.x), py = (float) (y - this.origin.y), pz = (float) (z - this.origin.z);
        for (int axis = 0; axis < 3; axis++) for (int side = 0; side < 2; side++) {
            face(px, py, pz, half, turn, axis, side, colour, bright);
        }
    }

    private void face(float px, float py, float pz, double[] half, double[] turn, int axis, int side, int colour, int bright) {
        int u = (axis + 1) % 3, v = (axis + 2) % 3;
        double n = side == 0 ? -half[axis] : half[axis];
        float shade = SHADE[axis * 2 + side] / 255.0F, red = (colour >> 16 & 255) * shade, green = (colour >> 8 & 255) * shade, blue = (colour & 255) * shade;
        for (int[] corner : CORNERS) {
            double a = corner[0] * half[u], b = corner[1] * half[v];
            this.out.vertex(this.place,
                            px + (float) (turn[axis * 3] * n + turn[u * 3] * a + turn[v * 3] * b),
                            py + (float) (turn[axis * 3 + 1] * n + turn[u * 3 + 1] * a + turn[v * 3 + 1] * b),
                            pz + (float) (turn[axis * 3 + 2] * n + turn[u * 3 + 2] * a + turn[v * 3 + 2] * b))
                    .color(red, green, blue, 1.0F).uv(0.5F, 0.5F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(bright).normal(0.0F, 1.0F, 0.0F).endVertex();
        }
    }

    // ── 불 ──

    /**
     * 불덩이: 둥근 껍질이 부풀며 구멍이 숭숭 나고 잘게 흩어집니다.
     *
     * @param t      터진 뒤의 시간(초)
     * @param radius 다 부풀었을 때의 반지름(1/16블록)
     * @param floor  이보다 낮은 덩어리는 땅에 묻히므로 그리지 않습니다
     */
    void puff(Vec3 at, double t, double life, double radius, int count, double squash, double floor) {
        double k = t / life;
        if (k <= 0.0D || k >= 1.0D) return;
        double grown = out(k * 1.3D);
        for (int i = 0; i < count; i++) {
            double y = 1.0D - 2.0D * (i + 0.5D) / count, angle = i * 2.39996D, ring = Math.sqrt(1.0D - y * y);
            double lump = 0.82D + 0.16D * Math.sin(angle * 3.0D + y * 5.0D) * Math.cos(y * 6.0D + 1.0D) + 0.14D * noise(i, 0.0D);
            double far = radius * grown * lump / 16.0D, high = at.y + y * far * squash + k * k * 0.5D;
            double gone = 0.12D + 0.62D * noise(i, 3.0D), size = radius * (radius > 20.0D ? 0.15D : 0.2D) * (0.55D + 0.7D * noise(i, 2.0D)) * (1.0D - ease((k - gone) / 0.3D));
            if (high < floor || size < 0.1D) continue;
            glow(at.x + Math.cos(angle) * ring * far, high, at.z + Math.sin(angle) * ring * far, size, size, size,
                    fire(k * 0.8D + 0.34D * noise(i, 5.0D) + 0.16D * (1.0D - y) - 0.1D), turn(i, i * 2.0D, k * 2.0D));
        }
    }

    /** 구르는 불뭉치: 크기가 제각각인 작은 불덩이가 사방으로 흩어집니다. reach는 1/16블록 */
    void roll(Vec3 at, double t, double life, double reach, int count) {
        for (int i = 0; i < count; i++) {
            double angle = (i + 0.6D * noise(i, 21.0D)) / count * Math.PI * 2.0D, late = t - 0.05D * noise(i, 22.0D), k = late / life;
            double far = reach * out(k) * (0.6D + 0.4D * noise(i, 23.0D)) / 16.0D, high = (4.0D + 12.0D * Math.sin(Math.PI * clamp(k))) / 16.0D;
            puff(at.add(Math.sin(angle) * far, high, Math.cos(angle) * far), late, life, 9.0D + 5.0D * noise(i, 24.0D), 48, 1.0D, at.y);
        }
    }

    /** from에서 to로 흘러드는 불방울. 시각 a부터 b까지 떠나보냅니다. */
    void drain(Vec3 from, Vec3 to, double t, double a, double b, int seed) {
        if (t < a || t > b + 0.7D) return;
        for (int i = 0; i < 26; i++) {
            double u = Mth.frac((t - a) * 1.5D + i / 26.0D), born = t - u / 1.5D;
            if (born < a || born > b) continue;
            double swell = Math.sin(Math.PI * u), size = 1.1D + 2.3D * swell * (0.6D + 0.4D * noise(i, seed));
            Vec3 at = from.lerp(to, u).add(Math.sin(u * 9.0D + seed) * 0.19D * swell, 0.56D * swell, Math.cos(u * 8.0D + seed) * 0.19D * swell);
            glow(at, size, fire(0.85D - u * 0.8D), turn(i, u * 6.0D, 0.0D));
        }
    }

    // ── 사슬 ──

    /** 네모난 고리 하나. 이웃한 고리는 직각으로 엇갈립니다. */
    void link(Vec3 at, Vec3 way, int index, double size) {
        Vec3 y = way.normalize(), x = (Math.abs(y.y) > 0.9D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D)).cross(y).normalize(), z = x.cross(y);
        if (index % 2 != 0) {
            Vec3 old = x;
            x = z;
            z = old.scale(-1.0D);
        }
        double[] turn = axes(x, y, z);
        for (int side = -1; side <= 1; side += 2) {
            solid(at.add(x.scale(side * 1.15D * size / 16.0D)), 0.85D * size, 3.9D * size, 0.95D * size, side > 0 ? 0xF0BC54 : 0xC08A30, turn);
            solid(at.add(y.scale(side * 1.6D * size / 16.0D)), 2.3D * size, 0.85D * size, 0.95D * size, 0xF0BC54, turn);
        }
    }

    /** a와 b를 잇는 사슬. sag는 처지는 깊이(블록), shake는 출렁이는 폭 */
    void chain(Vec3 a, Vec3 b, double sag, double shake, double time) {
        double size = 1.15D;
        int count = Math.max(1, (int) Math.round(a.distanceTo(b) * 16.0D / (2.9D * size)));
        Vec3 before = a;
        for (int i = 0; i < count; i++) {
            double u = (i + 1.0D) / count, belly = Math.sin(Math.PI * u);
            Vec3 next = a.lerp(b, u).add(Math.sin(u * 11.0D + time * 30.0D) * shake * belly, -sag * belly + Math.cos(u * 9.0D + time * 26.0D) * shake * belly, 0.0D);
            link(before.lerp(next, 0.5D), next.subtract(before), i, size);
            before = next;
        }
    }
}
