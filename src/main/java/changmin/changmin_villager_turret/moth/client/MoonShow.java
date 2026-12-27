package changmin.changmin_villager_turret.moth.client;

import changmin.changmin_villager_turret.moth.MothMoonEntity;
import changmin.changmin_villager_turret.moth.client.MothLight.Sheet;

import javax.annotation.Nullable;

import static changmin.changmin_villager_turret.moth.client.MothLight.ALL;
import static changmin.changmin_villager_turret.moth.client.MothLight.GOLD;
import static changmin.changmin_villager_turret.moth.client.MothLight.LILAC;
import static changmin.changmin_villager_turret.moth.client.MothLight.WHITE;
import static changmin.changmin_villager_turret.moth.client.MothLight.clamp;
import static changmin.changmin_villager_turret.moth.client.MothLight.ease;
import static changmin.changmin_villager_turret.moth.client.MothLight.hash;
import static changmin.changmin_villager_turret.moth.client.MothLight.mix;
import static changmin.changmin_villager_turret.moth.client.MothLight.out;
import static java.lang.Math.PI;
import static java.lang.Math.cos;
import static java.lang.Math.max;
import static java.lang.Math.min;
import static java.lang.Math.sin;

/** 궁극기 보름달의 그림. 도안 페이지의 moon.js와 같은 식입니다. 시각 a는 달이 뜨기 시작한 뒤의 초, +z가 마녀 쪽입니다. */
final class MoonShow {

    /** 달 한가운데의 높이 */
    static final double HIGH = 96.0D;
    static final double BEAM = MothMoonEntity.BEAM;
    static final double GONE = MothMoonEntity.GONE;
    static final int MOTHS = 40;

    private static final double TAU = PI * 2.0D;
    private static final double RADIUS = MothMoonEntity.RADIUS * 16.0D;
    /** 날개 그림 한 도트의 크기, 한 번에 움직이는 조각의 도트 수 */
    private static final double DOT = 1.05D;
    private static final int TILE = 8;

    /** 날개 그림 한 장: 크기, 몸에 붙는 점, 늦게 따라오는 정도 */
    private record Wing(Sheet sheet, Sheet glow, int wide, int tall, int hingeX, int hingeY, double lag) {}

    private static final Wing[] WINGS = {
            new Wing(Sheet.HIND, Sheet.HIND_ADD, 56, 72, 1, 8, 0.16D),
            new Wing(Sheet.FORE, Sheet.FORE_ADD, 72, 56, 1, 50, 0.0D)};

    private MoonShow() {}

    // ── 나방 떼 ──

    /** i번째 나방의 자리와 크기 {x, y, z, 크기}. 없으면 null */
    @Nullable
    static double[] moth(int i, double a) {
        if (a < GONE) {
            if (i % 2 == 0) { // 달과 기둥을 감고 도는 나방
                double k = (a - 0.8D - i * 0.02D) / 0.5D;
                if (k <= 0.0D) return null;
                double w = i * 0.77D + a * (2.2D + (i % 3) * 0.5D), low = ease((a - 1.7D) / 0.7D);
                double r = mix(46 + (i % 5) * 4, 27 + (i % 4) * 5, low);
                double y = mix(HIGH + 26.0D * sin(i * 1.9D + a * 1.4D), 10 + (i * 13 % 80) + 6.0D * sin(a * 3.0D + i), low * (i % 4 != 0 ? 1.0D : 0.0D));
                return new double[]{cos(w) * r, y, sin(w) * r, 1.6D * ease(k)};
            }
            // 달에서 쏟아져 내리는 나방
            double u = (a - 1.15D - i * 0.035D) / 0.8D;
            if (u <= 0.0D || u >= 1.0D) return null;
            double w = i * 2.4D, r = 8 + (i * 17) % 60, curl = 22.0D * sin(PI * u);
            return new double[]{mix(14.0D * cos(w), cos(i * 2.39996D) * r, u) + curl * cos(w + u * 5.0D), mix(HIGH, 2.0D, u * u * 0.5D + u * 0.5D),
                    mix(14.0D * sin(w), sin(i * 2.39996D) * r, u) + curl * sin(w + u * 5.0D), 1.8D * min(1.0D, u * 5.0D)};
        }
        // 날개가 있던 자리에서 태어나 하늘로 흩어진다
        double side = i % 2 != 0 ? 1.0D : -1.0D, z = hash(i), k = (a - GONE - 0.1D - z * 0.45D) / (1.3D + z * 0.8D);
        if (k <= 0.0D || k >= 1.0D) return null;
        double x = side * (18.0D + 74.0D * hash(i + 50)), y = HIGH + mix(-40.0D, 46.0D, hash(i + 90)), o = out(k);
        return new double[]{x + side * 40.0D * o * z + 10.0D * sin(k * 9.0D + i), y + 66.0D * k * (0.5D + z),
                -4.0D - 60.0D * (z - 0.5D) * o + 10.0D * cos(k * 8.0D + i), 2.0D * min(1.0D, k * 6.0D) * clamp((1.0D - k) * 3.0D)};
    }

