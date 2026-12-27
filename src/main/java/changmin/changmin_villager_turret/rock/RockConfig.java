package changmin.changmin_villager_turret.rock;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

/** 바우의 숫자. 뜻은 src/main/parts/rock/정한값.md 에도 적혀 있습니다. */
public final class RockConfig {

    public static final ForgeConfigSpec SPEC;

    public static final IntValue CAIRN_LEVEL;
    public static final IntValue BOULDER_LEVEL;
    public static final IntValue RIDGE_LEVEL;

    public static final DoubleValue RANGE;
    public static final DoubleValue STONE_DAMAGE;
    static final IntValue STONE_TICKS;
    static final IntValue SLAM_COOLDOWN;
    public static final DoubleValue SLAM_DAMAGE;
    static final IntValue CAIRN_COOLDOWN;
    public static final DoubleValue CAIRN_DAMAGE;
    static final IntValue CAIRN_SECONDS;
    static final IntValue CAIRN_LIMIT;
    static final IntValue BOULDER_COOLDOWN;
    public static final DoubleValue BOULDER_DAMAGE;
    static final DoubleValue BOULDER_REACH;
    static final IntValue RIDGE_COOLDOWN;
    public static final DoubleValue RIDGE_DAMAGE;
    static final IntValue RIDGE_SECONDS;
    static final DoubleValue SURF_SPEED;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("growth");
        CAIRN_LEVEL = b.comment("돌탑 세우기를 배우는 레벨").defineInRange("cairnLevel", 2, 1, 1000);
        BOULDER_LEVEL = b.comment("구르는 바위를 배우는 레벨").defineInRange("boulderLevel", 3, 1, 1000);
        RIDGE_LEVEL = b.comment("궁극기 산줄기를 배우는 레벨").defineInRange("ridgeLevel", 5, 1, 1000);
        b.pop();
        b.push("skills");
        RANGE = b.comment("돌을 던지는 거리(칸)").defineInRange("range", 11.0D, 4.0D, 64.0D);
        STONE_DAMAGE = b.comment("돌팔매로 던진 돌 하나의 피해. 마지막 큰 돌은 1.8배입니다").defineInRange("stoneDamage", 3.0D, 0.0D, 10000.0D);
        STONE_TICKS = b.comment("돌 다섯을 던지고 나서 다시 던지기까지 쉬는 시간(20 = 1초)").defineInRange("stoneTicks", 8, 0, 1200);
        SLAM_COOLDOWN = b.comment("땅 튕기기를 다시 쓰기까지 걸리는 시간(초)").defineInRange("slamCooldown", 8, 1, 3600);
        SLAM_DAMAGE = b.comment("땅 튕기기의 피해").defineInRange("slamDamage", 9.0D, 0.0D, 10000.0D);
        CAIRN_COOLDOWN = b.comment("돌탑 세우기를 다시 쓰기까지 걸리는 시간(초)").defineInRange("cairnCooldown", 11, 1, 3600);
        CAIRN_DAMAGE = b.comment("돌탑이 터질 때 둘레의 적에게 주는 피해").defineInRange("cairnDamage", 16.0D, 0.0D, 10000.0D);
        CAIRN_SECONDS = b.comment("아무도 부딪히지 않은 돌탑이 서 있는 시간(초)").defineInRange("cairnSeconds", 14, 2, 600);
        CAIRN_LIMIT = b.comment("한꺼번에 세워 둘 수 있는 돌탑의 수").defineInRange("cairnLimit", 2, 1, 16);
        BOULDER_COOLDOWN = b.comment("구르는 바위를 다시 쓰기까지 걸리는 시간(초)").defineInRange("boulderCooldown", 12, 1, 3600);
        BOULDER_DAMAGE = b.comment("구르는 바위가 치고 간 적마다 주는 피해").defineInRange("boulderDamage", 14.0D, 0.0D, 10000.0D);
        BOULDER_REACH = b.comment("바위가 굴러가는 거리(칸)").defineInRange("boulderReach", 12.0D, 3.0D, 25.0D);
        RIDGE_COOLDOWN = b.comment("산줄기를 다시 쓰기까지 걸리는 시간(초)").defineInRange("ridgeCooldown", 45, 10, 3600);
        RIDGE_DAMAGE = b.comment("산이 솟을 때 그 자리의 적에게 주는 피해").defineInRange("ridgeDamage", 14.0D, 0.0D, 10000.0D);
        RIDGE_SECONDS = b.comment("산이 길을 막고 서 있는 시간(초)").defineInRange("ridgeSeconds", 7, 2, 60);
        SURF_SPEED = b.comment("돌 물결을 타고 움직이는 빠르기(초당 칸)").defineInRange("surfSpeed", 9.0D, 1.0D, 20.0D);
        b.pop();
        SPEC = b.build();
    }

    private RockConfig() {}
}
