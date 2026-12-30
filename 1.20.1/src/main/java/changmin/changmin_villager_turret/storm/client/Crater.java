package changmin.changmin_villager_turret.storm.client;

import java.util.ArrayList;
import java.util.List;

import static changmin.changmin_villager_turret.storm.client.Bolt.clamp;
import static changmin.changmin_villager_turret.storm.client.Bolt.rnd;

/**
 * 낙뢰가 판 구덩이의 모양 한 벌. 땅을 1/8블록 칸으로 나누고, 부서진 판과 갈라진 금을 칸마다 미리 재 둡니다.
 */
final class Crater {

    static final int CELLS = 8;
    static final int HALF = 22;
    static final int SIDE = HALF * 2;
    private static final Crater[] SHAPES = new Crater[4];

    private static final double RADIUS = 0.74D, DEEP = 0.72D, LIFT = 0.52D, SPREAD = 0.27D, HEAL_AT = 1.85D, HEAL = 0.6D;

    /** 금 한 토막: 시작 x z, 끝 x z, 가운데에서 금을 따라온 거리 */
    final List<double[]> cracks = new ArrayList<>();

    private final float[] far = new float[SIDE * SIDE], tilt = new float[SIDE * SIDE], plate = new float[SIDE * SIDE], gap = new float[SIDE * SIDE];
    private final float[] fall = new float[SIDE * SIDE], late = new float[SIDE * SIDE], crack = new float[SIDE * SIDE], grain = new float[SIDE * SIDE];
    /** 금의 깊이와 그을음. 매번 셈하지 않도록 미리 재 둡니다. */
    private final float[] crackDeep = new float[SIDE * SIDE], crackBurnt = new float[SIDE * SIDE];

    /** 한 칸의 결과: 높이, 파낸 깊이, 그을음, 달아오름 */
    float h, dig, burnt, hot;

    static Crater of(int id) {
        int i = Math.floorMod(id, SHAPES.length);
        if (SHAPES[i] == null) SHAPES[i] = new Crater(i);
        return SHAPES[i];
    }

    private Crater(int seed) {
        for (int i = 0; i < 6; i++) this.branch(0, 0, i / 6.0D * Math.PI * 2 + rnd(i, 20 + seed) * 0.5D, 1.75D * (0.75D + rnd(i, 21 + seed) * 0.5D), 0, (20 + seed) * 31 + i * 7, 0);
        List<double[]> seeds = new ArrayList<>();
        for (double x = -3.4D; x < 3.4D; x += 0.62D) {
            for (double z = -3.4D; z < 3.4D; z += 0.62D) {
                int n = seeds.size() + seed * 211;
                seeds.add(new double[]{x + rnd(n, 1) * 0.6D, z + rnd(n, 2) * 0.6D});
            }
        }
        for (int i = 0; i < this.far.length; i++) {
            double x = (i % SIDE - HALF + 0.5D) / CELLS, z = (i / SIDE - HALF + 0.5D) / CELLS, a = 99, b = 99;
            int k = 0;
            for (int n = 0; n < seeds.size(); n++) {
                double d = Math.hypot(x - seeds.get(n)[0], z - seeds.get(n)[1]);
                if (d < a) {
                    b = a;
                    a = d;
                    k = n;
                } else if (d < b) b = d;
            }
            double px = seeds.get(k)[0], pz = seeds.get(k)[1], pd = Math.max(0.01D, Math.hypot(px, pz));
            this.far[i] = (float) Math.hypot(x, z);
            this.plate[i] = (float) rnd(k + seed * 97, 5);
            this.gap[i] = (float) (b - a);
            this.fall[i] = (float) Math.exp(-Math.max(0.0D, pd - RADIUS) / SPREAD);
            this.late[i] = (float) ((pd - RADIUS) * 0.1D);
            this.tilt[i] = (float) (-((x - px) * px + (z - pz) * pz) / pd);
            this.grain[i] = (float) rnd(i, 3 + seed);
            for (double[] c : this.cracks) {
                double dx = c[2] - c[0], dz = c[3] - c[1], t = clamp(((x - c[0]) * dx + (z - c[1]) * dz) / (dx * dx + dz * dz));
                if (Math.hypot(x - c[0] - dx * t, z - c[1] - dz * t) >= c[5]) continue;
                double v = 1.0D + c[4] + t * Math.hypot(dx, dz);
                if (this.crack[i] == 0.0F || v < this.crack[i]) this.crack[i] = (float) v;
            }
            this.crackDeep[i] = (float) (0.2D * Math.exp(-(this.crack[i] - 1.0D) / 2.4D));
            this.crackBurnt[i] = (float) (0.9D * Math.exp(-(this.crack[i] - 1.0D) / 2.0D));
        }
    }

