package changmin.changmin_villager_turret.dare;

import net.minecraftforge.common.ForgeConfigSpec;

/** 더 어려운 놀이들(심연, 서약, 악마의 뒷방, 악마 본체)의 숫자. serverconfig/changmin_villager_turret-dare.toml */
public final class DareConfig {

    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ABYSS;
    public static final ForgeConfigSpec.IntValue FLOOR_SECONDS;
    public static final ForgeConfigSpec.IntValue REST_SECONDS;
    public static final ForgeConfigSpec.IntValue FORK_SECONDS;
    public static final ForgeConfigSpec.DoubleValue FLOOR_HEALTH;
    public static final ForgeConfigSpec.DoubleValue FLOOR_EMERALDS;
    public static final ForgeConfigSpec.DoubleValue FLOOR_TOKENS;
    public static final ForgeConfigSpec.DoubleValue FLOOR_MEDALS;
    public static final ForgeConfigSpec.IntValue MAX_DEPTH_MULTIPLIER;

    public static final ForgeConfigSpec.BooleanValue BACKROOM;
    public static final ForgeConfigSpec.IntValue REEL_JACKPOT;
    public static final ForgeConfigSpec.IntValue REEL_GREAT;
    public static final ForgeConfigSpec.IntValue REEL_GOOD;
    public static final ForgeConfigSpec.IntValue HERO_EGG;
    public static final ForgeConfigSpec.IntValue HERO_TICKET;
    public static final ForgeConfigSpec.IntValue HERO_PRIZE;
    public static final ForgeConfigSpec.IntValue HERO_PITY;

    public static final ForgeConfigSpec.DoubleValue DEVIL_HEALTH;
    public static final ForgeConfigSpec.DoubleValue DEVIL_DAMAGE;
    public static final ForgeConfigSpec.IntValue DEVIL_AGAIN;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("abyss");
        ABYSS = b.comment("5단계를 깨면 심연의 문이 열리는지").define("enabled", true);
        FLOOR_SECONDS = b.comment("한 층의 시간(초)").defineInRange("floorSeconds", 180, 20, 3600);
        REST_SECONDS = b.comment("층 사이에 쉬며 저주를 고르는 시간(초)").defineInRange("restSeconds", 20, 5, 600);
        FORK_SECONDS = b.comment("5층마다 나갈지 고르는 시간(초). 지나면 보상을 받고 나갑니다.").defineInRange("forkSeconds", 45, 5, 600);
        FLOOR_HEALTH = b.comment("한 층 내려갈 때마다 늘어나는 좀비 체력. 한도가 없습니다.").defineInRange("floorHealth", 0.15D, 0.0D, 10.0D);
        FLOOR_EMERALDS = b.comment("한 층에 쌓이는 응축된 에메랄드 (저주 보상을 더하기 전)").defineInRange("floorEmeralds", 0.6D, 0.0D, 64.0D);
        FLOOR_TOKENS = b.comment("한 층에 쌓이는 상급 만능 토큰").defineInRange("floorTokens", 0.3D, 0.0D, 64.0D);
        FLOOR_MEDALS = b.comment("한 층에 쌓이는 용기의 훈장").defineInRange("floorMedals", 0.4D, 0.0D, 64.0D);
        MAX_DEPTH_MULTIPLIER = b.comment("더 내려갈 때마다 두 배가 되는 보상 배수의 한도").defineInRange("maxDepthMultiplier", 8, 1, 1024);
        b.pop();
        b.push("backroom");
        BACKROOM = b.comment("상점에서 악마의 뒷방에 들어갈 수 있는지").define("enabled", true);
        REEL_JACKPOT = b.comment("토큰 슬롯: 두 등급 위가 나올 확률(%)").defineInRange("reelJackpot", 2, 0, 100);
        REEL_GREAT = b.comment("토큰 슬롯: 한 등급 위가 나올 확률(%)").defineInRange("reelGreat", 10, 0, 100);
        REEL_GOOD = b.comment("토큰 슬롯: 같은 등급 세 개가 나올 확률(%). 나머지는 한 개").defineInRange("reelGood", 25, 0, 100);
        HERO_EGG = b.comment("영웅 뽑기: 영웅 알(%)").defineInRange("heroEgg", 2, 0, 100);
        HERO_TICKET = b.comment("영웅 뽑기: 영웅 소환권(%)").defineInRange("heroTicket", 8, 0, 100);
        HERO_PRIZE = b.comment("영웅 뽑기: 조각상과 열쇠(%). 나머지는 토큰과 물약").defineInRange("heroPrize", 15, 0, 100);
        HERO_PITY = b.comment("이만큼 뽑는 동안 영웅 알이 없으면 다음에 꼭 나옵니다.").defineInRange("heroPity", 50, 1, 10000);
        b.pop();
        b.push("trueDevil");
        DEVIL_HEALTH = b.comment("악마 본체의 체력").defineInRange("health", 6000.0D, 20.0D, 1000000.0D);
        DEVIL_DAMAGE = b.comment("악마 본체가 주는 피해의 배수").defineInRange("damage", 1.0D, 0.0D, 100.0D);
        DEVIL_AGAIN = b.comment("두 번째부터 이기면 받는 응축된 에메랄드").defineInRange("againEmeralds", 10, 0, 64);
        b.pop();
        SPEC = b.build();
    }

    private DareConfig() {}
}
