package changmin.changmin_villager_turret.swallow;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

/** 밤제비의 숫자. 뜻은 src/main/parts/swallow/정한값.md 에도 적혀 있습니다. */
public final class SwallowConfig {

    public static final ForgeConfigSpec SPEC;

    public static final IntValue FLIP_LEVEL;
    public static final IntValue SPIN_LEVEL;
    public static final IntValue HUNT_LEVEL;

    public static final DoubleValue RANGE;
    public static final IntValue KNIFE_TICKS;
    public static final DoubleValue KNIFE_DAMAGE;
    static final IntValue DASH_COOLDOWN;
    public static final DoubleValue DASH_DAMAGE;
    static final DoubleValue DASH_REACH;
    static final IntValue FLIP_COOLDOWN;
    public static final DoubleValue FLIP_DAMAGE;
    static final IntValue SPIN_COOLDOWN;
    public static final DoubleValue SPIN_DAMAGE;
    static final IntValue HUNT_COOLDOWN;
    public static final DoubleValue HUNT_CUT_DAMAGE;
    public static final DoubleValue HUNT_BURST_DAMAGE;
    static final IntValue HUNT_CUTS;
    static final IntValue HUNT_MAX_CUTS;
    static final IntValue HUNT_MARKS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("growth");
        FLIP_LEVEL = b.comment("공중제비를 배우는 레벨").defineInRange("flipLevel", 2, 1, 1000);
        SPIN_LEVEL = b.comment("꼬리 베기를 배우는 레벨").defineInRange("spinLevel", 3, 1, 1000);
        HUNT_LEVEL = b.comment("궁극기 밤사냥을 배우는 레벨").defineInRange("huntLevel", 5, 1, 1000);
        b.pop();
        b.push("skills");
        RANGE = b.comment("적을 알아보는 거리(칸)").defineInRange("range", 12.0D, 4.0D, 64.0D);
        KNIFE_TICKS = b.comment("깃털 단검을 다시 던지기까지 걸리는 시간(20 = 1초)").defineInRange("knifeTicks", 48, 34, 1200);
        KNIFE_DAMAGE = b.comment("깃털 단검 하나의 피해").defineInRange("knifeDamage", 4.0D, 0.0D, 1000.0D);
        DASH_COOLDOWN = b.comment("제비 걸음을 다시 쓰기까지 걸리는 시간(초). 밤제비가 직접 적을 처치하면 바로 돌아옵니다").defineInRange("dashCooldown", 8, 1, 3600);
        DASH_DAMAGE = b.comment("제비 걸음의 피해").defineInRange("dashDamage", 14.0D, 0.0D, 10000.0D);
        DASH_REACH = b.comment("제비 걸음이 닿는 거리(칸)").defineInRange("dashReach", 9.0D, 2.0D, 32.0D);
        FLIP_COOLDOWN = b.comment("공중제비를 다시 쓰기까지 걸리는 시간(초)").defineInRange("flipCooldown", 7, 1, 3600);
        FLIP_DAMAGE = b.comment("공중제비 발차기의 피해").defineInRange("flipDamage", 8.0D, 0.0D, 10000.0D);
        SPIN_COOLDOWN = b.comment("꼬리 베기를 다시 쓰기까지 걸리는 시간(초)").defineInRange("spinCooldown", 9, 1, 3600);
        SPIN_DAMAGE = b.comment("꼬리 베기의 피해(두 번 벱니다)").defineInRange("spinDamage", 7.0D, 0.0D, 10000.0D);
        HUNT_COOLDOWN = b.comment("밤사냥을 다시 쓰기까지 걸리는 시간(초)").defineInRange("huntCooldown", 45, 10, 3600);
        HUNT_CUT_DAMAGE = b.comment("밤사냥에서 한 번 벨 때의 피해").defineInRange("huntCutDamage", 12.0D, 0.0D, 10000.0D);
        HUNT_BURST_DAMAGE = b.comment("베인 자리가 한꺼번에 터질 때의 피해").defineInRange("huntBurstDamage", 16.0D, 0.0D, 10000.0D);
        HUNT_CUTS = b.comment("밤사냥에서 베는 횟수. 베는 동안 적을 처치할 때마다 한 번씩 늘어납니다").defineInRange("huntCuts", 6, 1, 100);
        HUNT_MAX_CUTS = b.comment("밤사냥에서 베는 횟수의 한도").defineInRange("huntMaxCuts", 12, 1, 100);
        HUNT_MARKS = b.comment("한꺼번에 표식을 새기는 적의 수").defineInRange("huntMarks", 8, 1, 50);
        b.pop();
        SPEC = b.build();
    }

    private SwallowConfig() {}
}