    // ── 날개 ──

    /** 1이면 들어 올린 것, -1이면 내리친 것 */
    private static double beat(double a) {
        double up = ease((a - 2.0D) / 0.42D), down = ease((a - BEAM + 0.04D) / 0.13D), back = ease((a - BEAM - 0.2D) / 0.7D);
        return up * (1.0D - down) - down * (1.0D - back) * 0.75D;
    }

    private static void wings(MothLight light, double a) {
        if (a < 0.72D || a > GONE + 1.2D) return;
        double f = beat(a);
        for (Wing wing : WINGS) {
            boolean hind = wing.lag > 0.0D;
            double u = (a - 0.72D - wing.lag) / 0.75D;
            if (u <= 0.0D) continue;
            double yaw = mix(1.35D, 0.2D, out(u)) + 0.1D * sin(a * 2.6D - wing.lag * 3.0D) + f * 0.42D;
            double roll = mix(hind ? 0.5D : -0.7D, hind ? 0.0D : 0.1D, out(u)) + f * (hind ? 0.1D : 0.2D) + 0.03D * sin(a * 2.6D);
            double cy = cos(yaw), sy = sin(yaw), cr = cos(roll), sr = sin(roll), far = Math.hypot(wing.wide, wing.tall);
            for (int s = -1; s <= 1; s += 2) {
                for (int ty = 0; ty < wing.tall; ty += TILE) {
                    for (int tx = 0; tx < wing.wide; tx += TILE) {
                        double mx = tx + TILE / 2.0D - wing.hingeX, my = wing.hingeY - ty - TILE / 2.0D, d = Math.hypot(mx, my) / far, n = hash(tx * 3.1D + ty * 7.7D + s);
                        double k = ease((u - d * 0.8D) / 0.28D), g = (a - GONE - 0.1D * n - (1.0D - d) * 0.35D) / 0.7D;
                        if (k <= 0.0D || g >= 1.0D) continue;
                        double go = max(0.0D, g), h = TILE / 2.0D * k * (1.0D - go * 0.85D);
                        double fx = s * go * go * 34.0D * (0.4D + n), fy = go * (30.0D * n - 6.0D), fz = -go * 26.0D * (hash(n * 99.0D) - 0.5D);
                        double[][] p = new double[4][];
                        for (int v = 0; v < 4; v++) {
                            double x = (mx + (v == 0 || v == 3 ? -h : h)) * DOT, y = (my + (v < 2 ? h : -h)) * DOT;
                            double across = x * cr - y * sr;
                            p[v] = new double[]{s * (17.0D + across * cy) + fx, HIGH + (hind ? -4.0D : 3.0D) + x * sr + y * cr + fy, -8.0D - across * sy + fz - (hind ? 1.0D : 0.0D)};
                        }
                        float[] uv = {tx / (float) wing.wide, ty / (float) wing.tall, (tx + TILE) / (float) wing.wide, (ty + TILE) / (float) wing.tall};
                        light.quad(wing.sheet, p, uv, WHITE, 0.94D * (1.0D - go));
                        double hot = 1.0D - clamp((u - d * 0.8D) / 0.8D);
                        light.quad(wing.glow, p, uv, GOLD, max(hot * 0.7D, -f * 0.32D) * (1.0D - go));
                    }
                }
            }
        }
    }

    // ── 모두 ──

    static void paint(MothLight light, double a) {
        double fade = 1.0D - ease((a - 4.5D) / 1.0D), b = a - BEAM, turn = 0.12D * a;
        dial(light, a, b, fade, turn);

        double halo = clamp((a - 0.1D) / 0.7D) * (1.0D - ease((a - GONE - 0.1D) / 0.6D));
        double swell = halo * (1.0D + 0.06D * sin(a * 5.0D) + 0.35D * clamp((a - 2.0D) / 0.5D) * (1.0D - clamp(b / 0.8D)));
        light.board(Sheet.HALO, 0.0D, HIGH, 0.0D, 150.0D * swell, a * 0.25D, GOLD, 0.5D * halo, 34.0D);
        light.board(Sheet.HALO, 0.0D, HIGH, 0.0D, 105.0D * swell, -a * 0.4D, LILAC, 0.4D * halo, 33.0D);
        wings(light, a);
        if (b > 0.0D && b < 1.05D) beam(light, a, b);
        double[] late = {0.0D, 0.13D, 0.3D};
        for (int i = 0; i < 3; i++) {
            double k = (b - 0.04D - late[i]) / 0.75D;
            if (k > 0.0D && k < 1.0D) light.flat(Sheet.RING, (50.0D + 190.0D * out(k)) * (1.0D - i * 0.12D), 0.0D, 1.3D + i * 0.2D, 0.0D, i, ALL, i == 1 ? LILAC : WHITE, (1.0D - k) * 0.8D);
        }
        sparkles(light, a);
    }

