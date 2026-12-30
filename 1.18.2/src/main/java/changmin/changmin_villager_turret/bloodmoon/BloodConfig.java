package changmin.changmin_villager_turret.bloodmoon;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

/** 적월의 숫자. 뜻은 src/main/parts/bloodmoon/정한값.md 에도 적혀 있습니다. */
public final class BloodConfig {

    public static final ForgeConfigSpec SPEC;

    public static final IntValue CHAIN_LEVEL;
    public static final IntValue GLIDE_LEVEL;
    public static final IntValue ECLIPSE_LEVEL;

    public static final DoubleValue RANGE;
    static final IntValue SLASH_TICKS;
    public static final DoubleValue SLASH_DAMAGE;
    static final IntValue MOON_HITS;
    public static final DoubleValue MOON_DAMAGE;
    public static final DoubleValue MOON_HEAL;
    static final DoubleValue MOON_RADIUS;
    static final IntValue WAVE_COOLDOWN;
    public static final DoubleValue WAVE_DAMAGE;
    static final DoubleValue WAVE_REACH;
    static final IntValue CHAIN_COOLDOWN;
    public static final DoubleValue CHAIN_DAMAGE;
    static final DoubleValue CHAIN_REACH;
    static final IntValue CHAIN_FOES;
    static final IntValue GLIDE_COOLDOWN;
    public static final DoubleValue GLIDE_DAMAGE;
    static final DoubleValue GLIDE_REACH;
    static final IntValue ECLIPSE_COOLDOWN;
    static final DoubleValue ECLIPSE_RADIUS;
    static final DoubleValue DRAIN_DAMAGE;
    static final DoubleValue DRAIN_HEAL;
    public static final DoubleValue SLAM_DAMAGE;
    static final IntValue ECLIPSE_SECONDS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("growth");
        CHAIN_LEVEL = b.comment("봉인 사슬을 배우는 레벨").defineInRange("chainLevel", 2, 1, 1000);
        GLIDE_LEVEL = b.comment("붉은 활공을 배우는 레벨").defineInRange("glideLevel", 3, 1, 1000);
        ECLIPSE_LEVEL = b.comment("궁극기 월식을 배우는 레벨").defineInRange("eclipseLevel", 5, 1, 1000);
        b.pop();
        b.push("skills");
        RANGE = b.comment("적을 알아보는 거리(칸)").defineInRange("range", 12.0D, 4.0D, 64.0D);
        SLASH_TICKS = b.comment("세 번 베고 나서 다시 베기까지 쉬는 시간(20 = 1초)").defineInRange("slashTicks", 8, 0, 1200);
        SLASH_DAMAGE = b.comment("마검 베기 한 번의 피해. 세 번째 내려찍기는 1.6배입니다").defineInRange("slashDamage", 5.0D, 0.0D, 10000.0D);
        MOON_HITS = b.comment("보름달이 되기까지 적을 맞혀야 하는 횟수. 한 번에 여럿을 맞혀도 1입니다").defineInRange("moonHits", 9, 1, 1000);
        MOON_DAMAGE = b.comment("보름달이 터질 때의 피해").defineInRange("moonDamage", 14.0D, 0.0D, 10000.0D);
        MOON_HEAL = b.comment("보름달이 터질 때 적월이 회복하는 양 (0.2 = 최대 체력의 20%)").defineInRange("moonHeal", 0.2D, 0.0D, 1.0D);
        MOON_RADIUS = b.comment("보름달이 터지는 반지름(칸)").defineInRange("moonRadius", 4.0D, 1.0D, 32.0D);
        WAVE_COOLDOWN = b.comment("초승달 검기를 다시 쓰기까지 걸리는 시간(초)").defineInRange("waveCooldown", 8, 1, 3600);
        WAVE_DAMAGE = b.comment("초승달 검기에 맞은 적마다 주는 피해").defineInRange("waveDamage", 10.0D, 0.0D, 10000.0D);
        WAVE_REACH = b.comment("초승달 검기가 나아가는 거리(칸)").defineInRange("waveReach", 10.0D, 3.0D, 32.0D);
        CHAIN_COOLDOWN = b.comment("봉인 사슬을 다시 쓰기까지 걸리는 시간(초)").defineInRange("chainCooldown", 11, 1, 3600);
        CHAIN_DAMAGE = b.comment("봉인 사슬에 묶인 적에게 주는 피해").defineInRange("chainDamage", 7.0D, 0.0D, 10000.0D);
        CHAIN_REACH = b.comment("봉인 사슬이 닿는 거리(칸)").defineInRange("chainReach", 9.0D, 3.0D, 32.0D);
        CHAIN_FOES = b.comment("한 번에 묶는 적의 수").defineInRange("chainFoes", 3, 1, 16);
        GLIDE_COOLDOWN = b.comment("붉은 활공을 다시 쓰기까지 걸리는 시간(초)").defineInRange("glideCooldown", 13, 1, 3600);
        GLIDE_DAMAGE = b.comment("붉은 활공으로 스친 적마다 주는 피해").defineInRange("glideDamage", 12.0D, 0.0D, 10000.0D);
        GLIDE_REACH = b.comment("붉은 활공으로 나아가는 거리(칸)").defineInRange("glideReach", 7.0D, 3.0D, 24.0D);
        ECLIPSE_COOLDOWN = b.comment("월식을 다시 쓰기까지 걸리는 시간(초)").defineInRange("eclipseCooldown", 50, 10, 3600);
        ECLIPSE_RADIUS = b.comment("월식이 힘을 빨아들이고 내리꽂는 반지름(칸)").defineInRange("eclipseRadius", 6.0D, 2.0D, 32.0D);
        DRAIN_DAMAGE = b.comment("월식이 힘을 빨아들이는 동안 다섯 번 주는 피해").defineInRange("drainDamage", 3.0D, 0.0D, 10000.0D);
        DRAIN_HEAL = b.comment("힘을 빨아들일 때 적 하나마다 회복하는 양 (0.01 = 최대 체력의 1%)").defineInRange("drainHeal", 0.01D, 0.0D, 1.0D);
        SLAM_DAMAGE = b.comment("월식 끝에 마검을 내리꽂는 피해").defineInRange("slamDamage", 26.0D, 0.0D, 10000.0D);
        ECLIPSE_SECONDS = b.comment("월식을 쓴 뒤 달이 두 배로 차는 시간(초)").defineInRange("eclipseSeconds", 12, 0, 3600);
        b.pop();
        SPEC = b.build();
    }

    private BloodConfig() {}
}
