package changmin.changmin_villager_turret.crane;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

/** 구름학의 숫자. 뜻은 src/main/parts/crane/정한값.md 에도 적혀 있습니다. */
public final class CraneConfig {

    public static final ForgeConfigSpec SPEC;

    public static final IntValue RIPOSTE_LEVEL;
    public static final IntValue FALL_LEVEL;
    public static final IntValue EVADE_LEVEL;
    public static final IntValue VITAL_LEVEL;

    public static final DoubleValue RANGE;
    public static final IntValue THRUST_TICKS;
    public static final DoubleValue THRUST_DAMAGE;
    public static final DoubleValue FEATHER_DAMAGE;
    static final IntValue DASH_COOLDOWN;
    public static final DoubleValue DASH_DAMAGE;
    static final DoubleValue DASH_REACH;
    static final IntValue RIPOSTE_COOLDOWN;
    public static final DoubleValue RIPOSTE_DAMAGE;
    static final DoubleValue RIPOSTE_STUN;
    static final IntValue FALL_COOLDOWN;
    public static final DoubleValue FALL_DAMAGE;
    public static final IntValue EVADE_COOLDOWN;
    static final IntValue VITAL_COOLDOWN;
    public static final DoubleValue VITAL_DAMAGE;
    static final DoubleValue BLOOM_HEAL;
    static final IntValue BLOOM_SECONDS;
    static final DoubleValue BLOOM_RADIUS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("growth");
        RIPOSTE_LEVEL = b.comment("맞받아 찌르기를 배우는 레벨").defineInRange("riposteLevel", 2, 1, 1000);
        FALL_LEVEL = b.comment("학 내림을 배우는 레벨").defineInRange("fallLevel", 3, 1, 1000);
        EVADE_LEVEL = b.comment("구름 오르기(회피)를 배우는 레벨").defineInRange("evadeLevel", 4, 1, 1000);
        VITAL_LEVEL = b.comment("궁극기 네 방향 약점을 배우는 레벨").defineInRange("vitalLevel", 5, 1, 1000);
        b.pop();
        b.push("skills");
        RANGE = b.comment("적을 알아보는 거리(칸)").defineInRange("range", 12.0D, 4.0D, 64.0D);
        THRUST_TICKS = b.comment("세 번 찌르고 나서 다시 찌르기까지 쉬는 시간(20 = 1초)").defineInRange("thrustTicks", 10, 0, 1200);
        THRUST_DAMAGE = b.comment("부리 찌르기 한 번의 피해. 세 번째는 1.5배입니다").defineInRange("thrustDamage", 5.0D, 0.0D, 10000.0D);
        FEATHER_DAMAGE = b.comment("깃털 셋이 모여 터질 때의 피해").defineInRange("featherDamage", 9.0D, 0.0D, 10000.0D);
        DASH_COOLDOWN = b.comment("구름 딛기를 다시 쓰기까지 걸리는 시간(초). 깃털 셋이 터지면 바로 돌아옵니다").defineInRange("dashCooldown", 8, 1, 3600);
        DASH_DAMAGE = b.comment("구름 딛기로 꿰뚫은 적마다 주는 피해").defineInRange("dashDamage", 10.0D, 0.0D, 10000.0D);
        DASH_REACH = b.comment("구름 딛기로 나아가는 거리(칸)").defineInRange("dashReach", 7.0D, 3.0D, 24.0D);
        RIPOSTE_COOLDOWN = b.comment("맞받아 찌르기를 다시 쓰기까지 걸리는 시간(초)").defineInRange("riposteCooldown", 9, 1, 3600);
        RIPOSTE_DAMAGE = b.comment("맞받아 찌르기의 피해").defineInRange("riposteDamage", 12.0D, 0.0D, 10000.0D);
        RIPOSTE_STUN = b.comment("맞받아 찔린 적이 기절하는 시간(초). 보스는 느려지기만 합니다").defineInRange("riposteStun", 1.5D, 0.0D, 60.0D);
        FALL_COOLDOWN = b.comment("학 내림을 다시 쓰기까지 걸리는 시간(초)").defineInRange("fallCooldown", 14, 1, 3600);
        FALL_DAMAGE = b.comment("학 내림의 피해. 꽂혀 있던 깃털은 하나마다 깃털 피해의 절반을 더 줍니다").defineInRange("fallDamage", 14.0D, 0.0D, 10000.0D);
        EVADE_COOLDOWN = b.comment("구름 오르기를 다시 쓰기까지 걸리는 시간(초)").defineInRange("evadeCooldown", 12, 1, 3600);
        VITAL_COOLDOWN = b.comment("네 방향 약점을 다시 쓰기까지 걸리는 시간(초)").defineInRange("vitalCooldown", 45, 10, 3600);
        VITAL_DAMAGE = b.comment("약점 하나를 찌를 때의 피해").defineInRange("vitalDamage", 14.0D, 0.0D, 10000.0D);
        BLOOM_HEAL = b.comment("꽃이 피어 있는 동안 회복하는 양 (0.4 = 최대 체력의 40%)").defineInRange("bloomHeal", 0.4D, 0.0D, 10.0D);
        BLOOM_SECONDS = b.comment("꽃이 피어 있는 시간(초)").defineInRange("bloomSeconds", 5, 1, 60);
        BLOOM_RADIUS = b.comment("꽃이 회복해 주는 반지름(칸)").defineInRange("bloomRadius", 7.0D, 1.0D, 32.0D);
        b.pop();
        SPEC = b.build();
    }

    private CraneConfig() {}
}
