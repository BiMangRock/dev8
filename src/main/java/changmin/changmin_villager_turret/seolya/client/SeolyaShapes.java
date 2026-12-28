package changmin.changmin_villager_turret.seolya.client;

import changmin.changmin_villager_turret.crane.client.CraneShape;
import changmin.changmin_villager_turret.crane.client.CraneShape.Cells;

/** 설야의 효과 가운데 도안 모델이 없는 것: 눈구름, 눈송이, 머리에 쌓인 눈, 눈안개. 모두 칸으로 쌓은 덩어리입니다. */
final class SeolyaShapes {

    static final CraneShape CUBE = cube();
    /** 길이가 도안의 칸(16칸 = 1블록)과 같은 덩어리들 */
    static final CraneShape CLOUD = cloud(new double[][]{{0, 3, 0, 9}, {-10, 1, 2, 7.4}, {10, 1.6, -1, 7.8}, {-5, 5, -5, 6.4}, {6, 6, 3, 6.2}, {-18, -1, -1, 5.4}, {18, -0.6, 2, 5.6}, {2, 0, 10, 6.4},
            {-9, -0.6, 9.6, 5.2}, {11, -0.8, 9, 5}, {0, 0.4, -11, 6.2}, {12, -0.6, -9, 5}, {-13, -0.4, -8.4, 5.4}, {-24, -2, 3, 3.4}, {24, -2, -2, 3.4}}, 1.7D);
    static final CraneShape WISP = cloud(new double[][]{{0, 0, 0, 4}, {5, -1, 1, 3}, {-5, -1, -0.6, 3.2}}, 1.5D);
    static final CraneShape STAR = star();
    static final CraneShape CAP = cap();
    static final CraneShape[] FROST = {frost(0), frost(1), frost(2)};
    static final CraneShape[] PUFF = {puff(0xFFFFFF, 0xEAF0FC, 0xDFE7F8, 0xC4CDEC), puff(0xB6E6FA, 0x78C2EA, 0xE6F8FF, 0x78C2EA)};
    /** 지름이 1인 고리 */
    static final CraneShape HOOP = hoop();
    static final CraneShape PLUS = glyph(0x24C06C, 0xD0FFE0, "...ggg...", "...gGg...", "gggGGGggg", "gGGGGGGGg", "gggGGGggg", "...gGg...", "...ggg...");
    static final CraneShape DIZZY = glyph(0xFFE8A4, 0xFFFFFF, "....g....", "...ggg...", "ggggGgggg", ".ggGGGgg.", "..gGGGg..", ".gggGggg.", ".gg...gg.");

    private SeolyaShapes() {}

    private static CraneShape cube() {
        Cells cells = new Cells();
        cells.put(0, 0, 0, 0xFFFFFF);
        return cells.build(1.0D);
    }

    private static boolean inside(double[][] balls, int x, int y, int z) {
        if (y <= -4.5D + 1.1D * Math.sin(x * 0.45D) * Math.cos(z * 0.5D)) return false;
        for (double[] b : balls) if (Math.pow(x - b[0], 2.0D) + Math.pow((y - b[1]) * 1.12D, 2.0D) + Math.pow(z - b[2], 2.0D) < b[3] * b[3]) return true;
        return false;
    }

    /** 크고 작은 뭉치를 이어 붙인 구름. 위는 희고 밑면은 푸르스름합니다. */
    private static CraneShape cloud(double[][] balls, double size) {
        Cells cells = new Cells();
        int wide = 0, tall = 0;
        for (double[] b : balls) {
            wide = (int) Math.max(wide, Math.max(Math.abs(b[0]), Math.abs(b[2])) + b[3] + 1.0D);
            tall = (int) Math.max(tall, b[1] + b[3]);
        }
        for (int x = -wide; x <= wide; x++) for (int z = -wide; z <= wide; z++) for (int y = -6; y <= tall; y++) {
            if (!inside(balls, x, y, z)) continue;
            double high = y / (double) tall;
            int n = Math.floorMod(x * 71 + z * 37 + y * 13, 7);
            cells.put(x, y, z, !inside(balls, x, y - 1, z) ? n < 3 ? 0x8EA6D8 : 0xA3B8E2 : !inside(balls, x, y + 2, z) ? n < 2 ? 0xF3F8FF : 0xFFFFFF : high > 0.45D ? 0xEAF2FD : high > 0.12D ? 0xD3E0F6 : 0xB7C9EC);
        }
        return cells.build(size);
    }

