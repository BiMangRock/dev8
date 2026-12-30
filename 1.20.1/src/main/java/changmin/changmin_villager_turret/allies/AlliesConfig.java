package changmin.changmin_villager_turret.allies;

import net.minecraftforge.common.ForgeConfigSpec;

/** 황금과 영웅 묶음의 숫자. 뜻은 src/main/parts/allies/정한값.md 에도 적혀 있습니다. */
public final class AlliesConfig {

    public static final ForgeConfigSpec SPEC;

    // 황금으로 굳은 몹
    public static final ForgeConfigSpec.IntValue STATUE_SECONDS;
    public static final ForgeConfigSpec.IntValue STATUE_HITS;
    public static final ForgeConfigSpec.IntValue STATUE_LIMIT;
    public static final ForgeConfigSpec.IntValue GOLD_PER_MOB;
    public static final ForgeConfigSpec.IntValue GOLD_PER_WAVE;

    // 황금 땅
    public static final ForgeConfigSpec.DoubleValue GROUND_RADIUS;
    public static final ForgeConfigSpec.IntValue STAFF_GROUND_SECONDS;
    public static final ForgeConfigSpec.BooleanValue GROUND_DROPS_GOLD;

    // 황금 지팡이
    public static final ForgeConfigSpec.IntValue STAFF_USES;
    public static final ForgeConfigSpec.IntValue STAFF_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue STAFF_BOSS_DAMAGE;

    // 황금 박쥐
    public static final ForgeConfigSpec.IntValue BAT_IRON_LEVEL;
    public static final ForgeConfigSpec.IntValue BAT_CROWN_LEVEL;
    public static final ForgeConfigSpec.IntValue BAT_AMETHYST_LEVEL;
    public static final ForgeConfigSpec.DoubleValue BAT_RANGE;
    public static final ForgeConfigSpec.IntValue BAT_SHOT_TICKS;
    public static final ForgeConfigSpec.DoubleValue BAT_BOSS_DAMAGE;
    public static final ForgeConfigSpec.IntValue BAT_BREATH_SECONDS;
    public static final ForgeConfigSpec.IntValue BAT_GROUND_SECONDS;
    public static final ForgeConfigSpec.IntValue BAT_SLEEP_SECONDS;

    // 잠깐 부른 영웅
    public static final ForgeConfigSpec.IntValue HERO_GUEST_SECONDS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("golden_statue");
        STATUE_SECONDS = b.comment("황금으로 굳은 몹이 저절로 깨질 때까지의 시간(초)").defineInRange("seconds", 300, 5, 86400);
        STATUE_HITS = b.comment("플레이어가 몇 번 때리면 깨지는지").defineInRange("hits", 3, 1, 1000);
        STATUE_LIMIT = b.comment("한 세계에 한꺼번에 있을 수 있는 수. 넘으면 오래된 것부터 깨집니다").defineInRange("limit", 20, 1, 500);
        GOLD_PER_MOB = b.comment("하나가 깨질 때 나오는 금 조각 수").defineInRange("goldPerMob", 2, 0, 64);
        GOLD_PER_WAVE = b.comment("한 웨이브(웨이브가 없으면 5분) 동안 나올 수 있는 금 조각 수").defineInRange("goldPerWave", 64, 0, 100000);
        b.pop();
        b.push("golden_ground");
        GROUND_RADIUS = b.comment("지팡이를 한 번 쐈을 때 변하는 반지름(칸)").defineInRange("radius", 4.3D, 1.0D, 12.0D);
        STAFF_GROUND_SECONDS = b.comment("지팡이로 만든 황금 땅이 원래대로 돌아오는 시간(초). 0이면 돌아오지 않습니다").defineInRange("staffGroundSeconds", 0, 0, 86400);
        GROUND_DROPS_GOLD = b.comment("true면 황금 땅을 캘 때 원래 블록 대신 금 조각 하나가 나옵니다").define("dropsGold", false);
        b.pop();
        b.push("golden_staff");
        STAFF_USES = b.comment("새 지팡이를 쓸 수 있는 횟수").defineInRange("uses", 128, 1, 100000);
        STAFF_COOLDOWN_TICKS = b.comment("다시 쏘기까지 걸리는 시간(20 = 1초)").defineInRange("cooldownTicks", 30, 0, 12000);
        STAFF_BOSS_DAMAGE = b.comment("굳지 않는 보스가 맞았을 때 받는 피해").defineInRange("bossDamage", 4.0D, 0.0D, 1000.0D);
        b.pop();
        b.push("golden_bat");
        BAT_IRON_LEVEL = b.comment("철갑 박쥐로 자라는 레벨").defineInRange("ironLevel", 5, 2, 1000);
        BAT_CROWN_LEVEL = b.comment("왕관 박쥐로 자라고 브레스를 배우는 레벨").defineInRange("crownLevel", 10, 2, 1000);
        BAT_AMETHYST_LEVEL = b.comment("자수정 박쥐로 자라는 레벨").defineInRange("amethystLevel", 20, 2, 1000);
        BAT_RANGE = b.comment("적을 알아보는 거리(칸)").defineInRange("range", 14.0D, 4.0D, 64.0D);
        BAT_SHOT_TICKS = b.comment("금을 다시 쏘기까지 걸리는 시간(20 = 1초)").defineInRange("shotTicks", 40, 10, 1200);
        BAT_BOSS_DAMAGE = b.comment("굳지 않는 보스가 한 번 맞을 때 받는 피해").defineInRange("bossDamage", 4.0D, 0.0D, 1000.0D);
        BAT_BREATH_SECONDS = b.comment("브레스를 다시 뿜기까지 걸리는 시간(초)").defineInRange("breathSeconds", 20, 5, 3600);
        BAT_GROUND_SECONDS = b.comment("브레스가 만든 황금 땅이 원래대로 돌아오는 시간(초). 0이면 돌아오지 않습니다").defineInRange("groundSeconds", 300, 0, 86400);
        BAT_SLEEP_SECONDS = b.comment("적이 없을 때 횃대로 돌아가 자기까지 걸리는 시간(초)").defineInRange("sleepSeconds", 6, 1, 3600);
        b.pop();
        b.push("hero_guest");
        HERO_GUEST_SECONDS = b.comment("잠깐 부른 영웅이 웨이브가 끝나지 않아도 돌아가는 시간(초)").defineInRange("maxSeconds", 600, 10, 86400);
        b.pop();
        SPEC = b.build();
    }

    private AlliesConfig() {}
}
