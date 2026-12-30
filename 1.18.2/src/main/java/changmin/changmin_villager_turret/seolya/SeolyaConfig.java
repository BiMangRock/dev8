package changmin.changmin_villager_turret.seolya;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

/** 설야의 숫자. 뜻은 src/main/parts/seolya/정한값.md 에도 적혀 있습니다. */
public final class SeolyaConfig {

    public static final ForgeConfigSpec SPEC;

    public static final IntValue SNOW_LEVEL;
    public static final IntValue BUD_LEVEL;
    public static final IntValue WINTER_LEVEL;

    public static final DoubleValue RANGE;
    public static final IntValue ICICLE_TICKS;
    public static final DoubleValue ICICLE_DAMAGE;
    public static final DoubleValue FROST_DAMAGE;
    public static final DoubleValue FROST_RADIUS;
    public static final IntValue FROST_SLOW;
    public static final IntValue HAND_COOLDOWN;
    public static final DoubleValue HAND_DAMAGE;
    public static final IntValue HAND_COUNT;
    public static final DoubleValue HAND_FREEZE;
    public static final IntValue SNOW_COOLDOWN;
    public static final DoubleValue SNOW_DAMAGE;
    public static final DoubleValue SNOW_RADIUS;
    public static final IntValue SNOW_ICE;
    public static final IntValue BUD_COOLDOWN;
    public static final DoubleValue BUD_HEAL;
    public static final DoubleValue BUD_MEND;
    public static final IntValue BUD_COUNT;
    public static final DoubleValue BUD_DAMAGE;
    public static final IntValue WINTER_COOLDOWN;
    public static final IntValue WINTER_SECONDS;
    public static final DoubleValue WINTER_RADIUS;
    public static final DoubleValue WINTER_CHILL;
    public static final DoubleValue WINTER_FREEZE_AFTER;
    public static final DoubleValue WINTER_DAMAGE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("growth");
        SNOW_LEVEL = b.comment("첫눈을 배우는 레벨").defineInRange("snowLevel", 2, 1, 1000);
        BUD_LEVEL = b.comment("동백 겨울잠을 배우는 레벨").defineInRange("budLevel", 3, 1, 1000);
        WINTER_LEVEL = b.comment("궁극기 온 세상 겨울을 배우는 레벨").defineInRange("winterLevel", 5, 1, 1000);
        b.pop();
        b.push("skills");
        RANGE = b.comment("적을 알아보고 고드름을 던지는 거리(칸)").defineInRange("range", 14.0D, 4.0D, 64.0D);
        ICICLE_TICKS = b.comment("고드름을 던지고 나서 다시 던지기까지 쉬는 시간(20 = 1초)").defineInRange("icicleTicks", 4, 0, 1200);
        ICICLE_DAMAGE = b.comment("고드름 한 번의 피해. 뒤쪽으로 튄 조각은 절반입니다").defineInRange("icicleDamage", 6.0D, 0.0D, 10000.0D);
        FROST_DAMAGE = b.comment("서리 물결에 닿은 적이 받는 피해").defineInRange("frostDamage", 5.0D, 0.0D, 10000.0D);
        FROST_RADIUS = b.comment("서리 물결이 퍼지는 반지름(칸)").defineInRange("frostRadius", 6.0D, 1.0D, 24.0D);
        FROST_SLOW = b.comment("서리에 닿은 적이 느려지는 시간(초)").defineInRange("frostSlow", 3, 0, 60);
        HAND_COOLDOWN = b.comment("검은 얼음 손을 다시 쓰기까지 걸리는 시간(초)").defineInRange("handCooldown", 11, 1, 3600);
        HAND_DAMAGE = b.comment("검은 얼음 손에 붙잡힌 적이 받는 피해").defineInRange("handDamage", 14.0D, 0.0D, 10000.0D);
        HAND_COUNT = b.comment("한 번에 솟는 손의 수").defineInRange("handCount", 3, 1, 8);
        HAND_FREEZE = b.comment("붙잡힌 적이 얼어 있는 시간(초). 보스는 1초까지입니다").defineInRange("handFreeze", 2.5D, 0.0D, 60.0D);
        SNOW_COOLDOWN = b.comment("첫눈을 다시 쓰기까지 걸리는 시간(초)").defineInRange("snowCooldown", 18, 1, 3600);
        SNOW_DAMAGE = b.comment("빙판에서 넘어진 적이 받는 피해").defineInRange("snowDamage", 10.0D, 0.0D, 10000.0D);
        SNOW_RADIUS = b.comment("눈이 쌓이는 반지름(칸)").defineInRange("snowRadius", 3.5D, 1.0D, 8.0D);
        SNOW_ICE = b.comment("빙판이 남아 있는 시간(초)").defineInRange("snowIce", 6, 1, 60);
        BUD_COOLDOWN = b.comment("동백 겨울잠을 다시 쓰기까지 걸리는 시간(초)").defineInRange("budCooldown", 20, 1, 3600);
        BUD_HEAL = b.comment("동백 속에서 회복하는 양(최대 체력에 대한 비율)").defineInRange("budHeal", 0.4D, 0.0D, 1.0D);
        BUD_MEND = b.comment("꽃잎이 감싼 터렛이 회복하는 양(최대 체력에 대한 비율)").defineInRange("budMend", 0.3D, 0.0D, 1.0D);
        BUD_COUNT = b.comment("한 번에 고치는 터렛의 수").defineInRange("budCount", 3, 0, 16);
        BUD_DAMAGE = b.comment("꽃이 피어날 때 둘레의 적이 받는 피해").defineInRange("budDamage", 12.0D, 0.0D, 10000.0D);
        WINTER_COOLDOWN = b.comment("온 세상 겨울을 다시 쓰기까지 걸리는 시간(초)").defineInRange("winterCooldown", 50, 10, 3600);
        WINTER_SECONDS = b.comment("겨울이 이어지는 시간(초)").defineInRange("winterSeconds", 11, 3, 120);
        WINTER_RADIUS = b.comment("눈이 덮이는 반지름(칸)").defineInRange("winterRadius", 12.0D, 3.0D, 20.0D);
        WINTER_CHILL = b.comment("눈 위의 적이 추위로 1초마다 받는 피해").defineInRange("winterChill", 2.0D, 0.0D, 10000.0D);
        WINTER_FREEZE_AFTER = b.comment("눈 위에 이만큼 있으면 얼어붙습니다(초)").defineInRange("winterFreezeAfter", 5.0D, 0.5D, 60.0D);
        WINTER_DAMAGE = b.comment("얼어붙는 순간의 피해").defineInRange("winterDamage", 22.0D, 0.0D, 10000.0D);
        b.pop();
        SPEC = b.build();
    }

    private SeolyaConfig() {}
}
