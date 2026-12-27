package changmin.changmin_villager_turret.moth.client;

import changmin.changmin_villager_turret.moth.client.MothLight.Sheet;

import static changmin.changmin_villager_turret.moth.client.MothLight.GOLD;
import static changmin.changmin_villager_turret.moth.client.MothLight.LILAC;
import static changmin.changmin_villager_turret.moth.client.MothLight.WHITE;
import static changmin.changmin_villager_turret.moth.client.MothLight.clamp;
import static changmin.changmin_villager_turret.moth.client.MothLight.ease;
import static changmin.changmin_villager_turret.moth.client.MothLight.hash;
import static changmin.changmin_villager_turret.moth.client.MothLight.mix;
import static changmin.changmin_villager_turret.moth.client.MothLight.out;
import static java.lang.Math.PI;
import static java.lang.Math.abs;
import static java.lang.Math.cos;
import static java.lang.Math.exp;
import static java.lang.Math.max;
import static java.lang.Math.sin;

/** 잠가루의 그림. 도안 페이지의 powder.js와 같은 식입니다. 원점은 마녀의 발밑이고 앞은 -z, 시각 t는 동작이 시작된 뒤의 초입니다. */
final class PowderShow {

    /** 날개를 부치는 때 */
    private static final double[] GUST = {0.72D, 1.16D};
    private static final double REACH = 112.0D;
    private static final double SPREAD = 0.95D;
    private static final double LIFE = 3.3D;
    /** 가루 그림의 칸: 0~2 날개 비늘, 3과 4 별, 5 둥근 빛, 6 초승달, 7 별 무리 */
    private static final float[][] MOTES = cells(8);
    private static final float[][] PUFFS = cells(4);
    private static final int[] STARS = {3, 4, 7};
    private static final int WAVE_PARTS = 26;

    private PowderShow() {}

    private static float[][] cells(int count) {
        float[][] uv = new float[count][];
        for (int i = 0; i < count; i++) uv[i] = new float[]{i / (float) count, 0.0F, (i + 1) / (float) count, 1.0F};
        return uv;
    }

    static void paint(MothLight light, double t) {
        gather(light, t);
        for (int n = 0; n < GUST.length; n++) {
            double u = t - GUST[n];
            if (u <= 0.0D || u >= LIFE) continue;
            mist(light, u, n);
            wave(light, u, n, 0.95D, 27.0D, n * 2);
            wave(light, u - 0.1D, n + 1, 0.72D, 20.0D, n * 2 + 3);
            grains(light, u, n);
            // 날갯짓 순간 날개 앞의 번쩍임
            double k = u / 0.3D;
            if (k < 1.0D) light.board(Sheet.HALO, 0.0D, 26.0D, -8.0D, 24.0D + 22.0D * out(k), k, LILAC, 0.5D * (1.0D - k), 0.0D);
        }
    }

    /** 가루가 날개로 감겨 듭니다. */
    private static void gather(MothLight light, double t) {
        for (int i = 0; i < 46; i++) {
            double k = (t - 0.02D - hash(i) * 0.34D) / 0.38D;
            if (k <= 0.0D || k >= 1.0D) continue;
            double w = i * 1.9D + k * 5.0D, r = mix(30.0D, 5.0D, ease(k));
            boolean plain = i % 3 != 0;
            light.board(plain ? Sheet.MOTE : Sheet.MOTE_ADD, (i % 2 != 0 ? 14.0D : -14.0D) + cos(w) * r, 27.0D + sin(w) * r * 0.8D, 7.0D + 6.0D * sin(w * 0.7D),
                    5.0D * sin(PI * k), k * 4.0D + i, MOTES[i % 6], plain ? WHITE : GOLD, 0.95D, 0.0D);
        }
    }

    /** 날갯짓 한 번이 밀어낸 앞자리까지의 거리. 처음에 빠르고 점점 느려집니다. */
    private static double front(double u, double k) {
        return 10.0D + REACH * k * (1.0D - exp(-2.1D * u));
    }

