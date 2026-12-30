package changmin.changmin_villager_turret.tide.client;

import changmin.changmin_villager_turret.crane.client.CraneShape;
import changmin.changmin_villager_turret.crane.client.CraneShape.Cells;

/** 너울의 효과를 이루는 입체 조각들. 뾰족한 것 없이 둥글고, 바닥에 그리는 그림은 하나도 없습니다. */
final class TideShapes {

    private interface Paint {
        int at(int x, int y, int z);
    }

    /** 깊은 물에서 거품까지 */
    private static final int[] SEA = {0x0F5A6C, 0x167A88, 0x22A0A6, 0x5CD0C8, 0xB8F4E8, 0xFFFFFF};

    /** 앞(+z)으로 말려 넘어가는 물벽 한 토막. 너비 8, 높이 15 */
    static final CraneShape[] CURL = {curl(0), curl(1), curl(2)};
    /** 아래 셋은 반지름이 1쯤 됩니다: 밑이 평평한 물 언덕, 물방울, 거품 뭉치 */
    static final CraneShape[] HILL = {hill(0), hill(1)};
    static final CraneShape BLOB = ball(3.4D, -99, (x, y, z) -> x < 0 && y > 1 && z > 0 ? SEA[5] : y > 1 ? SEA[4] : y > -2 ? SEA[3] : SEA[2]);
    static final CraneShape PUFF = puff();
    /** 촉수 밑동을 에워싼 깨진 바위와 거품 */
    static final CraneShape[] STONE = {stone(0), stone(1), stone(2)};
    static final CraneShape FOAM = foam();
    /** 영혼을 낚는 촉수의 마디. 반지름이 0.5쯤 */
    static final CraneShape LINK = link();
    static final CraneShape PLUS = plus();
    static final CraneShape CUBE = cube();

    private TideShapes() {}

    private static CraneShape curl(int kind) {
        Cells cells = new Cells();
        for (int x = -4; x < 4; x++) {
            int top = x > -3 && x < 2 ? 16 : 15;
            for (int y = 0; y < top; y++) {
                double u = y / 15.0D;
                long back = Math.round(-11.0D * Math.pow(Math.max(0.0D, 1.0D - u), 1.7D) - 1.0D + 4.0D * u * u);
                long front = Math.round(2.4D * Math.pow(1.0D - u, 3.0D) - 2.6D * Math.sin(Math.PI * u) + 5.5D * u * u * u);
                for (long z = back; z <= front; z++) {
                    if (z < front - 2 && z > back + 1 && y <= 11) continue;
                    int face = (y + kind + (x > -3 && x < 2 ? 1 : 0)) % 6 == 0 || y > 10 ? 3 : 2;
                    cells.put(x, y, z, SEA[y > 13 ? 3 : z == front ? face : y > 10 ? 3 : y > 5 ? 2 : 1]);
                }
            }
            for (int i = 0; i < 4; i++) {
                double a = i / 5.0D * 1.9D;
                long z = Math.round(5.0D + 5.4D * Math.sin(a)), y = Math.round(top - 3.4D + 3.6D * Math.cos(a));
                for (int e = 0; e < 2; e++) cells.put(x, y - e, z - (i > 2 ? 0 : e), SEA[i > 2 ? 4 : 3]);
            }
        }
        return cells.build(1.0D);
    }

    private static CraneShape hill(int kind) {
        return ball(6.4D, 0, (x, y, z) -> y > 5 ? SEA[5] : y > 4 && (x + z + kind) % 3 != 0 ? SEA[4] : y > 2 || (x * 3 + z + kind) % 5 == 0 ? SEA[3] : SEA[2]);
    }

    private static CraneShape ball(double radius, int low, Paint paint) {
        Cells cells = new Cells();
        int n = (int) Math.ceil(radius);
        for (int x = -n; x <= n; x++) for (int y = Math.max(low, -n); y <= n; y++) for (int z = -n; z <= n; z++) {
            if (x * x + y * y + z * z < radius * radius) cells.put(x, y, z, paint.at(x, y, z));
        }
        return cells.build(1.0D / radius);
    }

    private static CraneShape puff() {
        double[][] balls = {{0, 0, 0, 3.6}, {3, -1, 1, 2.6}, {-3, -1, 0, 2.8}, {0, -1, -3, 2.4}, {1, 2, 1, 2.4}};
        Cells cells = new Cells();
        for (int x = -6; x <= 6; x++) for (int y = -3; y <= 5; y++) for (int z = -5; z <= 5; z++) for (double[] ball : balls) {
            double dx = x - ball[0], dy = y - ball[1], dz = z - ball[2];
            if (dx * dx + dy * dy + dz * dz < ball[3] * ball[3]) cells.put(x, y, z, y > 0 ? SEA[5] : y > -2 ? 0xE2FBF6 : SEA[4]);
        }
        return cells.build(0.2D);
    }

    private static CraneShape stone(int kind) {
        Cells cells = new Cells();
        for (int x = -3; x <= 3; x++) for (int y = -2; y <= 3; y++) for (int z = -2; z <= 2; z++) {
            if (Math.abs(x + (kind - 1) * 0.5D) * 0.8D + Math.abs(y) * 0.8D + Math.abs(z) * (1.0D + kind * 0.2D) >= 3.6D) continue;
            cells.put(x, y, z, y > 1 ? 0x9AA8AC : (x * 3 + z + y * 2 + kind) % 4 == 0 ? 0x5B6B73 : 0x74858C);
        }
        return cells.build(1.0D);
    }

    private static CraneShape foam() {
        Cells cells = new Cells();
        for (int[] at : new int[][]{{0, 0, 0, 5}, {1, 0, 0, 5}, {0, 1, 0, 5}, {0, 0, 1, 4}, {1, 0, 1, 4}, {-1, 0, 0, 4}, {0, 0, -1, 3}}) cells.put(at[0], at[1], at[2], SEA[at[3]]);
        return cells.build(1.0D);
    }

    private static CraneShape link() {
        return ball(2.7D, -99, (x, y, z) -> y > 0 ? 0xC8FFE0 : y < -1 ? 0x24A878 : (x + z) % 2 != 0 ? 0x7CF0B8 : 0x54D89C);
    }

    private static CraneShape plus() {
        Cells cells = new Cells();
        for (int x = -3; x <= 3; x++) for (int y = -3; y <= 3; y++) for (int z = -1; z <= 1; z++) {
            if (Math.abs(x) > 1 && Math.abs(y) > 1) continue;
            cells.put(x, y, z, x == 0 && Math.abs(y) < 3 || y == 0 && Math.abs(x) < 3 ? 0xD8FFE4 : 0x2CC878);
        }
        return cells.build(0.9D);
    }

    private static CraneShape cube() {
        Cells cells = new Cells();
        cells.put(0, 0, 0, 0xFFFFFF);
        return cells.build(1.0D);
    }
}