    /** 여섯 갈래 눈송이 */
    private static CraneShape star() {
        Cells cells = new Cells();
        for (int i = -4; i <= 4; i++) {
            cells.put(0, i, 0, 0xFFFFFF);
            cells.put(i, Math.round(i * 0.55D), 0, 0xFFFFFF);
            cells.put(i, -Math.round(i * 0.55D), 0, 0xFFFFFF);
        }
        for (int s = -1; s <= 1; s += 2) {
            cells.put(s, 3, 0, 0xD8F0FF);
            cells.put(s, -3, 0, 0xD8F0FF);
            cells.put(3 * s, 0, 0, 0xD8F0FF);
            cells.put(2 * s, 0, 0, 0xD8F0FF);
        }
        return cells.build(0.15D);
    }

    private static CraneShape cap() {
        Cells cells = new Cells();
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
            boolean edge = Math.max(Math.abs(x), Math.abs(z)) == 5;
            int n = Math.floorMod(x * 7 + z * 13, 5), tall = Math.hypot(x, z) < 2.6D ? 3 : Math.hypot(x, z) < 4.6D ? 2 : 1;
            if (edge && n < 2) continue;
            for (int y = 0; y < tall; y++) cells.put(x, y, z, y == tall - 1 ? 0xFFFFFF : 0xCFDEF4);
            if (edge && n > 3) cells.put(x, -1, z, 0xE6EFFB);
        }
        return cells.build(0.84D);
    }

    /** 땅에 얇게 언 서리 */
    private static CraneShape frost(int seed) {
        Cells cells = new Cells();
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
            double n = Math.floorMod(x * 73 + z * 151 + seed * 37, 13) / 13.0D, r = Math.hypot(x, z * (1.1D + seed * 0.12D)) + n * 2.6D;
            if (r < 7.4D) cells.put(x, 0, z, n > 0.82D ? 0xFFFFFF : r > 6.2D ? 0xE6F8FF : Math.floorMod(x - z, 6) < 2 ? 0xB6E6FA : 0x8FD0F0);
        }
        return cells.build(1.0D);
    }

    private static CraneShape puff(int main, int side, int more, int low) {
        Cells cells = new Cells();
        cells.put(0, 0, 0, main);
        cells.put(1, 0, 0, main);
        cells.put(0, 1, 0, more);
        cells.put(0, 0, 1, side);
        cells.put(1, 0, 1, side);
        cells.put(-1, 0, 0, more);
        cells.put(0, -1, 0, low);
        return cells.build(0.5D);
    }

    private static CraneShape hoop() {
        Cells cells = new Cells();
        for (int x = -12; x <= 12; x++) for (int y = -12; y <= 12; y++) {
            double r = Math.hypot(x, y);
            if (r >= 12.2D || r <= 10.7D) continue;
            cells.put(x, y, 0, 0xFFFFFF);
            cells.put(x, y, 1, 0xB6E6FA);
        }
        return cells.build(1.0D / 24.0D);
    }

    /** 늘 보는 쪽을 향하는 작은 그림. 너비 1 */
    private static CraneShape glyph(int edge, int middle, String... rows) {
        Cells cells = new Cells();
        for (int y = 0; y < rows.length; y++) for (int x = 0; x < rows[y].length(); x++) {
            char ink = rows[y].charAt(x);
            if (ink != '.') cells.put(x - 4, 3 - y, 0, ink == 'G' ? middle : edge);
        }
        return cells.build(1.0D / 9.0D);
    }
}
