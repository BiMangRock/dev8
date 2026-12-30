package changmin.changmin_villager_turret.genie;

import changmin.changmin_villager_turret.genie.wish.Wish;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.EnumMap;
import java.util.Map;

/** 지니 램프 설정. 기본값은 모두 도안의 제안값이고, 뜻은 src/main/parts/genie/정한값.md 에도 적혀 있습니다. */
public final class GenieConfig {

    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.IntValue WISHES_PER_LAMP;
    public static final ForgeConfigSpec.IntValue RANGE;

    public static final Map<Wish, ForgeConfigSpec.IntValue> WEIGHTS = new EnumMap<>(Wish.class);

    public static final ForgeConfigSpec.IntValue POWER_SECONDS;
    public static final ForgeConfigSpec.IntValue POWER_PERCENT;
    public static final ForgeConfigSpec.IntValue SPEED_SECONDS;
    public static final ForgeConfigSpec.IntValue SPEED_PERCENT;
    public static final ForgeConfigSpec.IntValue SHIELD_SECONDS;
    public static final ForgeConfigSpec.IntValue SHIELD_PERCENT;
    public static final ForgeConfigSpec.IntValue EMERALDS;
    public static final ForgeConfigSpec.IntValue RAIN_NUGGETS;
    public static final ForgeConfigSpec.IntValue RAIN_INGOTS;
    public static final ForgeConfigSpec.IntValue RAIN_EMERALDS;
    public static final ForgeConfigSpec.IntValue ICE_SECONDS;
    public static final ForgeConfigSpec.IntValue MASK_PERCENT;
    public static final ForgeConfigSpec.IntValue MASK_REWARD;
    public static final ForgeConfigSpec.DoubleValue CHICKEN_HEALTH;
    public static final ForgeConfigSpec.DoubleValue GIANT_CHICKEN_HEALTH;
    public static final ForgeConfigSpec.DoubleValue GIANT_CHICKEN_DAMAGE;
    public static final ForgeConfigSpec.IntValue GIANT_CHICKEN_EMERALDS;
    public static final ForgeConfigSpec.IntValue CHICKEN_SECONDS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("lamp");
        WISHES_PER_LAMP = b.comment("램프 하나로 빌 수 있는 소원 수. 다 쓰면 램프가 사라집니다").defineInRange("wishesPerLamp", 1, 1, 100);
        RANGE = b.comment("소원이 닿는 거리(칸). 이 안의 터렛과 적에게만 듣습니다").defineInRange("range", 64, 8, 128);
        b.pop();
        b.comment("소원이 나올 비율. 0이면 나오지 않습니다").push("chance");
        for (Wish wish : Wish.values()) WEIGHTS.put(wish, b.defineInRange(wish.id, wish.defaultWeight, 0, 10000));
        b.pop().push("wish");
        POWER_SECONDS = b.comment("불끈 소원: 이어지는 시간(초)").defineInRange("powerSeconds", 60, 1, 3600);
        POWER_PERCENT = b.comment("불끈 소원: 터렛 공격력이 느는 비율(%)").defineInRange("powerPercent", 30, 1, 1000);
        SPEED_SECONDS = b.comment("후다닥 소원: 이어지는 시간(초)").defineInRange("speedSeconds", 60, 1, 3600);
        SPEED_PERCENT = b.comment("후다닥 소원: 터렛이 빨라지는 비율(%)").defineInRange("speedPercent", 30, 1, 200);
        SHIELD_SECONDS = b.comment("든든 소원: 이어지는 시간(초)").defineInRange("shieldSeconds", 45, 1, 3600);
        SHIELD_PERCENT = b.comment("든든 소원: 터렛이 덜 다치는 비율(%)").defineInRange("shieldPercent", 50, 1, 100);
        EMERALDS = b.comment("초록 한 줌: 에메랄드 수").defineInRange("emeralds", 16, 1, 256);
        RAIN_NUGGETS = b.comment("금화 비: 금화(금 조각) 수").defineInRange("rainNuggets", 36, 0, 256);
        RAIN_INGOTS = b.comment("금화 비: 금괴(금 주괴) 수").defineInRange("rainIngots", 12, 0, 256);
        RAIN_EMERALDS = b.comment("금화 비: 에메랄드 수").defineInRange("rainEmeralds", 12, 0, 256);
        ICE_SECONDS = b.comment("꽁꽁 소원: 적이 얼어 있는 시간(초)").defineInRange("iceSeconds", 10, 1, 300);
        MASK_PERCENT = b.comment("여우 가면: 적의 체력과 공격력이 느는 비율(%)").defineInRange("maskPercent", 50, 0, 1000);
        MASK_REWARD = b.comment("여우 가면: 쓰러뜨렸을 때 나오는 물건과 경험치의 배수").defineInRange("maskReward", 2, 1, 10);
        CHICKEN_HEALTH = b.comment("꼬끼오: 닭의 체력").defineInRange("chickenHealth", 4.0D, 1.0D, 1000.0D);
        GIANT_CHICKEN_HEALTH = b.comment("꼬끼오: 거대 닭의 체력").defineInRange("giantChickenHealth", 60.0D, 1.0D, 1000.0D);
        GIANT_CHICKEN_DAMAGE = b.comment("꼬끼오: 거대 닭이 쪼는 피해").defineInRange("giantChickenDamage", 5.0D, 0.0D, 1000.0D);
        GIANT_CHICKEN_EMERALDS = b.comment("꼬끼오: 거대 닭을 잡으면 나오는 에메랄드 수").defineInRange("giantChickenEmeralds", 5, 0, 64);
        CHICKEN_SECONDS = b.comment("꼬끼오: 닭이 저절로 사라지는 시간(초). 남은 닭 때문에 웨이브가 안 끝나는 일을 막습니다").defineInRange("chickenSeconds", 60, 5, 600);
        b.pop();
        SPEC = b.build();
    }

    private GenieConfig() {}
}