    /** 뒤따라 퍼지며 낮게 깔리는 안개 */
    private static void mist(MothLight light, double u, int n) {
        for (int i = 0; i < 17; i++) {
            double k = u - hash(i + n * 40) * 0.2D, m = hash(i + 7 + n * 20), a = ((i * 0.618D + n * 0.3D) % 1.0D * 2.0D - 1.0D) * SPREAD * 0.95D;
            if (k <= 0.0D) continue;
            double r = front(k, 0.28D + 0.7D * m) - 6.0D, o = clamp(k * 4.0D) * (1.0D - ease((k - 1.1D - m * 0.5D) / 1.6D));
            light.board(Sheet.PUFF, sin(a) * r, mix(20.0D, 9.0D + 7.0D * m, ease(k / 1.6D)) + 2.0D * sin(k * 2.0D + i), -cos(a) * r,
                    mix(14.0D, 44.0D + 16.0D * m, out(k / 1.3D)), 0.15D * sin(k + i) + (i % 2 != 0 ? 0.1D : -0.1D), PUFFS[i % 4], WHITE, 0.4D * o, 0.0D);
        }
    }

    /** 부채꼴로 굽은 가루 물결. 위 끝이 앞으로 말립니다. */
    private static void wave(MothLight light, double u, int n, double reach, double high, double seed) {
        double o = clamp(u * 7.0D) * (1.0D - ease((u - 0.35D) / 1.05D));
        if (o <= 0.0D) return;
        double[][][] line = new double[WAVE_PARTS + 1][3][];
        double[] alpha = new double[WAVE_PARTS + 1];
        for (int i = 0; i <= WAVE_PARTS; i++) {
            double s = i / (double) WAVE_PARTS * 2.0D - 1.0D, a = s * SPREAD * (0.45D + 0.55D * out(u / 0.5D));
            double r = front(u, reach) * (1.0D - 0.13D * s * s) + 3.0D * sin(s * 7.0D + u * 6.0D + seed), h = high * (1.0D - 0.55D * s * s) * (0.45D + 0.55D * out(u / 0.4D));
            double y = 5.0D + 7.0D * (1.0D - u) + 3.5D * sin(s * 5.0D - u * 7.0D + seed), curl = h * 0.42D + 4.0D * sin(s * 6.0D + u * 5.0D), middle = r - 1.0D + curl * 0.35D;
            line[i][0] = new double[]{sin(a) * r, y, -cos(a) * r};
            line[i][1] = new double[]{sin(a) * middle, y + h * 0.62D, -cos(a) * middle};
            line[i][2] = new double[]{sin(a) * (r + curl), y + h, -cos(a) * (r + curl)};
            alpha[i] = clamp((1.0D - s * s) * 2.2D) * o;
        }
        for (int i = 0; i < WAVE_PARTS; i++) {
            double[][] a = line[i], b = line[i + 1];
            float left = (float) (i / 13.0D + u * 0.7D * (n % 2 != 0 ? -1.0D : 1.0D)), right = left + 1.0F / 13.0F;
            double o0 = (alpha[i] + alpha[i + 1]) / 2.0D;
            light.quad(Sheet.WAVE, new double[][]{a[2], b[2], b[1], a[1]}, new float[]{left, 0.0F, right, 0.5F}, WHITE, o0, o0 * 0.95D);
            light.quad(Sheet.WAVE, new double[][]{a[1], b[1], b[0], a[0]}, new float[]{left, 0.5F, right, 1.0F}, WHITE, o0 * 0.95D, o0 * 0.6D);
        }
    }

    /** 가루 한 알의 자리와 저마다 다른 값 {x, y, z, 값} */
    private static double[] grain(int i, int g, double u) {
        double s = hash(i + g * 300), m = hash(i * 1.7D + 40.0D + g * 90), z = hash(i * 2.3D + 11.0D), a = (s * 2.0D - 1.0D) * SPREAD * (0.35D + 0.65D * out(u / 0.6D));
        double r = front(u, 0.3D + 0.82D * m) + 4.0D * sin(u * 3.0D + i), fall = max(0.0D, u - 0.5D);
        return new double[]{sin(a) * r + 5.0D * sin(u * 2.1D + i * 1.3D), max(1.0D, 14.0D + 28.0D * z + 9.0D * sin(u * 2.6D + i) * out(u) - fall * fall * (2.2D + 2.5D * m) - fall * 3.0D),
                -cos(a) * r + 5.0D * cos(u * 1.8D + i * 0.7D), z};
    }

