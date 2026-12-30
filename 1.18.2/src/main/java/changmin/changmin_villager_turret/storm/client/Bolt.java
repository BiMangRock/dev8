package changmin.changmin_villager_turret.storm.client;

import java.util.ArrayList;
import java.util.List;

/** 가지를 치는 번개 한 그루. 가운데를 거듭 꺾어 큰 굽이와 잔 떨림이 함께 있습니다. */
final class Bolt {

    /** 가지 하나: 점들, 굵기, 본줄기에서 갈라진 곳(0~1), 드러나는 데 걸리는 비율 */
    private record Limb(List<double[]> points, double width, double at, double span) {}

    private final List<Limb> limbs = new ArrayList<>();

    static double rnd(double i, double k) {
        double s = Math.sin(i * 127.1D + k * 311.7D + 3.3D) * 43758.5453D;
        return s - Math.floor(s);
    }

    static double clamp(double v) {
        return Math.max(0.0D, Math.min(1.0D, v));
    }

    static double ease(double k) {
        k = clamp(k);
        return k * k * (3.0D - 2.0D * k);
    }

    static List<double[]> crooked(double[] a, double[] b, double seed, double rough, int fine) {
        List<double[]> points = List.of(new double[]{a[0], a[1], a[2], 1.0D}, new double[]{b[0], b[1], b[2], 1.0D});
        double amp = Math.sqrt((b[0] - a[0]) * (b[0] - a[0]) + (b[1] - a[1]) * (b[1] - a[1]) + (b[2] - a[2]) * (b[2] - a[2])) * rough;
        for (int round = 0; round < fine; round++, amp *= 0.54D) {
            List<double[]> next = new ArrayList<>(points.size() * 2);
            next.add(points.get(0));
            for (int i = 1; i < points.size(); i++) {
                double[] u = points.get(i - 1), v = points.get(i);
                double s = seed + round * 37 + i * 3.1D;
                next.add(new double[]{(u[0] + v[0]) / 2 + (rnd(s, 1) - 0.5D) * amp, (u[1] + v[1]) / 2 + (rnd(s, 2) - 0.5D) * amp * 0.45D, (u[2] + v[2]) / 2 + (rnd(s, 3) - 0.5D) * amp, 1.0D});
                next.add(v);
            }
            points = next;
        }
        return points;
    }

    /** 끝으로 갈수록 가늘게 */
    private static List<double[]> taper(List<double[]> points, double by) {
        for (int i = 0; i < points.size(); i++) points.get(i)[3] = 1.0D - by * i / (points.size() - 1);
        return points;
    }

    /** a에서 b로 떨어지는 번개. arms는 곁가지의 수 */
    Bolt(double[] a, double[] b, double seed, int arms) {
        List<double[]> main = taper(crooked(a, b, seed, 0.2D, 5), 0.25D);
        this.limbs.add(new Limb(main, 1.0D, 0.0D, 1.0D));
        double size = Math.abs(a[1] - b[1]) / 4.2D;
        for (int j = 0; j < arms; j++) {
            int i = (int) (main.size() * (0.1D + j * 0.13D + rnd(seed, j + 20) * 0.06D));
            double h = j * 2.4D + rnd(seed, j + 30) * 1.2D;
            this.grow(main.get(i), (double) i / main.size(), new double[]{Math.cos(h) * 0.85D, -0.55D - rnd(seed, j) * 0.3D, Math.sin(h) * 0.7D},
                    (1.35D - j * 0.12D) * size, b[1] + 0.5D, 0.42D, 0, seed * 3 + j * 17);
        }
    }

    private void grow(double[] from, double at, double[] dir, double length, double floor, double width, int depth, double seed) {
        double[] to = {from[0] + dir[0] * length, Math.max(floor, from[1] + dir[1] * length), from[2] + dir[2] * length};
        List<double[]> points = taper(crooked(from, to, seed, 0.24D, depth > 0 ? 3 : 4), 0.85D);
        this.limbs.add(new Limb(points, width, at, 0.3D));
        if (depth >= 2) return;
        for (int j = 0; j < 2; j++) {
            int i = (int) (points.size() * (0.35D + rnd(seed, j + 5) * 0.4D));
            double h = rnd(seed, j + 8) * Math.PI * 2;
            this.grow(points.get(i), at + 0.3D * i / points.size(), new double[]{dir[0] * 0.6D + Math.cos(h) * 0.6D, dir[1] * 0.8D - 0.1D, dir[2] * 0.6D + Math.sin(h) * 0.6D},
                    length * 0.5D, floor, width * 0.55D, depth + 1, seed * 1.7D + j * 13 + 3);
        }
    }

    List<double[]> trunk() {
        return this.limbs.get(0).points;
    }

    /** shown은 위에서부터 드러난 비율 */
    void draw(Paint paint, double width, double bright, double shown, int core) {
        for (Limb limb : this.limbs) {
            double k = clamp((shown - limb.at) / limb.span);
            int n = (int) Math.ceil((limb.points.size() - 1) * k) + 1;
            if (k <= 0.0D || n < 2) continue;
            List<double[]> points = k < 1.0D ? limb.points.subList(0, n) : limb.points;
            double w = width * limb.width, side = limb.width < 1.0D ? 0.8D : 1.0D;
            paint.beam(Paint.BEAM, points, w * 9.0D + 0.1D, 0x2B4DFF, 0.34D * bright * side);
            paint.beam(Paint.BEAM, points, w * 3.6D + 0.03D, 0x49B4FF, 0.75D * bright * side);
            paint.beam(Paint.CORE, points, w, core, Math.min(1.0D, bright * 1.3D));
            if (limb.width == 1.0D) paint.beam(Paint.CORE, points, w * 0.7D, core, bright);
        }
    }

    /** 가지 없는 작은 전기 */
    static void spark(Paint paint, List<double[]> points, double width, double bright) {
        paint.beam(Paint.BEAM, points, width * 7.0D + 0.04D, 0x5CC4FF, 0.5D * bright);
        paint.beam(Paint.CORE, points, width, 0xFFFFFF, bright);
    }
}
