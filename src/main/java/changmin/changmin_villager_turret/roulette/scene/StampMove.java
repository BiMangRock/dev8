package changmin.changmin_villager_turret.roulette.scene;

/** 도장이 날아올라 여러 번 찍는 움직임의 때(초). 서버의 소리와 화면의 그림이 함께 씁니다. */
public final class StampMove {

    /** 처음 쾅 찍히는 때 */
    public static final double FIRST = 1.1D;
    private static final int MOST = 14;

    private StampMove() {}

    /** 처음 말고 더 찍는 모습의 횟수. 아주 많으면 줄여서 보여 줍니다. */
    public static int more(int stamps) {
        return Math.min(stamps - 1, MOST);
    }

    public static double step(int stamps) {
        return more(stamps) > 5 ? 0.13D : 0.24D;
    }

    /** 마지막으로 찍힌 때 */
    public static double end(int stamps) {
        int more = more(stamps);
        return FIRST + (more > 0 ? 0.28D + more * step(stamps) : 0.0D);
    }
}