    /** 바닥의 문양과, 차례로 켜지는 달의 위상 여덟 개 */
    private static void dial(MothLight light, double a, double b, double fade, double turn) {
        double full = clamp(a / 0.85D) * 8.0D, flash = clamp(b * 14.0D) * (1.0D - ease((b - 0.5D) / 0.5D));
        light.flat(Sheet.DIAL, 2.0D * RADIUS * out(a / 0.45D), 0.0D, 0.3D, 0.0D, turn, ALL, WHITE, fade * 0.95D);
        light.flat(Sheet.DIAL_ADD, 2.0D * RADIUS, 0.0D, 0.5D, 0.0D, turn, ALL, GOLD, flash * 0.45D);
        for (int i = 0; i < 8; i++) {
            double k = clamp((full - i) * 1.3D);
            if (k <= 0.0D) continue;
            double w = turn + i / 8.0D * TAU - PI / 2.0D, r = 90.0D / 128.0D * RADIUS, x = cos(w) * r, z = sin(w) * r;
            double pop = 1.0D + 0.5D * sin(PI * clamp((full - i) / 1.6D));
            light.flat(Sheet.PHASE, 21.5D * k * pop, x, 0.7D, z, 0.0D, new float[]{i / 8.0F, 0.0F, (i + 1) / 8.0F, 1.0F}, WHITE, fade);
            // 위상에서 달로 모이는 빛줄기
            double c = clamp((a - 1.95D - i * 0.035D) / 0.3D) * (1.0D - ease((b - 0.05D) / 0.25D));
            if (c <= 0.0D) continue;
            double[] from = {x, 1.0D, z}, to = {x * (1.0D - c), 2.0D + (HIGH - 2.0D) * c, z * (1.0D - c)};
            light.string(from, to, 5.0D, LILAC, 0.45D * c);
            light.string(from, to, 1.4D, GOLD, 0.9D * c);
            light.flat(Sheet.HALO, 34.0D * c, x, 0.9D, z, a * 3.0D, ALL, GOLD, c);
        }
    }

    private static void beam(MothLight light, double a, double b) {
        double w = out(b / 0.12D) * (1.0D - ease((b - 0.62D) / 0.42D)), o = clamp(b * 12.0D) * (1.0D - ease((b - 0.7D) / 0.35D));
        double low = HIGH * (1.0D - out(b / 0.09D)), top = HIGH - 20.0D;
        light.tube(low, top, 31.0D * w, 25.0D * w, a * 0.8D, -b * 2.6D, 3.0D, LILAC, 0.5D * o, 0.3D * o);
        light.tube(low, top, 20.0D * w, 17.0D * w, -a * 1.3D, -b * 4.0D, 2.0D, GOLD, 0.5D * o, 0.4D * o);
        light.tube(low, top, 9.0D * w, 9.0D * w, a, -b * 5.0D, 1.0D, WHITE, 0.8D * o, 0.8D * o);
        if (low >= 1.0D) return;
        light.tube(0.0D, 24.0D, 56.0D * w, 31.0D * w, -a, -b * 2.0D, 4.0D, LILAC, 0.0D, 0.4D * o);
        light.flat(Sheet.HALO, 170.0D * w, 0.0D, 1.1D, 0.0D, -a * 2.0D, ALL, GOLD, 0.6D * o);
    }

    /** 차오를 때는 땅에서 달로 감아 오르고, 흩어질 때는 금가루로 내립니다. */
    private static void sparkles(MothLight light, double a) {
        for (int i = 0; i < 90; i++) {
            double n = hash(i), m = hash(i + 200);
            float[] color = i % 3 != 0 ? GOLD : LILAC;
            double k = (a - n * 1.9D) / 0.9D;
            if (k > 0.0D && k < 1.0D) {
                double w = i * 2.4D + k * 4.0D, r = mix(20.0D + 58.0D * m, 16.0D, ease(k));
                light.board(Sheet.DOT, cos(w) * r, 2.0D + (HIGH - 8.0D) * k * k, sin(w) * r, 5.0D * sin(PI * k), 0.0D, color, 1.0D, 0.0D);
            }
            double g = (a - GONE - 0.15D - n * 0.6D) / (1.1D + m);
            if (g > 0.0D && g < 1.0D) {
                light.board(Sheet.DOT, (m - 0.5D) * 200.0D + 8.0D * sin(a * 3.0D + i), HIGH + 30.0D - 60.0D * hash(i + 7) - 72.0D * g * (0.6D + 0.6D * n),
                        (hash(i + 31) - 0.5D) * 70.0D + 6.0D * cos(a * 2.6D + i), 5.0D * sin(PI * g) * (0.65D + 0.35D * sin(a * 18.0D + i)), 0.0D, color, 1.0D, 0.0D);
            }
        }
    }
}
