package changmin.changmin_villager_turret.roulette;

import net.minecraftforge.common.ForgeConfigSpec;

/** 악마의 룰렛 숫자. serverconfig/changmin_villager_turret-roulette.toml */
public final class RouletteConfig {

    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLED;
    public static final ForgeConfigSpec.IntValue WAIT_SECONDS;
    public static final ForgeConfigSpec.IntValue CHOOSE_SECONDS;
    public static final ForgeConfigSpec.DoubleValue SPECIAL_CHANCE;
    public static final ForgeConfigSpec.IntValue ZOMBIE_LIMIT;
    public static final ForgeConfigSpec.IntValue REST_SECONDS;
    public static final ForgeConfigSpec.IntValue KEEP_SECONDS;
    public static final ForgeConfigSpec.DoubleValue KEEP_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue KEEP_TIMES;
    public static final ForgeConfigSpec.IntValue INTEREST_LIMIT;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("roulette");
        ENABLED = b.comment("웨이브가 시작될 때 악마가 찾아오는지").define("enabled", true);
        WAIT_SECONDS = b.comment("아무도 도장을 집지 않을 때 악마가 기다리는 시간(초). 이동안 웨이브의 시간은 멈춥니다.").defineInRange("waitSeconds", 20, 3, 600);
        CHOOSE_SECONDS = b.comment("도장 횟수 창을 연 뒤에 기다리는 시간(초)").defineInRange("chooseSeconds", 60, 5, 600);
        SPECIAL_CHANCE = b.comment("특별 칸이 나올 확률 (도장을 네 번까지 찍을 때)").defineInRange("specialChance", 0.1D, 0.0D, 1.0D);
        ZOMBIE_LIMIT = b.comment("룰렛 때문에 좀비가 늘어도 한꺼번에 있는 수는 이만큼까지").defineInRange("zombieLimit", 60, 10, 300);
        REST_SECONDS = b.comment("'다음 쉬는 시간 동안' 이어지는 보상의 시간(초)").defineInRange("restSeconds", 240, 10, 3600);
        KEEP_SECONDS = b.comment("하드 보상을 받을지 맡길지 고르는 시간(초). 지나면 그냥 받습니다.").defineInRange("keepSeconds", 30, 5, 600);
        KEEP_MULTIPLIER = b.comment("보상을 악마에게 한 번 맡길 때마다 커지는 배수").defineInRange("keepMultiplier", 1.5D, 1.0D, 10.0D);
        KEEP_TIMES = b.comment("이어서 맡길 수 있는 횟수").defineInRange("keepTimes", 3, 0, 20);
        INTEREST_LIMIT = b.comment("악마의 이자로 받는 에메랄드의 한도").defineInRange("interestLimit", 64, 1, 6400);
        b.pop();
        SPEC = b.build();
    }

    private RouletteConfig() {}
}
