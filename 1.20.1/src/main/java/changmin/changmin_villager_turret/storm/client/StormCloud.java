package changmin.changmin_villager_turret.storm.client;

import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;

import static changmin.changmin_villager_turret.storm.client.Bolt.rnd;

/** 작은 칸을 모아 만든 먹구름. 덩이들이 천천히 소용돌이치고, 칸마다 높이와 그늘과 속에서 번쩍이는 빛을 셈합니다. */
final class StormCloud {

    private static final int WIDE = 34, TALL = 11, PUFFS = 44;
    /** 크기 1일 때 한 칸의 길이 */
    private static final double CELL = 0.165D;
    /** 크기 1일 때 구름의 반지름 */
    static final double RADIUS = 2.6D;
    private static final int STEPS = 15;
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    private static final double[] FACE = {0.78D, 0.82D, 1.12D, 0.62D, 0.9D, 0.8D};
    private static final double[][][] CORNERS = {
            {{1, 1, 1}, {1, 1, -1}, {1, -1, -1}, {1, -1, 1}}, {{-1, 1, -1}, {-1, 1, 1}, {-1, -1, 1}, {-1, -1, -1}},
            {{-1, 1, -1}, {1, 1, -1}, {1, 1, 1}, {-1, 1, 1}}, {{-1, -1, 1}, {1, -1, 1}, {1, -1, -1}, {-1, -1, -1}},
            {{-1, 1, 1}, {1, 1, 1}, {1, -1, 1}, {-1, -1, 1}}, {{1, 1, -1}, {-1, 1, -1}, {-1, -1, -1}, {1, -1, -1}}};

    /** 구름 속에서 번쩍이는 빛: 가운데에서 잰 x z(블록), 세기, 퍼지는 넓이 */
    record Flash(double x, double z, double power, double wide) {}

    private final boolean[] on = new boolean[WIDE * TALL * WIDE];
    private int step = -1;

    private static int cell(int a, int b, int c) {
        return a + WIDE * (b + TALL * c);
    }

    private boolean has(int a, int b, int c) {
        return a >= 0 && b >= 0 && c >= 0 && a < WIDE && b < TALL && c < WIDE && this.on[cell(a, b, c)];
    }

    /** 덩이들의 자리를 다시 잡습니다. grown은 0(없음)~1(다 자람) */
    private void shape(double t, double grown) {
        Arrays.fill(this.on, false);
        double spread = 0.35D + 0.65D * grown;
        for (int i = 0; i < PUFFS; i++) {
            double r = i < 8 ? rnd(i, 92) * 0.4D : 0.35D + rnd(i, 92) * 0.65D, h = rnd(i, 91) * Math.PI * 2 + t * 0.55D / (0.5D + r);
            double s = (0.42D + rnd(i, 93) * 0.36D) * grown * (1.0D + 0.1D * Math.sin(t * 2.0D * (0.5D + rnd(i, 95)) + i * 3)) * (1.15D - r * 0.4D);
            if (s < 0.05D) continue;
            double px = Math.cos(h) * r * 2.15D * spread, pz = Math.sin(h) * r * 2.15D * spread, py = (rnd(i, 94) - 0.35D) * 0.5D + (1.0D - r) * 0.22D;
            int a0 = Math.max(0, (int) ((px - s) / CELL + WIDE / 2.0D)), a1 = Math.min(WIDE - 1, (int) ((px + s) / CELL + WIDE / 2.0D) + 1);
            int c0 = Math.max(0, (int) ((pz - s) / CELL + WIDE / 2.0D)), c1 = Math.min(WIDE - 1, (int) ((pz + s) / CELL + WIDE / 2.0D) + 1);
            for (int c = c0; c <= c1; c++) {
                double z = ((c + 0.5D - WIDE / 2.0D) * CELL - pz) / s;
                for (int b = 0; b < TALL; b++) {
                    double y = ((b + 0.5D) * CELL - 0.62D - py) / (s * 0.82D);
                    if (y <= -0.8D || y * y + z * z >= 1.0D) continue;
                    for (int a = a0; a <= a1; a++) {
                        double x = ((a + 0.5D - WIDE / 2.0D) * CELL - px) / s;
                        if (x * x + y * y + z * z < 1.0D) this.on[cell(a, b, c)] = true;
                    }
                }
            }
        }
    }

