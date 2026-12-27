package changmin.changmin_villager_turret.crane.client;

import changmin.changmin_villager_turret.crane.client.CraneShape.Cells;

/** 구름학의 효과를 이루는 입체 조각들. 바닥에 그리는 그림은 하나도 없습니다. */
final class CraneShapes {

    /** 깃털 색: 왼쪽, 오른쪽, 끝, 깃대 */
    private static final int[] WHITE = {0xFFFFFF, 0xD0D9E8, 0x384870, 0xC8F4EA};
    private static final int[] LILAC = {0xF8F4FF, 0xBEB0EC, 0x6C5AAC, 0xFFE8A4};
    private static final int[] JADE = {0xB8F2E6, 0x80DCD0, 0x24868A, 0xFFE8A4};

    /** 뿌리가 0이고 위로 뻗은 깃털. 끝이 +z로 휩니다. */
    static final CraneShape QUILL = feather(15, 2.4D, 1.0D, WHITE);
    static final CraneShape PLUME = feather(24, 4.2D, 1.0D, WHITE);
    static final CraneShape PLUME_JADE = feather(24, 4.2D, 1.0D, JADE);
    /** 길이가 1인 작은 깃털 */
    static final CraneShape[] SMALL = {feather(12, 2.0D, 1.0D / 12.0D, WHITE), feather(12, 2.0D, 1.0D / 12.0D, LILAC)};

    static final CraneShape CLOUD_SMALL = cloud(1.0D, new double[][]{{0, 0, 0, 4.4}, {4, -1, 1, 3.2}, {-4, -1, -1, 3.3}, {1, -1, -4, 2.8}});
    static final CraneShape CLOUD_BIG = cloud(1.15D, new double[][]{{0, -1, 0, 6}, {6, -1, 1, 4.6}, {-6, -1, 0, 4.8}, {2, -1, 5, 4.2}, {-3, -1, -5, 4.2}, {10, -2, 1, 2.8}, {-10, -2, -1, 2.8}});
    /** 크기가 1쯤인 구름 덩이. 흰 것과 옥빛 */
    static final CraneShape[] WISP = {wisp(0xFFFFFF, 0xEAF0FC, 0xC4CDEC), wisp(0xECFFFA, 0xB8F2E6, 0x80DCD0)};
    static final CraneShape CUBE = cube();

    static final CraneShape RING = ring();
    static final CraneShape GEM = gem();
    static final CraneShape PETAL = petal();
    static final CraneShape STAMEN = stamen();
    /** 지름이 1인 고리 */
    static final CraneShape HOOP = hoop();
    static final CraneShape STAR = star();

    private CraneShapes() {}

    private static double clamp(double k) { return Math.min(1.0D, Math.max(0.0D, k)); }

    private static CraneShape feather(int length, double wide, double size, int[] tone) {
        Cells cells = new Cells();
        for (int y = 0; y < length; y++) {
            double u = y / (length - 1.0D), w = u < 0.16D ? 0.0D : wide * Math.sin(Math.PI * Math.pow(clamp((u - 0.1D) / 0.92D), 0.72D));
            long z = Math.round(length * 0.16D * u * u), half = Math.round(w);
            for (long x = -half; x <= half; x++) {
                if (x == 0 || length > 12 && y % 7 == 5 && x > w - 1.3D) continue;
                cells.put(x, y, z - (Math.abs(x) > w * 0.6D ? 1 : 0), u > 0.74D ? tone[2] : x < 0 ? tone[0] : tone[1]);
            }
            cells.put(0, y, z, tone[3]);
            cells.put(0, y, z + 1, tone[3]);
        }
        return cells.build(size);
    }

    /** 공 여러 개를 겹친 뭉게구름. 밑은 평평합니다. */
    private static CraneShape cloud(double size, double[][] balls) {
        Cells cells = new Cells();
        for (int x = -14; x <= 14; x++) for (int y = -3; y <= 8; y++) for (int z = -14; z <= 14; z++) {
            for (double[] ball : balls) {
                double dx = x - ball[0], dy = (y - ball[1]) * 1.25D, dz = z - ball[2];
                if (dx * dx + dy * dy + dz * dz < ball[3] * ball[3]) cells.put(x, y, z, y > 0 ? 0xFFFFFF : y > -2 ? 0xEAF0FC : 0xC4CDEC);
            }
        }
        return cells.build(size);
    }

    private static CraneShape wisp(int top, int side, int under) {
        Cells cells = new Cells();
        for (int[] at : new int[][]{{0, 0, 0}, {1, 0, 0}, {0, 1, 0}}) cells.put(at[0], at[1], at[2], top);
        for (int[] at : new int[][]{{0, 0, 1}, {1, 0, 1}, {-1, 0, 0}}) cells.put(at[0], at[1], at[2], side);
        cells.put(0, -1, 0, under);
        return cells.build(0.5D);
    }