    private static void grains(MothLight light, double u, int n) {
        // 날개 비늘과 별 가루
        for (int i = 0; i < 96; i++) {
            double k = u - hash(i + 60) * 0.22D;
            if (k <= 0.0D) continue;
            double[] p = grain(i, n, k);
            double m = p[3], o = clamp(k * 8.0D) * (1.0D - ease((k - 1.5D - m * 0.9D) / 0.8D));
            if (i % 5 > 2) {
                light.board(Sheet.MOTE, p[0], p[1], p[2], (3.6D + 4.0D * m) * (0.45D + 0.55D * abs(sin(k * (5.0D + 4.0D * m) + i))), 0.0D, MOTES[STARS[i % 3]], WHITE, o, 0.0D);
            } else {
                light.board(Sheet.MOTE, p[0], p[1], p[2], 2.5D + 2.1D * m, i + sin(k * (3.0D + 3.0D * m) + i) * 1.3D, MOTES[i % 3], WHITE, o, 0.0D);
            }
        }
        // 물결을 따라 흐르는 고운 빛
        for (int i = 0; i < 170; i++) {
            double k = u - hash(i + 500) * 0.3D;
            if (k <= 0.0D) continue;
            double[] p = grain(i + 130, n, k);
            double m = p[3], o = clamp(k * 8.0D) * (1.0D - ease((k - 1.2D - m) / 0.9D));
            light.board(Sheet.MOTE, p[0], p[1] * 0.9D, p[2], 1.7D + 1.5D * m * (0.6D + 0.4D * sin(k * 9.0D + i)), 0.0D, MOTES[5], i % 3 != 0 ? GOLD : WHITE, o, 0.0D);
        }
    }

    /**
     * 잠든 적의 머리 둘레를 도는 가루와 꾸벅이는 초승달.
     *
     * @param on   0이면 안 보이고 1이면 다 보입니다
     * @param y    머리의 높이
     * @param wide 몸이 클수록 넓게 돕니다
     */
    static void dream(MothLight light, double t, double on, double y, double wide, int seed) {
        if (on <= 0.0D) return;
        double nod = sin(t * 2.0D + seed);
        light.board(Sheet.PUFF, 0.0D, y + 1.0D, 0.0D, (27.0D + 2.0D * nod) * wide, 0.0D, PUFFS[1], WHITE, 0.42D * on, 9.0D * wide);
        light.board(Sheet.HALO, 0.0D, y + 17.0D + nod, 0.0D, 21.0D, t * 0.3D, GOLD, 0.35D * on, 1.0D);
        light.board(Sheet.MOTE, 0.0D, y + 17.0D + nod, 0.0D, 9.5D * on, 0.16D * nod, MOTES[6], WHITE, on, 0.0D);
        for (int i = 0; i < 9; i++) {
            double w = i / 9.0D * PI * 2.0D + t * 1.5D + seed, r = (12.0D + 2.0D * sin(i * 2.0D + t)) * wide, x = cos(w) * r, z = sin(w) * r, high = y + 1.0D + 3.0D * sin(w * 2.0D + i);
            if (i % 3 == 0) light.board(Sheet.MOTE, x, high, z, 4.0D * on, w, MOTES[i / 3], WHITE, on, 0.0D);
            else light.board(Sheet.MOTE_ADD, x, high, z, 4.5D * on * (0.55D + 0.45D * sin(t * 6.0D + i * 2.0D)), 0.0D, MOTES[3 + i % 2], i % 2 != 0 ? GOLD : LILAC, on, 0.0D);
        }
        // 초승달 곁에서 피어오르는 잠꼬대
        for (int i = 0; i < 2; i++) {
            double k = (t * 0.45D + i * 0.5D) % 1.0D;
            light.board(Sheet.ZED, 0.0D, y + 13.0D + 16.0D * k, 0.0D, (2.5D + 3.5D * k) * on, 0.25D * sin(k * 7.0D), WHITE, on * clamp(k * 5.0D) * clamp((1.0D - k) * 3.0D), -7.0D);
        }
    }
}