    /** 가운데(붓이 있는 곳)에 그립니다. size는 구름의 크기, lum은 둘레의 밝기 */
    void draw(Paint paint, Vec3 center, double t, double grown, double size, double lum, List<Flash> flashes) {
        int now = (int) (t * STEPS);
        if (now != this.step) {
            this.step = now;
            this.shape((double) now / STEPS, grown);
        }
        double cell = CELL * size, half = cell / 2.0D, ex = paint.eye.x - center.x, ey = paint.eye.y - center.y, ez = paint.eye.z - center.z;
        for (int c = 0; c < WIDE; c++) {
            for (int b = 0; b < TALL; b++) {
                for (int a = 0; a < WIDE; a++) {
                    if (!this.on[cell(a, b, c)]) continue;
                    double x = (a + 0.5D - WIDE / 2.0D) * cell, y = (b + 0.5D) * cell - 0.62D * size, z = (c + 0.5D - WIDE / 2.0D) * cell;
                    double lit = -1.0D;
                    for (int n = 0; n < 6; n++) {
                        int[] side = SIDES[n];
                        if (this.has(a + side[0], b + side[1], c + side[2])) continue;
                        // 등진 면은 보이지 않습니다
                        if ((ex - x) * side[0] + (ey - y) * side[1] + (ez - z) * side[2] < half) continue;
                        if (lit < 0.0D) {
                            lit = 0.0D;
                            for (Flash flash : flashes) {
                                double dx = x - flash.x, dz = z - flash.z, dy = (y + 0.1D) * 1.3D;
                                lit += flash.power * Math.exp(-(dx * dx + dy * dy + dz * dz) / (flash.wide * size * size));
                            }
                        }
                        this.face(paint, a, b, c, n, x, y, z, half, lum, n == 2 ? lit * 0.6D : lit);
                    }
                }
            }
        }
    }

    private void face(Paint paint, int a, int b, int c, int n, double x, double y, double z, double half, double lum, double lit) {
        int[] side = SIDES[n];
        int i = a + side[0], j = b + side[1], k = c + side[2], near = 0;
        if (n > 1) near += (this.has(i + 1, j, k) ? 1 : 0) + (this.has(i - 1, j, k) ? 1 : 0);
        if (n < 2 || n > 3) near += (this.has(i, j + 1, k) ? 1 : 0) + (this.has(i, j - 1, k) ? 1 : 0);
        if (n < 4) near += (this.has(i, j, k + 1) ? 1 : 0) + (this.has(i, j, k - 1) ? 1 : 0);
        double l = (0.55D + 0.75D * b / TALL) * FACE[n] * (1.0D - near * 0.1D) * (0.93D + rnd(a * 3 + b * 7, c) * 0.14D) * lum;
        float red = (float) Math.min(1.0D, l * 0.4D + lit * 0.62D), green = (float) Math.min(1.0D, l * 0.46D + lit * 0.82D), blue = (float) Math.min(1.0D, l * 0.66D + lit * 1.1D);
        float u = (32 + a * 3 % 12) / 48.0F, v = (b + c) * 3 % 12 / 16.0F, u1 = u + 3 / 48.0F, v1 = v + 3 / 16.0F;
        for (int p = 0; p < 4; p++) {
            double[] corner = CORNERS[n][p];
            paint.vertex(x + corner[0] * half, y + corner[1] * half, z + corner[2] * half, red, green, blue, 1.0F, p == 1 || p == 2 ? u1 : u, p > 1 ? v1 : v);
        }
    }
}
