package changmin.changmin_villager_turret.mounts;

import net.minecraftforge.common.ForgeConfigSpec;

/** 탈것과 호위무사의 숫자. 뜻은 src/main/parts/mounts/정한값.md 에도 적혀 있습니다. */
public final class MountsConfig {

    public static final ForgeConfigSpec SPEC;

    // 탈것
    public static final ForgeConfigSpec.IntValue MOUNT_LEVEL;
    public static final ForgeConfigSpec.DoubleValue MOUNT_SPEED;
    public static final ForgeConfigSpec.DoubleValue RAM_DAMAGE;
    public static final ForgeConfigSpec.IntValue RAM_SECONDS;

    // 호위무사
    public static final ForgeConfigSpec.IntValue GUARD_LEVEL;
    public static final ForgeConfigSpec.DoubleValue GUARD_HEALTH;
    public static final ForgeConfigSpec.DoubleValue GUARD_DAMAGE;
    public static final ForgeConfigSpec.IntValue GUARD_RETURN_SECONDS;
    public static final ForgeConfigSpec.DoubleValue GUARD_BLOCK;
    public static final ForgeConfigSpec.IntValue GUARD_BLOCK_SECONDS;

    // 화염의 여신의 레벨
    public static final ForgeConfigSpec.IntValue GODDESS_XP;
    public static final ForgeConfigSpec.DoubleValue GODDESS_HEALTH;
    public static final ForgeConfigSpec.DoubleValue GODDESS_DAMAGE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("mount");
        MOUNT_LEVEL = b.comment("영웅이 탈것을 타기 시작하는 레벨").defineInRange("level", 5, 1, 100000);
        MOUNT_SPEED = b.comment("탔을 때의 이동 속도 배율. 1.45면 발이 땅에서 미끄러지지 않습니다").defineInRange("speed", 1.45D, 1.0D, 3.0D);
        RAM_DAMAGE = b.comment("들이받을 때의 피해").defineInRange("ramDamage", 10.0D, 0.0D, 1000.0D);
        RAM_SECONDS = b.comment("다시 들이받기까지 걸리는 시간(초)").defineInRange("ramSeconds", 8, 2, 3600);
        b.pop();
        b.push("guard");
        GUARD_LEVEL = b.comment("호위무사 둘이 오는 레벨").defineInRange("level", 10, 1, 100000);
        GUARD_HEALTH = b.comment("호위무사의 체력. 영웅이 그 뒤로 한 레벨 오를 때마다 3씩 늘어납니다").defineInRange("health", 50.0D, 1.0D, 10000.0D);
        GUARD_DAMAGE = b.comment("창과 대검의 피해. 방패를 든 쪽은 이 값의 0.6배입니다").defineInRange("damage", 7.0D, 0.0D, 1000.0D);
        GUARD_RETURN_SECONDS = b.comment("쓰러진 호위무사가 돌아오는 시간(초)").defineInRange("returnSeconds", 30, 1, 3600);
        GUARD_BLOCK = b.comment("막았을 때 줄어드는 피해의 비율 (0.5 = 절반)").defineInRange("block", 0.5D, 0.0D, 1.0D);
        GUARD_BLOCK_SECONDS = b.comment("다시 막기까지 걸리는 시간(초)").defineInRange("blockSeconds", 4, 1, 3600);
        b.pop();
        b.push("goddess_level");
        GODDESS_XP = b.comment("화염의 여신이 다음 레벨로 가는 데 필요한 경험치 = 레벨 x 이 값. 불덩이가 한 번 맞으면 1").defineInRange("xpPerLevel", 20, 1, 100000);
        GODDESS_HEALTH = b.comment("화염의 여신의 레벨마다 늘어나는 체력").defineInRange("healthPerLevel", 5.0D, 0.0D, 1000.0D);
        GODDESS_DAMAGE = b.comment("화염의 여신의 레벨마다 늘어나는 불덩이 피해").defineInRange("damagePerLevel", 0.25D, 0.0D, 100.0D);
        b.pop();
        SPEC = b.build();
    }

    private MountsConfig() {}
}
