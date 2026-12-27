package changmin.changmin_villager_turret.dawn;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

/** 여명의 숫자. 뜻은 src/main/parts/dawn/정한값.md 에도 적혀 있습니다. */
public final class DawnConfig {

    public static final ForgeConfigSpec SPEC;

    public static final IntValue VEIL_LEVEL;
    public static final IntValue LEAP_LEVEL;
    public static final IntValue DAY_LEVEL;

    public static final DoubleValue RANGE;
    static final IntValue THROW_TICKS;
    public static final DoubleValue THROW_DAMAGE;
    public static final DoubleValue BURST_DAMAGE;
    static final DoubleValue BURST_RADIUS;
    static final IntValue DIAL_COOLDOWN;
    public static final DoubleValue DIAL_DAMAGE;
    static final IntValue DIAL_SLOW;
    static final IntValue VEIL_COOLDOWN;
    public static final DoubleValue VEIL_DAMAGE;
    static final IntValue LEAP_COOLDOWN;
    public static final DoubleValue LEAP_DAMAGE;
    static final IntValue DAY_COOLDOWN;
    public static final DoubleValue DAY_DAMAGE;
    static final DoubleValue DAY_RADIUS;
    static final DoubleValue NOON_SPEED;
    static final IntValue NOON_SECONDS;
    static final DoubleValue NOON_RADIUS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("growth");
        VEIL_LEVEL = b.comment("아침 장막을 배우는 레벨").defineInRange("veilLevel", 2, 1, 1000);
        LEAP_LEVEL = b.comment("해돋이 도약을 배우는 레벨").defineInRange("leapLevel", 3, 1, 1000);
        DAY_LEVEL = b.comment("궁극기 하루해를 배우는 레벨").defineInRange("dayLevel", 5, 1, 1000);
        b.pop();
        b.push("skills");
        RANGE = b.comment("적을 알아보고 햇살을 던지는 거리(칸)").defineInRange("range", 14.0D, 4.0D, 64.0D);
        THROW_TICKS = b.comment("세 번 던지고 나서 다시 던지기까지 쉬는 시간(20 = 1초)").defineInRange("throwTicks", 10, 0, 1200);
        THROW_DAMAGE = b.comment("작은 햇살 한 번의 피해").defineInRange("throwDamage", 5.0D, 0.0D, 10000.0D);
        BURST_DAMAGE = b.comment("세 번째에 던지는 큰 해가 터질 때의 피해").defineInRange("burstDamage", 9.0D, 0.0D, 10000.0D);
        BURST_RADIUS = b.comment("큰 해가 터지는 반지름(칸)").defineInRange("burstRadius", 2.6D, 0.5D, 16.0D);
        DIAL_COOLDOWN = b.comment("해시계를 다시 쓰기까지 걸리는 시간(초)").defineInRange("dialCooldown", 9, 1, 3600);
        DIAL_DAMAGE = b.comment("빛의 바늘에 닿은 적이 받는 피해").defineInRange("dialDamage", 9.0D, 0.0D, 10000.0D);
        DIAL_SLOW = b.comment("바늘에 닿은 적이 느려지는 시간(초)").defineInRange("dialSlow", 3, 0, 60);
        VEIL_COOLDOWN = b.comment("아침 장막을 다시 쓰기까지 걸리는 시간(초)").defineInRange("veilCooldown", 12, 1, 3600);
        VEIL_DAMAGE = b.comment("장막이 되돌려 보내는 빛 조각 하나의 피해").defineInRange("veilDamage", 10.0D, 0.0D, 10000.0D);
        LEAP_COOLDOWN = b.comment("해돋이 도약을 다시 쓰기까지 걸리는 시간(초)").defineInRange("leapCooldown", 14, 1, 3600);
        LEAP_DAMAGE = b.comment("해돋이 도약의 햇살에 맞은 적이 받는 피해").defineInRange("leapDamage", 13.0D, 0.0D, 10000.0D);
        DAY_COOLDOWN = b.comment("하루해를 다시 쓰기까지 걸리는 시간(초)").defineInRange("dayCooldown", 45, 10, 3600);
        DAY_DAMAGE = b.comment("저무는 해가 떨어져 터질 때의 피해").defineInRange("dayDamage", 36.0D, 0.0D, 10000.0D);
        DAY_RADIUS = b.comment("해가 터지는 반지름(칸)").defineInRange("dayRadius", 5.0D, 1.0D, 24.0D);
        NOON_SPEED = b.comment("한낮의 햇볕을 받은 터렛이 쏘는 빠르기 (1.5 = 1.5배). 화살, 삼지창, 번개, 플라즈마, 치유 터렛에게 듣습니다").defineInRange("noonSpeed", 1.5D, 1.0D, 10.0D);
        NOON_SECONDS = b.comment("한낮의 햇볕이 남는 시간(초)").defineInRange("noonSeconds", 7, 1, 120);
        NOON_RADIUS = b.comment("한낮의 햇볕이 닿는 반지름(칸)").defineInRange("noonRadius", 10.0D, 1.0D, 48.0D);
        b.pop();
        SPEC = b.build();
    }

    private DawnConfig() {}
}
