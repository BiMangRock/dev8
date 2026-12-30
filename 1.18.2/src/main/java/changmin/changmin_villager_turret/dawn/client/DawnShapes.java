package changmin.changmin_villager_turret.dawn.client;

import changmin.changmin_villager_turret.crane.client.CraneShape;
import changmin.changmin_villager_turret.crane.client.CraneShape.Cells;

/** 여명의 효과를 이루는 입체 조각들. 모두 둥글게 다듬었고, 바닥에 그리는 그림은 하나도 없습니다. */
final class DawnShapes {

    private static final int[] SUN = {0xFFF6D0, 0xFFE68A, 0xFFD04E, 0xFFB03A};

    static final CraneShape CUBE = cube();
    /** 반지름이 1인 해. 작은 것과 큰 것 */
    static final CraneShape SMALL = ball(5);
    static final CraneShape BIG = ball(12);
    /** 뿌리가 0이고 위로 뻗은, 양끝이 둥근 햇살. 길이 1 */
    static final CraneShape RAY = ray();
    /** 가운데가 0이고 길이가 1인 초승달 */
    static final CraneShape MOON = moon();
    static final CraneShape TINY = tiny();
    /** 반지름이 24인 반쪽 해. 지평선 줄무늬가 있습니다. */
    static final CraneShape HALF = half();
    static final CraneShape STONE = stone();
    /** 손잡이가 0이고 앞(-z)으로 뻗은 바늘. 길이 1 */
    static final CraneShape HAND = hand();
    /** 반지름이 1인 반구 */
    static final CraneShape DOME = dome();
    /** 지름이 1인 고리 */
    static final CraneShape HOOP = hoop();
    /** 빨라진 터렛 둘레로 떠오르는 겹화살표. 높이 1 */
    static final CraneShape FAST = fast();

    private DawnShapes() {}

    private static CraneShape cube() {
        Cells cells = new Cells();
        cells.put(0, 0, 0, 0xFFFFFF);
        return cells.build(1.0D);
    }

    private static CraneShape ball(int radius) {
        Cells cells = new Cells();
        for (int x = -radius; x <= radius; x++) for (int y = -radius; y <= radius; y++) for (int z = -radius; z <= radius; z++) {
            if (Math.sqrt(x * x + y * y + z * z) > radius + 0.3D) continue;
            double n = Math.sin(x * 0.9D + y * 0.5D) + Math.sin(y * 0.8D - z * 0.7D) + Math.sin(z * 0.9D + x * 0.3D);
            cells.put(x, y, z, SUN[n > 1.1D ? 0 : n > -0.2D ? 1 : n > -1.3D ? 2 : 3]);
        }
        return cells.build(1.0D / (radius + 0.5D));
    }

