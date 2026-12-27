package changmin.changmin_villager_turret.banners;

import net.minecraftforge.common.ForgeConfigSpec;

/** 배너 설정. 서버가 정한 값이 접속한 사람에게도 맞춰집니다. 기본값은 도안의 제안값입니다. */
public final class BannersConfig {

    public static final ForgeConfigSpec SPEC;

    /** 영역이 배너보다 몇 칸 높거나 낮은 땅까지 따라가는지 */
    public static final int CLIMB = 3;

    private static final double STEP_DEFAULT = 0.05D;
    private static final double RADIUS_DEFAULT = 3.0D;
    private static final double RADIUS_PER_DOUBLE_DEFAULT = 1.5D;

    private static final ForgeConfigSpec.DoubleValue STEP;
    private static final ForgeConfigSpec.DoubleValue RADIUS;
    private static final ForgeConfigSpec.DoubleValue RADIUS_PER_DOUBLE;
    public static final ForgeConfigSpec.DoubleValue BASE_RANGE;
    public static final ForgeConfigSpec.DoubleValue DARE_REWARD;
    public static final ForgeConfigSpec.DoubleValue FROST_SLOW;
    public static final ForgeConfigSpec.DoubleValue POISON_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue FIRE_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue BOSS_SCALE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("겹치기: 효과 = 1 - (1 - step)^개수. 개수 제한은 없습니다.").push("stacking");
        STEP = b.comment("배너 하나가 남은 몫에서 채우는 비율 (0.05 = 5%)").defineInRange("step", STEP_DEFAULT, 0.0D, 0.99D);
        BASE_RANGE = b.comment("경험치, 할인, 행운, 용맹, 수호, 도전 배너가 닿는 거리(블록)").defineInRange("baseRange", 64.0D, 1.0D, 256.0D);
        DARE_REWARD = b.comment("도전 배너: 적이 세지는 비율의 몇 배로 보상이 늘어나는지").defineInRange("dareRewardMultiplier", 2.0D, 0.0D, 100.0D);
        b.pop();
        b.comment("서리, 독, 불 배너의 영역. 반지름 = radius + radiusPerDoubling x log2(개수)").push("area");
        RADIUS = b.comment("배너 1개의 반지름(블록)").defineInRange("radius", RADIUS_DEFAULT, 1.0D, 32.0D);
        RADIUS_PER_DOUBLE = b.comment("개수가 두 배가 될 때마다 넓어지는 칸").defineInRange("radiusPerDoubling", RADIUS_PER_DOUBLE_DEFAULT, 0.0D, 4.0D);
        FROST_SLOW = b.comment("서리: 적의 이동 속도가 줄어드는 비율").defineInRange("frostSlow", 0.30D, 0.0D, 0.99D);
        POISON_DAMAGE = b.comment("독: 적이 1초마다 받는 피해").defineInRange("poisonDamagePerSecond", 1.0D, 0.0D, 1000.0D);
        FIRE_DAMAGE = b.comment("불: 적이 1초마다 받는 피해").defineInRange("fireDamagePerSecond", 2.0D, 0.0D, 1000.0D);
        BOSS_SCALE = b.comment("보스에게 들어가는 영역 효과의 배율").defineInRange("bossScale", 0.5D, 0.0D, 1.0D);
        b.pop();
        SPEC = b.build();
    }

    private BannersConfig() {}

    /** 월드를 열기 전(아이템 설명을 미리 만들 때)에도 부를 수 있도록 기본값을 돌려줍니다. */
    private static double read(ForgeConfigSpec.DoubleValue value, double fallback) {
        return SPEC.isLoaded() ? value.get() : fallback;
    }

    /** 배너 count개의 효과 (0 이상 1 미만) */
    public static double share(long count) {
        return count <= 0 ? 0.0D : -Math.expm1(count * Math.log1p(-read(STEP, STEP_DEFAULT)));
    }

    /** 영역 배너 count개의 반지름(블록) */
    public static double radius(int count) {
        return read(RADIUS, RADIUS_DEFAULT) + read(RADIUS_PER_DOUBLE, RADIUS_PER_DOUBLE_DEFAULT) * Math.log(Math.max(1, count)) / Math.log(2.0D);
    }
}
