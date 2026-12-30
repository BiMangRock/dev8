package changmin.changmin_villager_turret.screens;

import net.minecraftforge.common.ForgeConfigSpec;

/** 웨이브, 현황판, 발판, 깃발, 상점 설정. 기본값은 작업 계획서의 제안값입니다. */
public final class ScreensConfig {

    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue MUTATIONS;
    public static final ForgeConfigSpec.DoubleValue SECOND_MUTATION_CHANCE;
    public static final ForgeConfigSpec.IntValue CLEAR_LEFTOVER;
    public static final ForgeConfigSpec.BooleanValue RETRY;
    public static final ForgeConfigSpec.IntValue STOP_SPAWN_SECONDS;
    public static final ForgeConfigSpec.DoubleValue REPEAT_HEALTH;
    public static final ForgeConfigSpec.DoubleValue REPEAT_HEALTH_MAX;
    public static final ForgeConfigSpec.IntValue REPEAT_COUNT;
    public static final ForgeConfigSpec.IntValue REPEAT_COUNT_MAX;
    public static final ForgeConfigSpec.IntValue BOSS_EVERY;
    public static final ForgeConfigSpec.DoubleValue DANGER_HEALTH;
    public static final ForgeConfigSpec.DoubleValue PAD_SECONDS;
    public static final ForgeConfigSpec.IntValue PAD_RANGE;
    public static final ForgeConfigSpec.IntValue FLAG_RANGE;
    public static final ForgeConfigSpec.IntValue FOCUS_SECONDS;