    private static CraneShape cube() {
        Cells cells = new Cells();
        cells.put(0, 0, 0, 0xFFFFFF);
        return cells.build(1.0D);
    }

    /** 약점의 금빛 고리. 네 끝이 뾰족합니다. */
    private static CraneShape ring() {
        Cells cells = new Cells();
        for (int x = -10; x <= 10; x++) for (int y = -10; y <= 10; y++) {
            double r = Math.hypot(x, y);
            if (r < 9.6D && r > 7.4D) for (int z = -1; z <= 1; z++) cells.put(x, y, z, r > 8.6D || z != 0 ? 0xFFD76E : 0xFFF3C8);
            else if (r <= 7.4D && r > 6.2D) cells.put(x, y, 0, 0x6C5AAC);
        }
        for (int[] way : new int[][]{{0, 1}, {1, 0}, {0, -1}, {-1, 0}}) for (int i = 10; i < 14; i++) for (int w = i < 12 ? -1 : 0; w <= (i < 12 ? 1 : 0); w++) {
            cells.put(way[0] * i + way[1] * w, way[1] * i + way[0] * w, 0, i > 12 ? 0xFFFFFF : 0xFFB93C);
        }
        return cells.build(0.82D);
    }

    private static CraneShape gem() {
        Cells cells = new Cells();
        for (int x = -4; x <= 4; x++) for (int y = -6; y <= 6; y++) for (int z = -4; z <= 4; z++) {
            if (Math.abs(x) + Math.abs(z) + Math.abs(y) * 0.7D <= 4.3D) cells.put(x, y, z, y > 1 ? 0xD8FFF4 : (x + z & 1) != 0 ? 0x5FE0C8 : 0x36C0AE);
        }
        return cells.build(0.82D);
    }

    /** 두 겹으로 두툼한 꽃잎. 바깥이 +z입니다. */
    private static CraneShape petal() {
        Cells cells = new Cells();
        int length = 25;
        for (int y = 0; y < length; y++) {
            double u = y / (length - 1.0D), w = 8.6D * Math.pow(Math.sin(Math.PI * Math.pow(clamp(0.13D + u * 0.87D), 0.82D)), 0.8D), base = 5.5D * u * u;
            if (Double.isNaN(w)) w = 0.0D;
            long half = Math.round(w);
            for (long x = -half; x <= half; x++) {
                double v = x / Math.max(1.0D, w);
                long z = Math.round(base - 3.4D * v * v);
                boolean edge = Math.abs(x) >= half || y == length - 1, vein = x == 0 || (Math.abs(x) + y) % 7 == 0;
                cells.put(x, y, z, edge ? 0xFFE8A4 : vein ? 0xE4FFF6 : u > 0.7D ? 0xB8F2E6 : u > 0.34D ? 0x80DCD0 : 0x48B6B2);
                cells.put(x, y, z - 1, edge ? 0xFFE8A4 : vein ? 0x80DCD0 : u > 0.6D ? 0x48B6B2 : 0x309A9A);
            }
        }
        return cells.build(1.12D);
    }

    private static CraneShape stamen() {
        Cells cells = new Cells();
        for (int y = 0; y < 9; y++) cells.put(0, y, 0, 0xB8F2E6);
        for (int x = -1; x <= 1; x++) for (int y = 9; y <= 11; y++) for (int z = -1; z <= 1; z++) {
            if (Math.abs(x) + Math.abs(y - 10) + Math.abs(z) < 3) cells.put(x, y, z, y > 10 ? 0xFFF3C8 : 0xFFD76E);
        }
        return cells.build(0.8D);
    }

    private static CraneShape hoop() {
        Cells cells = new Cells();
        for (int x = -12; x <= 12; x++) for (int y = -12; y <= 12; y++) {
            double r = Math.hypot(x, y);
            if (r >= 12.2D || r <= 10.7D) continue;
            cells.put(x, y, 0, 0xFFFFFF);
            cells.put(x, y, 1, 0xB8F2E6);
        }
        return cells.build(1.0D / 24.0D);
    }

    /** 기절한 적의 머리 위를 도는 별 */
    private static CraneShape star() {
        Cells cells = new Cells();
        String[] rows = {"....y....", "...yyy...", "yyyywyyyy", ".yywwwyy.", "..ywwwy..", ".yyywyyy.", ".yy...yy."};
        for (int y = 0; y < rows.length; y++) for (int x = 0; x < 9; x++) {
            char ink = rows[y].charAt(x);
            if (ink != '.') for (int z = 0; z < 2; z++) cells.put(x - 4, 3 - y, z, ink == 'w' ? 0xFFFFFF : 0xFFE070);
        }
        return cells.build(0.5D);
    }
}
