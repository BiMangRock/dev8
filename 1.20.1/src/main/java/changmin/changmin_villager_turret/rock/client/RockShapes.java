package changmin.changmin_villager_turret.rock.client;

import changmin.changmin_villager_turret.crane.client.CraneShape;
import changmin.changmin_villager_turret.crane.client.CraneShape.Cells;

/** 돌 조각, 먼지, 빛을 이루는 입체 덩어리. 크기는 1쯤이고 바닥에 그리는 그림은 하나도 없습니다. */
final class RockShapes {

    private static final int[] TONES = {0xD6BA9A, 0xB4967E, 0x9C8070, 0x8C7064};
    private static final int TOP = 0xE4CBA8;

    static final CraneShape[] ROCK = {rock(0), rock(1), rock(2)};
    static final CraneShape CUBE = cube();

    private RockShapes() {}

    private static boolean filled(int x, int y, int z, int kind) {
        return Math.abs(x) / 2.6D + Math.abs(y + (kind == 1 ? 0.3D : 0.0D)) / 2.0D + Math.abs(z) / 2.4D < 1.35D - (x * 7 + y * 5 + z * 3 + kind * 11 & 3) * 0.06D;
    }

    /** 모난 돌 하나. 위쪽 칸은 햇빛을 받아 밝습니다. */
    private static CraneShape rock(int kind) {
        Cells cells = new Cells();
        for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++) for (int z = -2; z <= 2; z++) {
            if (filled(x, y, z, kind)) cells.put(x, y, z, filled(x, y + 1, z, kind) ? TONES[(x * 3 + y * 5 + z * 7 + kind + 40) % 4] : TOP);
        }
        return cells.build(0.25D);
    }

    private static CraneShape cube() {
        Cells cells = new Cells();
        cells.put(0, 0, 0, 0xFFFFFF);
        return cells.build(1.0D);
    }
}
