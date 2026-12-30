package changmin.changmin_villager_turret.rewards;

/** 만능 토큰. 터렛을 우클릭하면 그 터렛의 토큰으로 바뀝니다. ({@link RewardInteractions}) */
public class UniversalTokenItem extends PropItem {

    private final int grade;

    /** @param grade 0 하급, 1 중급, 2 상급 */
    public UniversalTokenItem(Properties properties, int grade) {
        super(properties);
        this.grade = grade;
    }

    public int grade() {
        return this.grade;
    }
}
