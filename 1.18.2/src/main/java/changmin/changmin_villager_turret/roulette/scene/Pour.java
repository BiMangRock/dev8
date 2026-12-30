package changmin.changmin_villager_turret.roulette.scene;

import net.minecraft.util.Mth;

/** 걸린 것이 많을 때 그림이 하나씩 쏟아져 나와 줄을 서는 때와 자리. 자리는 도안의 칸(32칸 = 1블록)입니다. */
public final class Pour {

    public static final double START = 0.5D;
    private static final double WIDTH = 168.0D;
    private static final double HEIGHT = 92.0D;

    private Pour() {}

    /** 하나가 나오고 다음 것이 나올 때까지(초) */
    public static double step(int count) {
        return Mth.clamp(6.0D / Math.max(1, count), 0.085D, 0.5D);
    }

    private static int columns(int count) {
        return Mth.ceil(Math.sqrt(count * 1.9D));
    }

    /** 칸 하나의 크기 */
    public static double cell(int count) {
        int columns = columns(count);
        int rows = Mth.ceil((double) count / columns);
        return Math.min(30.0D, Math.min(WIDTH / columns, HEIGHT / rows));
    }

    public static double x(int count, int index) {
        int columns = columns(count);
        int row = index / columns;
        int inRow = Math.min(columns, count - row * columns);
        return ((inRow - 1) / 2.0D - index % columns) * cell(count);
    }

    public static double y(int count, int index) {
        int columns = columns(count);
        int rows = Mth.ceil((double) count / columns);
        return 62.0D + ((rows - 1) / 2.0D - index / columns) * cell(count);
    }
}
