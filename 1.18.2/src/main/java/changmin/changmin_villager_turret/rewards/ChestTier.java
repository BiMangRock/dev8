package changmin.changmin_villager_turret.rewards;

/** 보상 상자 네 등급 */
public enum ChestTier {
    WOOD, IRON, GOLD, AMETHYST;

    private static final ChestTier[] VALUES = values();

    public String id() {
        return this.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** 모델과 이름에 쓰는 이름 */
    public String model() {
        return "reward_chest_" + this.id();
    }

    public boolean isBest() {
        return this == AMETHYST;
    }

    public ChestTier next() {
        return byId(this.ordinal() + 1);
    }

    public static ChestTier byId(int id) {
        return VALUES[Math.max(0, Math.min(VALUES.length - 1, id))];
    }

    /** 웨이브 단계 1~5 → 상자. 1, 2단계 나무, 3단계 철, 4단계 황금, 5단계 자수정 */
    public static ChestTier forStage(int stage) {
        return stage <= 2 ? WOOD : byId(stage - 2);
    }
}
