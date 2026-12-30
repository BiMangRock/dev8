package changmin.changmin_villager_turret.storm.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static changmin.changmin_villager_turret.storm.client.Bolt.clamp;
import static changmin.changmin_villager_turret.storm.client.Bolt.rnd;

/**
 * 땅에 판 구덩이의 모양 한 벌. 낙뢰의 것과, 그보다 넓고 깊은 철골렘의 것이 있습니다. 땅을 1/8블록 칸으로 나누고, 부서진 판과 갈라진 금을 칸마다 미리 재 둡니다.
 */
final class Crater {

    static final int CELLS = 8;
    private static final Crater[] SHAPES = new Crater[4];
    private static final Map<Integer, Crater> SLAMS = new HashMap<>();
    /** 부서진 판의 크기(블록) */
    private static final double PLATE = 0.62D;

    /** 가운데에서 끝까지의 칸 수와, 한 변의 칸 수 */
    final int half, side;
    final double radius;
    private final double deep, lift, spread, healAt, heal, reach, wave;
    /** 그을리는 대신 금 속까지 달아오릅니다. */
    private final boolean molten;

    /** 금 한 토막: 시작 x z, 끝 x z, 가운데에서 금을 따라온 거리 */
    final List<double[]> cracks = new ArrayList<>();

    private final float[] far, tilt, plate, gap, fall, late, crack, grain;
    /** 금의 깊이와 그을음. 매번 셈하지 않도록 미리 재 둡니다. */
    private final float[] crackDeep, crackBurnt;

    /** 한 칸의 결과: 높이, 파낸 깊이, 그을음, 달아오름 */
    float h, dig, burnt, hot;

    static Crater of(int id) {
        int i = Math.floorMod(id, SHAPES.length);
        if (SHAPES[i] == null) SHAPES[i] = new Crater(i, 1.0D, false);
        return SHAPES[i];
    }

    /** 철골렘이 내려찍은 자리. size는 1이 반지름 1.35블록 */
    static Crater slam(int id, double size) {
        int step = (int) Math.round(size * 8.0D), shape = Math.floorMod(id, 2);
        return SLAMS.computeIfAbsent(step * 2 + shape, key -> new Crater(shape + 4, step / 8.0D, true));
    }

    private Crater(int seed, double size, boolean molten) {
        this.molten = molten;
        this.radius = molten ? 1.35D * size : 0.74D;
        this.deep = molten ? 1.05D * Math.sqrt(size) : 0.72D;
        this.lift = molten ? 0.72D : 0.52D;
        this.spread = molten ? 0.55D : 0.27D;
        this.healAt = molten ? 1.95D : 1.85D;
        this.heal = molten ? 0.5D : 0.6D;
        this.reach = molten ? this.radius + 2.4D * size : 2.7D;
        this.wave = molten ? 0.26D : 0.2D;
        this.half = molten ? (int) Math.ceil(this.reach * CELLS) + 1 : 22;
        this.side = this.half * 2;
        int cells = this.side * this.side;
        this.far = new float[cells];
        this.tilt = new float[cells];
        this.plate = new float[cells];
        this.gap = new float[cells];
        this.fall = new float[cells];
        this.late = new float[cells];
        this.crack = new float[cells];
        this.grain = new float[cells];
        this.crackDeep = new float[cells];
        this.crackBurnt = new float[cells];
        int arms = molten ? 9 : 6;
        double length = molten ? 2.9D * size : 1.75D, bound = this.half / (double) CELLS + 0.65D;
        for (int i = 0; i < arms; i++) this.branch(0, 0, i / (double) arms * Math.PI * 2 + rnd(i, 20 + seed) * 0.5D, length * (0.75D + rnd(i, 21 + seed) * 0.5D), 0, (20 + seed) * 31 + i * 7, 0);
        List<double[]> seeds = new ArrayList<>();
        for (double x = -bound; x < bound; x += PLATE) {
            for (double z = -bound; z < bound; z += PLATE) {
                int n = seeds.size() + seed * 211;
                seeds.add(new double[]{x + rnd(n, 1) * 0.6D, z + rnd(n, 2) * 0.6D});
            }
        }
        int row = (int) Math.round(Math.sqrt(seeds.size()));
        for (int i = 0; i < this.far.length; i++) {
            double x = (i % this.side - this.half + 0.5D) / CELLS, z = (i / this.side - this.half + 0.5D) / CELLS, a = 99, b = 99;
            int k = 0;
            // 가까운 판만 살핍니다. 판의 가운데는 제 칸에서 0.6블록 넘게 벗어나지 않습니다
            int column = (int) ((x + bound) / PLATE), line = (int) ((z + bound) / PLATE);
            for (int u = Math.max(0, column - 2); u <= Math.min(row - 1, column + 2); u++) {
                for (int w = Math.max(0, line - 2); w <= Math.min(row - 1, line + 2); w++) {
                    double[] middle = seeds.get(u * row + w);
                    double dx = x - middle[0], dz = z - middle[1], d = Math.sqrt(dx * dx + dz * dz);
                    if (d < a) {
                        b = a;
                        a = d;
                        k = u * row + w;
                    } else if (d < b) b = d;
                }
            }
            double px = seeds.get(k)[0], pz = seeds.get(k)[1], pd = Math.max(0.01D, Math.hypot(px, pz));
            this.far[i] = (float) Math.hypot(x, z);
            this.plate[i] = (float) rnd(k + seed * 97, 5);
            this.gap[i] = (float) (b - a);
            this.fall[i] = (float) Math.exp(-Math.max(0.0D, pd - this.radius) / this.spread);
            this.late[i] = (float) ((pd - this.radius) * 0.1D);
            this.tilt[i] = (float) (-((x - px) * px + (z - pz) * pz) / pd);
            this.grain[i] = (float) rnd(i, 3 + seed);
        }
        for (double[] c : this.cracks) this.split(c);
        for (int i = 0; i < cells; i++) {
            this.crackDeep[i] = (float) ((molten ? 0.5D : 0.2D) * Math.exp(-(this.crack[i] - 1.0D) / 2.4D));
            this.crackBurnt[i] = (float) (0.9D * Math.exp(-(this.crack[i] - 1.0D) / 2.0D));
        }
    }