    public static final ForgeConfigSpec.IntValue SHOP_REFRESH_MINUTES;
    public static final ForgeConfigSpec.IntValue SHOP_ROLL_PRICE;
    public static final ForgeConfigSpec.DoubleValue RARE_CHANCE;
    public static final ForgeConfigSpec.IntValue RARE_HEALER_HERO_PRICE;
    public static final ForgeConfigSpec.IntValue RARE_GODDESS_PRICE;
    public static final ForgeConfigSpec.IntValue RARE_GOLDEN_STAFF_PRICE;
    public static final ForgeConfigSpec.IntValue RARE_TOKENS_PRICE;
    public static final ForgeConfigSpec.IntValue RARE_GUARD_LINKER_PRICE;
    public static final ForgeConfigSpec.IntValue RARE_RAGE_POTION_PRICE;
    public static final ForgeConfigSpec.IntValue RARE_GOLDEN_KEY_PRICE;
    public static final ForgeConfigSpec.IntValue RARE_STATUE_PRICE;
    public static final ForgeConfigSpec.IntValue RARE_REVIVAL_BELL_PRICE;
    public static final ForgeConfigSpec.IntValue SHOT_ENHANCED_PRICE;
    public static final ForgeConfigSpec.IntValue SHOT_PLUS_PRICE;
    public static final ForgeConfigSpec.IntValue SHOT_PERMANENT_PRICE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("wave");
        MUTATIONS = b.comment("웨이브 변이를 쓸지").define("mutations", true);
        SECOND_MUTATION_CHANCE = b.comment("변이가 두 개 붙을 확률").defineInRange("secondMutationChance", 0.30D, 0.0D, 1.0D);
        CLEAR_LEFTOVER = b.comment("시간이 끝났을 때 남은 좀비가 이 수 이하면 깬 것으로 봅니다").defineInRange("clearLeftover", 3, 0, 100);
        RETRY = b.comment("웨이브를 못 막으면 다음 단계로 가지 않고 같은 단계를 다시 할지").define("retry", true);
        STOP_SPAWN_SECONDS = b.comment("전투가 끝나기 이만큼(초) 전부터는 새 좀비가 나오지 않습니다. 0이면 끝까지 나옵니다").defineInRange("stopSpawnSeconds", 30, 0, 100);
        REPEAT_HEALTH = b.comment("5단계를 한 번 반복할 때마다 늘어나는 좀비 체력의 비율").defineInRange("repeatHealth", 0.10D, 0.0D, 10.0D);
        REPEAT_HEALTH_MAX = b.comment("반복으로 늘어나는 좀비 체력의 한도").defineInRange("repeatHealthMax", 2.0D, 0.0D, 10.0D);
        REPEAT_COUNT = b.comment("5단계를 한 번 반복할 때마다 늘어나는, 한꺼번에 있을 수 있는 좀비 수").defineInRange("repeatCount", 4, 0, 100);
        REPEAT_COUNT_MAX = b.comment("반복으로 늘어나는 좀비 수의 한도").defineInRange("repeatCountMax", 20, 0, 200);
        BOSS_EVERY = b.comment("5단계를 이만큼 반복할 때마다 보스 웨이브가 옵니다. 0이면 오지 않습니다").defineInRange("bossEvery", 5, 0, 100);
        b.pop().push("hud");
        DANGER_HEALTH = b.comment("체력이 이 비율 이하인 터렛을 위험으로 표시").defineInRange("dangerHealth", 0.30D, 0.0D, 1.0D);
        b.pop().push("pad");
        PAD_SECONDS = b.comment("발판에 서 있어야 하는 시간(초)").defineInRange("seconds", 5.0D, 1.0D, 60.0D);
        PAD_RANGE = b.comment("발판이 자원 수확 주민을 찾는 거리").defineInRange("range", 32, 4, 64);
        b.pop().push("flag");
        FLAG_RANGE = b.comment("깃발 명령이 닿는 거리").defineInRange("range", 32, 4, 64);
        FOCUS_SECONDS = b.comment("집중 공격이 이어지는 시간(초)").defineInRange("focusSeconds", 20, 1, 600);
        b.pop().push("shop");
        SHOP_REFRESH_MINUTES = b.comment("특가와 희귀 장터 물건이 바뀌는 시간(분)").defineInRange("refreshMinutes", 20, 1, 1440);
        SHOP_ROLL_PRICE = price(b, "rollPrice", "물건을 바로 새로 뽑는 첫 값 (에메랄드). 뽑을 때마다 두 배가 되고 64를 넘지 않습니다", 4);
        RARE_CHANCE = b.comment("물건이 바뀔 때 희귀 장터가 열릴 확률").defineInRange("rareChance", 0.25D, 0.0D, 1.0D);
        RARE_HEALER_HERO_PRICE = price(b, "rareHealerHero", "힐러 영웅 값 (응축된 에메랄드)", 5);
        RARE_GODDESS_PRICE = price(b, "rareGoddess", "화염의 여신 값 (응축된 에메랄드)", 3);
        RARE_GOLDEN_STAFF_PRICE = price(b, "rareGoldenStaff", "황금 지팡이 값 (응축된 에메랄드)", 4);
        RARE_TOKENS_PRICE = price(b, "rareTokens", "상급 토큰 3개 묶음 값 (응축된 에메랄드)", 2);
        RARE_GUARD_LINKER_PRICE = price(b, "rareGuardLinker", "경비 임명장 값 (에메랄드)", 16);
        RARE_RAGE_POTION_PRICE = price(b, "rareRagePotion", "분노의 물약 값 (에메랄드)", 12);
        RARE_GOLDEN_KEY_PRICE = price(b, "rareGoldenKey", "황금 열쇠 값 (에메랄드)", 24);
        RARE_STATUE_PRICE = price(b, "rareStatue", "조각상 값 (에메랄드)", 48);
        RARE_REVIVAL_BELL_PRICE = price(b, "rareRevivalBell", "부활의 종 값 (응축된 에메랄드)", 2);
        SHOT_ENHANCED_PRICE = price(b, "shotEnhanced", "투사체 강화 값 (응축된 에메랄드)", 1);
        SHOT_PLUS_PRICE = price(b, "shotPlus", "투사체 강화+ 값 (응축된 에메랄드)", 3);
        SHOT_PERMANENT_PRICE = price(b, "shotPermanent", "투사체 영구 옵션 값 (응축된 에메랄드)", 10);
        b.pop();
        SPEC = b.build();
    }

    private ScreensConfig() {}

    private static ForgeConfigSpec.IntValue price(ForgeConfigSpec.Builder b, String name, String comment, int value) {
        return b.comment(comment).defineInRange(name, value, 1, 64);
    }
}
