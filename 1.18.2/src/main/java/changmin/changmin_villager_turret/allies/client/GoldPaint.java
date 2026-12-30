package changmin.changmin_villager_turret.allies.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.util.Mth;

/**
 * 몹의 그림을 잘 닦은 금 조각상 그림으로 바꿉니다. 옷감 무늬는 지우고 눈과 입 같은 큰 굴곡만 새긴 자국으로 남깁니다.
 * 색과 광택은 도안(golden-bat/제작도구의 gold.py와 lux2.py)과 같습니다. 도안이 바뀌면 이 파일만 고치면 됩니다.
 */
final class GoldPaint {

    /** 굳어 가는 그림 6장 + 금이 간 그림 2장 */
    static final int GILD_STEPS = 6;
    static final int FRAMES = GILD_STEPS + 2;

    private static final int[] GOLD = {0x2b1005, 0x571f06, 0x8a430b, 0xbb6d12, 0xe0981f, 0xf6bd37, 0xffdc62, 0xfff0a4, 0xfffce8};
    private static final float[][] SHEEN = {{0, .84F}, {.14F, .97F}, {.34F, .74F}, {.47F, .56F}, {.5F, .2F}, {.58F, .27F}, {.8F, .62F}, {.93F, .5F}, {1, .2F}};
    /** 몸을 가로질러 갈라지는 면: 언제 갈라지는지, 방향, 떨어진 거리 (키가 64인 몸 기준) */
    private static final float[][] CRACKS = {{0, .55F, .8F, .25F, 33}, {0, -.75F, .6F, -.3F, 10}, {1, .2F, .95F, .25F, 48}, {1, -.5F, .8F, .3F, 26}, {1, .9F, .35F, .2F, 15}};
    private static final float BODY = 64.0F;

    enum Side { NORTH(0), EAST(.07F), WEST(-.14F), SOUTH(-.04F), UP(0), DOWN(0);
        final float shade;
        Side(float shade) { this.shade = shade; }
    }

    private final int width, height;
    private final float[] order;
    private final float[] crack;
    private final float[] phase;
    private final int[] gold;

    GoldPaint(int width, int height) {
        this.width = width;
        this.height = height;
        int size = width * height;
        this.order = new float[size];
        this.crack = new float[size];
        this.phase = new float[size];
        this.gold = new int[size];
        java.util.Arrays.fill(this.order, Float.NaN);
        java.util.Arrays.fill(this.crack, 9.0F);
    }

    boolean painted(int x, int y) { return this.gold[y * this.width + x] != 0; }

    /**
     * 점 하나를 칠합니다.
     * @param i,j   면 안에서의 자리, w,h 면의 크기 (32점 = 1블록)
     * @param px,py,pz 몸에서의 자리 (32 = 1블록, 발밑 가운데가 0, 앞이 -z)
     * @param relief 둘레보다 밝으면 +, 어두우면 - (0~255)
     * @param tall  몹의 키 (32 = 1블록)
     */
    void dot(int x, int y, Side side, int i, int j, int w, int h, float px, float py, float pz, float relief, float tall) {
        float scale = BODY / tall;
        boolean head = py * scale > BODY * 0.72F;
        float tone = .68F + (sheen(side, i, j, w, h, px, pz) - .58F) * .52F;
        if (head && side == Side.NORTH) tone += .42F * Mth.clamp(relief / 38.0F, -1.0F, .6F);
        else if (head && relief < -40.0F) tone -= .16F;
        int at = y * this.width + x;
        this.gold[at] = pick(Math.max(.1F, tone));

        int bx = Mth.floor(px / 3), by = Mth.floor(py / 3), bz = Mth.floor(pz / 3);
        float dx = px * scale, dy = py * scale - 38.0F, dz = pz * scale + 7.0F;
        this.order[at] = Mth.sqrt(dx * dx + dy * dy + dz * dz) / 52.0F + .16F * (hash(bx, by, bz, 0) - .5F)
                + .05F * hash(Mth.floor(px), Mth.floor(py), Mth.floor(pz), 7);
        this.phase[at] = -px * .8F - py * .62F + pz * .25F;

        for (float[] c : CRACKS) {
            int level = (int) c[0];
            float jag = 1.6F * (hash(Mth.floor(px / 4), Mth.floor(py / 5), Mth.floor(pz / 4), 11 + level) - .5F);
            float gap = px * c[1] + py * c[2] + pz * c[3] - c[4] / scale + jag;
            if (Math.abs(gap) < .72F) this.crack[at] = Math.min(this.crack[at], level);
            else if (gap > -1.7F && gap < 0.0F) this.crack[at] = Math.min(this.crack[at], level + .5F);
        }
    }