    private static CraneShape ray() {
        Cells cells = new Cells();
        for (int y = 0; y < 18; y++) {
            int end = Math.min(y, 17 - y);
            double r = end < 1 ? 2.3D : end < 2 ? 3.7D : end < 3 ? 4.6D : 5.3D;
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) if (Math.hypot(x, z) <= r) cells.put(x, y, z, y > 13 ? 0xFFF6D0 : y > 8 ? 0xFFE68A : y > 3 ? 0xFFD860 : 0xFFC04C);
        }
        return cells.build(1.0D / 18.0D);
    }

    private static CraneShape moon() {
        Cells cells = new Cells();
        for (int y = -10; y <= 10; y++) for (int x = -3; x <= 8; x++) {
            double u = 1.0D - Math.pow(y / 10.5D, 2.0D), a = 6.6D * u - 2.0D, b = a - 4.4D * u;
            if (x <= a && x >= b) for (int z = 0; z < 2; z++) cells.put(x, y, z, x > a - 1.2D ? 0xFFFFFF : x > a - 2.6D ? 0xFFE68A : 0xFFA24A);
        }
        return cells.build(1.0D / 21.0D);
    }

    private static CraneShape tiny() {
        Cells cells = new Cells();
        cells.put(0, 0, 0, 0xFFF6D0);
        cells.put(1, 0, 0, 0xFFD860);
        cells.put(-1, 0, 0, 0xFFD860);
        cells.put(0, 1, 0, 0xFFD860);
        cells.put(0, -1, 0, 0xFFB63C);
        cells.put(0, 0, 1, 0xFFE68A);
        cells.put(0, 0, -1, 0xFFE68A);
        return cells.build(1.0D / 3.0D);
    }

    private static CraneShape half() {
        Cells cells = new Cells();
        for (int x = -24; x <= 24; x++) for (int y = 0; y <= 24; y++) {
            double k = Math.hypot(x, y) / 24.0D;
            if (k > 1.0125D || y == 3 || y == 4 || y == 9) continue;
            for (int z = 0; z < 2; z++) cells.put(x, y, z, k > 0.93D ? 0xE8705C : k > 0.82D ? 0xFFA278 : k > 0.68D ? 0xFFB63C : k > 0.48D ? 0xFFD860 : 0xFFF0A8);
        }
        return cells.build(1.0D);
    }

    /** 크림색 돌에 금테를 두르고 위에 작은 받침을 올린 기둥 */
    private static CraneShape stone() {
        Cells cells = new Cells();
        for (int y = 0; y < 17; y++) {
            int w = y < 2 || y == 12 ? 3 : y > 14 ? 1 : 2;
            for (int x = -w; x <= w; x++) for (int z = -w; z <= w; z++) {
                if (w > 1 && Math.abs(x) == w && Math.abs(z) == w) continue;
                int n = Math.floorMod(x * 7 + y * 13 + z * 5, 6);
                cells.put(x, y, z, y == 12 || y == 1 ? 0xE2A838 : y > 14 ? 0xFFE69C : x == 0 && Math.abs(z) == w && y > 3 && y < 10 ? 0xE2A838 : n == 0 ? 0xD8C8AC : n < 3 ? 0xECE0C6 : 0xF6EEDA);
            }
        }
        return cells.build(1.0D);
    }

    private static CraneShape hand() {
        Cells cells = new Cells();
        for (int z = 0; z < 60; z++) {
            int w = z < 6 ? 1 : z < 57 ? 2 : z < 59 ? 1 : 0, h = z < 58 ? 1 : 0;
            for (int x = -w; x <= w; x++) for (int y = -h; y <= h; y++) cells.put(x, y, -z, Math.abs(x) == w ? 0xFFD860 : y != 0 ? 0xFFF0A8 : 0xFFFFFF);
        }
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 6; i++) {
            cells.put(s * (3 + Math.min(i, 5 - i)), 0, -40 - i, 0xFFB63C);
            cells.put(s * 2, 0, -40 - i, 0xFFD860);
        }
        return cells.build(1.0D / 60.0D);
    }

    private static CraneShape dome() {
        Cells cells = new Cells();
        for (int x = -17; x <= 17; x++) for (int y = 0; y <= 17; y++) for (int z = -17; z <= 17; z++) {
            double k = y / 17.0D;
            if (Math.sqrt(x * x + y * y + z * z) <= 17.3D) cells.put(x, y, z, k > 0.8D ? 0xFFF6D0 : k > 0.5D ? 0xFFE68A : k > 0.2D ? 0xFFDC70 : 0xFFD04E);
        }
        return cells.build(1.0D / 17.0D);
    }

    private static CraneShape hoop() {
        Cells cells = new Cells();
        for (int x = -12; x <= 12; x++) for (int y = -12; y <= 12; y++) {
            double r = Math.hypot(x, y);
            if (r >= 12.2D || r <= 10.7D) continue;
            cells.put(x, y, 0, 0xFFFFFF);
            cells.put(x, y, 1, 0xFFD860);
        }
        return cells.build(1.0D / 24.0D);
    }

    private static CraneShape fast() {
        Cells cells = new Cells();
        String[] rows = {".....y.....", "....ywy....", "...ywwwy...", "..yww.wwy..", "..yy...yy..", ".....y.....", "....ywy....", "...ywwwy...", "..yww.wwy.."};
        for (int y = 0; y < rows.length; y++) for (int x = 0; x < 11; x++) {
            char ink = rows[y].charAt(x);
            if (ink != '.') for (int z = 0; z < 2; z++) cells.put(x - 5, 4 - y, z, ink == 'w' ? 0xFFFFFF : 0xFFD04E);
        }
        return cells.build(1.0D / 9.0D);
    }
}