    /** 금 한 토막이 지나는 칸에, 금이 거기까지 뻗는 거리를 적습니다. */
    private void split(double[] c) {
        double dx = c[2] - c[0], dz = c[3] - c[1], length = Math.sqrt(dx * dx + dz * dz);
        int x0 = this.cell(Math.min(c[0], c[2]) - c[5]), x1 = this.cell(Math.max(c[0], c[2]) + c[5]);
        int z0 = this.cell(Math.min(c[1], c[3]) - c[5]), z1 = this.cell(Math.max(c[1], c[3]) + c[5]);
        for (int j = z0; j <= z1; j++) {
            for (int k = x0; k <= x1; k++) {
                double x = (k - this.half + 0.5D) / CELLS - c[0], z = (j - this.half + 0.5D) / CELLS - c[1], t = clamp((x * dx + z * dz) / (length * length));
                if (Math.hypot(x - dx * t, z - dz * t) >= c[5]) continue;
                int i = j * this.side + k;
                float v = (float) (1.0D + c[4] + t * length);
                if (this.crack[i] == 0.0F || v < this.crack[i]) this.crack[i] = v;
            }
        }
    }

    private int cell(double at) {
        return Math.max(0, Math.min(this.side - 1, (int) Math.floor(at * CELLS) + this.half));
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
        if (d > this.reach || d > this.radius + 0.95D && this.crack[i] == 0.0F && Math.abs(wave) >= 2.5D && this.fall[i] <= 0.04F) return;
        double keep = 1.0D - Bolt.ease((a - this.healAt) / this.heal);
        if (keep <= 0.0D) return;
        double height = 0.0D, dug = 0.0D, open = over(clamp(a / 0.15D)), edge = this.radius * (0.9D + 0.2D * this.plate[i]) * open;
        if (d < edge) {
            double q = this.deep * open * (1.0D - Math.pow(d / edge, 2.4D));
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
                } else height = Math.max(-0.1D, up * (this.lift * (0.3D + 0.8D * this.plate[i]) + this.tilt[i] * 1.15D));
            }
        }
        double burn = clamp(1.25D - d / 1.25D + (this.plate[i] - 0.5D) * 0.35D) * clamp(a * 12.0D), c = this.crack[i];
        double fire = this.molten ? clamp(1.6D - a) * (0.78D + 0.22D * Math.sin(a * 23.0D + i * 0.31D)) : 0.0D;
        if (this.molten) {
            burn = 0.0D;
            // 달아오른 틈: 바닥의 판 사이와 둘레의 금 속
            if (d < edge * 0.85D && this.gap[i] < 0.07F) this.hot = (float) (fire * 1.3D * (1.0D - d / edge));
            else if (d >= edge && c > 0.0D && a * 9.0D > c - 1.0D) this.hot = (float) (fire * 0.9D * Math.exp(-(c - 1.0D) / 2.2D));
        } else if (d < 0.5D && this.grain[i] > 0.45F) this.hot = (float) (clamp(2.0D - a) * (1.0D - d / 0.6D) * 1.2D * (keep > 0.6D ? 1.0D : 0.0D));
        if (c > 0.0D && a * 9.0D > c - 1.0D) {
            if (d > (this.molten ? edge : 0.6D)) {
                double w = this.crackDeep[i];
                height = Math.min(height, 0.06D) - w;
                dug = Math.max(dug, w);
            }
            if (!this.molten) burn = Math.max(burn, this.crackBurnt[i]);
        }
        if (Math.abs(wave) < 2.5D) height += this.wave * Math.exp(-wave * wave - a * 2.0D);
        height *= keep;
        this.h = Math.abs(height) < 0.012D ? 0.0F : (float) height;
        this.dig = (float) (dug * keep);
        this.burnt = (float) (burn * keep);
    }
}