    /** 0~5 굳어 가는 그림, 6~7 금이 간 그림. source는 키워 놓은 원래 그림 */
    NativeImage frame(int index, NativeImage source) {
        NativeImage image = new NativeImage(this.width, this.height, false);
        float furthest = 0.0F;
        for (float o : this.order) if (!Float.isNaN(o)) furthest = Math.max(furthest, o);
        float reached = (index + 1) / (float) GILD_STEPS;
        for (int y = 0; y < this.height; y++) {
            for (int x = 0; x < this.width; x++) {
                int at = y * this.width + x;
                int color = this.gold[at];
                if (index < GILD_STEPS) {
                    float o = this.order[at] / furthest;
                    if (color == 0 || o > reached) {
                        color = color != 0 && index < GILD_STEPS - 1 && o < reached + .035F ? opaque(GOLD[2]) : source.getPixelRGBA(x, y);
                    } else if (index < GILD_STEPS - 1 && o > reached - .07F) {
                        color = opaque(GOLD[7]);
                    }
                } else {
                    float c = this.crack[at];
                    int level = index - GILD_STEPS;
                    if (color != 0 && c <= level + .5F) color = opaque(c == (int) c ? GOLD[0] : GOLD[7]);
                }
                image.setPixelRGBA(x, y, color);
            }
        }
        return image;
    }

    /** 빛줄기가 지나가는 때(빨강)와 세기(초록) */
    NativeImage shine() {
        NativeImage image = new NativeImage(this.width, this.height, false);
        float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
        for (int at = 0; at < this.gold.length; at++) {
            if (this.gold[at] == 0) continue;
            low = Math.min(low, this.phase[at]);
            high = Math.max(high, this.phase[at]);
        }
        for (int at = 0; at < this.gold.length; at++) {
            int when = this.gold[at] == 0 ? 0 : (int) ((this.phase[at] - low) / Math.max(1.0E-4F, high - low) * 255.0F);
            image.setPixelRGBA(at % this.width, at / this.width, 0xFF000000 | (this.gold[at] == 0 ? 0 : 0xFF00) | when);
        }
        return image;
    }

    /** 밝은 하늘과 땅 사이에 어두운 띠가 비치는 광택 */
    private static float sheen(Side side, int i, int j, int w, int h, float px, float pz) {
        if (side == Side.DOWN) return .16F;
        if (side == Side.UP) {
            float q = (px + pz * 1.3F + 2000.0F) % 34.0F;
            if (i == 0 || j == h - 1) return .88F;
            if (i == w - 1 || j == 0) return .52F;
            return .7F + (Math.min(w, h) > 5 ? q < 5 ? .24F : q > 8 && q < 10 ? .12F : 0.0F : 0.0F);
        }
        float v = h <= 3 ? j * 3 / h == 0 ? .1F : j * 3 / h == 1 ? .36F : .95F : (j + .5F) / h;
        float t = curve(v) * .8F + .1F + side.shade;
        int stripe = (i + j) % 31;
        if (w > 9 && h > 9 && (side == Side.NORTH || side == Side.EAST) && (stripe >= 9 && stripe <= 11 || stripe == 14)) t += .24F;
        if (w > 2) t = i == 0 ? Math.max(t + .12F, .8F) : i == w - 1 ? t - .2F : t;
        if (h > 2) t = j == 0 ? Math.max(t, .88F) : j == h - 1 ? Math.min(t, .28F) : t;
        return t;
    }

    private static float curve(float v) {
        v = Mth.clamp(v, 0.0F, 1.0F);
        for (int k = 1; k < SHEEN.length; k++) {
            float[] a = SHEEN[k - 1], b = SHEEN[k];
            if (v <= b[0]) return a[1] + (b[1] - a[1]) * (v - a[0]) / (b[0] - a[0]);
        }
        return SHEEN[SHEEN.length - 1][1];
    }

    private static int pick(float tone) {
        return opaque(GOLD[Mth.clamp(Math.round(tone * (GOLD.length - 1)), 0, GOLD.length - 1)]);
    }

    /** RGB를 NativeImage의 ABGR로 */
    private static int opaque(int rgb) {
        return 0xFF000000 | (rgb & 0xFF) << 16 | rgb & 0xFF00 | rgb >> 16 & 0xFF;
    }

    private static float hash(int x, int y, int z, int salt) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177 + salt * 1103515245;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFFFF) / (float) 0x1000000;
    }
}
