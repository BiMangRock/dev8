package changmin.changmin_villager_turret.tide;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

/** 너울의 숫자. 뜻은 src/main/parts/tide/정한값.md 에도 적혀 있습니다. */
public final class TideConfig {

    public static final ForgeConfigSpec SPEC;

    public static final IntValue CALL_LEVEL;
    public static final IntValue LEAP_LEVEL;
    public static final IntValue SOUL_LEVEL;
    public static final IntValue WAVE_LEVEL;

    public static final DoubleValue RANGE;
    static final IntValue ANCHOR_TICKS;
    public static final DoubleValue ANCHOR_DAMAGE;
    static final IntValue STOMP_COOLDOWN;
    public static final DoubleValue ARM_DAMAGE;
    static final IntValue ARM_TICKS;
    static final IntValue ARM_SECONDS;
    public static final IntValue ARM_COUNT;
    static final IntValue CALL_COOLDOWN;
    public static final DoubleValue CALL_DAMAGE;
    static final DoubleValue CALL_HEAL;
    static final IntValue LEAP_COOLDOWN;
    public static final DoubleValue LEAP_DAMAGE;
    static final DoubleValue LEAP_REACH;
    static final IntValue SOUL_COOLDOWN;
    public static final DoubleValue SOUL_DAMAGE;
    static final DoubleValue SOUL_REACH;
    static final IntValue SOUL_SECONDS;
    static final DoubleValue SOUL_SHARE;
    static final IntValue WAVE_COOLDOWN;
    public static final DoubleValue WAVE_DAMAGE;
    static final DoubleValue WAVE_RADIUS;
    static final IntValue WAVE_ARMS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("growth");
        CALL_LEVEL = b.comment("촉수 내리치기를 배우는 레벨").defineInRange("callLevel", 2, 1, 1000);
        LEAP_LEVEL = b.comment("덮치는 닻을 배우는 레벨").defineInRange("leapLevel", 3, 1, 1000);
        SOUL_LEVEL = b.comment("영혼 낚기를 배우는 레벨").defineInRange("soulLevel", 4, 1, 1000);
        WAVE_LEVEL = b.comment("궁극기 큰 해일을 배우는 레벨").defineInRange("waveLevel", 5, 1, 1000);
        b.pop();
        b.push("skills");
        RANGE = b.comment("적을 알아보는 거리(칸)").defineInRange("range", 12.0D, 4.0D, 64.0D);
        ANCHOR_TICKS = b.comment("닻을 휘두르고 나서 다시 휘두르기까지 쉬는 시간(20 = 1초)").defineInRange("anchorTicks", 8, 0, 1200);
        ANCHOR_DAMAGE = b.comment("닻으로 휩쓸 때의 피해. 이어서 내리찍을 때는 1.6배입니다").defineInRange("anchorDamage", 6.0D, 0.0D, 10000.0D);
        STOMP_COOLDOWN = b.comment("땅을 찍어 촉수를 다시 세우기까지 걸리는 시간(초)").defineInRange("stompCooldown", 7, 1, 3600);
        ARM_DAMAGE = b.comment("촉수가 한 번 내리칠 때의 피해").defineInRange("armDamage", 5.0D, 0.0D, 10000.0D);
        ARM_TICKS = b.comment("촉수가 내리치고 나서 다시 내리치기까지 걸리는 시간(20 = 1초)").defineInRange("armTicks", 44, 36, 1200);
        ARM_SECONDS = b.comment("촉수가 서 있는 시간(초)").defineInRange("armSeconds", 12, 2, 600);
        ARM_COUNT = b.comment("한꺼번에 세워 두는 촉수의 수. 해일이 세운 촉수는 따로 셉니다").defineInRange("armCount", 3, 1, 12);
        CALL_COOLDOWN = b.comment("촉수 내리치기를 다시 쓰기까지 걸리는 시간(초)").defineInRange("callCooldown", 8, 1, 3600);
        CALL_DAMAGE = b.comment("촉수 내리치기의 피해").defineInRange("callDamage", 13.0D, 0.0D, 10000.0D);
        CALL_HEAL = b.comment("촉수 내리치기로 맞힌 적마다 회복하는 양 (0.06 = 최대 체력의 6%)").defineInRange("callHeal", 0.06D, 0.0D, 1.0D);
        LEAP_COOLDOWN = b.comment("덮치는 닻을 다시 쓰기까지 걸리는 시간(초)").defineInRange("leapCooldown", 10, 1, 3600);
        LEAP_DAMAGE = b.comment("덮치는 닻의 피해").defineInRange("leapDamage", 12.0D, 0.0D, 10000.0D);
        LEAP_REACH = b.comment("덮치는 닻으로 뛰어드는 거리(칸)").defineInRange("leapReach", 7.0D, 3.0D, 24.0D);
        SOUL_COOLDOWN = b.comment("영혼 낚기를 다시 쓰기까지 걸리는 시간(초)").defineInRange("soulCooldown", 16, 1, 3600);
        SOUL_DAMAGE = b.comment("영혼을 끌어낼 때의 피해").defineInRange("soulDamage", 8.0D, 0.0D, 10000.0D);
        SOUL_REACH = b.comment("영혼을 낚을 수 있는 거리(칸)").defineInRange("soulReach", 10.0D, 4.0D, 32.0D);
        SOUL_SECONDS = b.comment("영혼이 나와 있는 시간(초)").defineInRange("soulSeconds", 6, 1, 60);
        SOUL_SHARE = b.comment("영혼이 맞을 때 몸이 함께 받는 피해 (0.8 = 80%)").defineInRange("soulShare", 0.8D, 0.0D, 10.0D);
        WAVE_COOLDOWN = b.comment("큰 해일을 다시 쓰기까지 걸리는 시간(초)").defineInRange("waveCooldown", 45, 10, 3600);
        WAVE_DAMAGE = b.comment("큰 해일의 피해").defineInRange("waveDamage", 18.0D, 0.0D, 10000.0D);
        WAVE_RADIUS = b.comment("큰 해일이 닿는 반지름(칸)").defineInRange("waveRadius", 6.6D, 2.0D, 24.0D);
        WAVE_ARMS = b.comment("해일에 맞은 적 옆에 솟는 촉수의 최대 수").defineInRange("waveArms", 5, 0, 12);
        b.pop();
        SPEC = b.build();
    }

    private TideConfig() {}
}