    private void branch(double x, double z, double heading, double left, double from, double seed, int depth) {
        for (int j = 0; left > 0.0D && j < 14; j++) {
            double step = Math.min(left, 0.24D + rnd(seed, j) * 0.2D);
            heading += (rnd(seed + j, 7) - 0.5D) * 1.15D;
            double nx = x + Math.cos(heading) * step, nz = z + Math.sin(heading) * step;
            this.cracks.add(new double[]{x, z, nx, nz, from, 0.095D * Math.pow(0.8D, depth)});
            x = nx;
            z = nz;
            from += step;
            left -= step;
            if (depth < 2 && rnd(seed + j, 9) > 0.5D) {
                this.branch(x, z, heading + (rnd(seed, j + 3) > 0.5D ? 0.85D : -0.85D), left * 0.6D, from, seed * 3 + j + 11, depth + 1);
            }
        }
    }

    /** 살짝 지나쳤다가 돌아오는 움직임 */
    private static double over(double k) {
        return k <= 0.0D ? 0.0D : k >= 1.0D ? 1.0D : 1.0D + 2.2D * (k - 1) * (k - 1) * (k - 1) + 1.2D * (k - 1) * (k - 1);
    }

    /** 맞은 뒤 a초가 지난 칸의 모습을 h, dig, burnt, hot에 담습니다. */
    void measure(int i, double a) {
        this.h = this.dig = this.burnt = this.hot = 0.0F;
        double d = this.far[i], wave = (d - a * 5.5D) / 0.3D;
        // 금도 물결도 닿지 않은 먼 칸은 그대로입니다
        if (d > 2.7D || d > 1.7D && this.crack[i] == 0.0F && Math.abs(wave) >= 2.5D && this.fall[i] <= 0.04F) return;
        double keep = 1.0D - Bolt.ease((a - HEAL_AT) / HEAL);
        if (keep <= 0.0D) return;
        double height = 0.0D, dug = 0.0D, open = over(clamp(a / 0.15D)), edge = RADIUS * (0.9D + 0.2D * this.plate[i]) * open;
        if (d < edge) {
            double q = DEEP * open * (1.0D - Math.pow(d / edge, 2.4D));
            q = Math.round((q + (this.grain[i] - 0.5D) * 0.11D) * 8.0D) / 8.0D;
            height = -q;
            dug = q + 0.04D;
        } else {
            double b = a - this.late[i], fall = this.fall[i];
            if (b > 0.0D && fall > 0.04D) {
                double up = over(clamp(b / 0.18D)) * fall;
                if (this.gap[i] < 0.06F && fall > 0.14D) {
                    height = -0.32D * up;
                    dug = 0.32D * up;
                } else height = Math.max(-0.1D, up * (LIFT * (0.3D + 0.8D * this.plate[i]) + this.tilt[i] * 1.15D));
            }
        }
        double burn = clamp(1.25D - d / 1.25D + (this.plate[i] - 0.5D) * 0.35D) * clamp(a * 12.0D), c = this.crack[i];
        if (d < 0.5D && this.grain[i] > 0.45F) this.hot = (float) (clamp(2.0D - a) * (1.0D - d / 0.6D) * 1.2D * (keep > 0.6D ? 1.0D : 0.0D));
        if (c > 0.0D && a * 9.0D > c - 1.0D) {
            if (d > 0.6D) {
                double w = this.crackDeep[i];
                height = Math.min(height, 0.06D) - w;
                dug = Math.max(dug, w);
            }
            burn = Math.max(burn, this.crackBurnt[i]);
        }
        if (Math.abs(wave) < 2.5D) height += 0.2D * Math.exp(-wave * wave - a * 2.0D);
        height *= keep;
        this.h = Math.abs(height) < 0.012D ? 0.0F : (float) height;
        this.dig = (float) (dug * keep);
        this.burnt = (float) (burn * keep);
    }
}
