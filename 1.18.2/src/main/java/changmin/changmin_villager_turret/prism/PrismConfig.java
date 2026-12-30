package changmin.changmin_villager_turret.prism;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

/** 프리즘 마법사의 숫자. 뜻은 src/main/parts/prism/정한값.md 에도 적혀 있습니다. */
public final class PrismConfig {

    public static final ForgeConfigSpec SPEC;

    public static final IntValue SPLIT_LEVEL;
    public static final IntValue PRISMS_LEVEL;
    public static final IntValue FLASH_LEVEL;
    public static final IntValue ULTIMATE_LEVEL;

    public static final DoubleValue RANGE;
    static final IntValue BEAM_TICKS;
    public static final DoubleValue BEAM_DAMAGE;
    public static final DoubleValue RAYS_DAMAGE;
    static final IntValue SPLIT_COOLDOWN;
    public static final DoubleValue SPLIT_DAMAGE;
    static final DoubleValue BURN_SECONDS;
    static final DoubleValue BURN_DAMAGE;
    static final DoubleValue FREEZE_SECONDS;
    static final IntValue PRISMS_COOLDOWN;
    public static final IntValue PRISMS_SECONDS;
    static final DoubleValue BEND_SHARE;
    static final IntValue FLASH_COOLDOWN;
    static final DoubleValue FLASH_DAMAGE;
    static final DoubleValue FLASH_RADIUS;
    public static final DoubleValue DAZE_SECONDS;
    static final IntValue ULTIMATE_COOLDOWN;
    static final DoubleValue CAGE_BOUNCE_DAMAGE;
    public static final DoubleValue CAGE_BREAK_DAMAGE;
    static final DoubleValue CLONE_BEAM_DAMAGE;
    static final DoubleValue CLONE_BURST_DAMAGE;
    static final DoubleValue GAZE_BEAM_DAMAGE;
    static final DoubleValue GAZE_CRYSTAL_DAMAGE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("growth");
        SPLIT_LEVEL = b.comment("빛 나누기를 배우는 레벨").defineInRange("splitLevel", 2, 1, 1000);
        PRISMS_LEVEL = b.comment("떠다니는 프리즘을 배우는 레벨").defineInRange("prismsLevel", 3, 1, 1000);
        FLASH_LEVEL = b.comment("눈부신 섬광을 배우는 레벨").defineInRange("flashLevel", 4, 1, 1000);
        ULTIMATE_LEVEL = b.comment("궁극기를 배우는 레벨. 쓸 때마다 거울 감옥, 여섯 빛깔 분신, 하늘의 눈 차례로 바뀝니다").defineInRange("ultimateLevel", 5, 1, 1000);
        b.pop();
        b.push("skills");
        RANGE = b.comment("적을 알아보는 거리(칸)").defineInRange("range", 14.0D, 4.0D, 64.0D);
        BEAM_TICKS = b.comment("빛줄기를 쏘고 나서 다시 쏘기까지 쉬는 시간(20 = 1초)").defineInRange("beamTicks", 6, 0, 1200);
        BEAM_DAMAGE = b.comment("빛줄기 하나의 피해. 한 줄로 선 적을 모두 꿰뚫습니다").defineInRange("beamDamage", 9.0D, 0.0D, 10000.0D);
        RAYS_DAMAGE = b.comment("색 조각 여섯 개가 다 켜졌을 때 나가는 여섯 갈래 빛의 피해").defineInRange("raysDamage", 14.0D, 0.0D, 10000.0D);
        SPLIT_COOLDOWN = b.comment("빛 나누기를 다시 쓰기까지 걸리는 시간(초)").defineInRange("splitCooldown", 10, 1, 3600);
        SPLIT_DAMAGE = b.comment("나눈 빛 한 줄기의 피해").defineInRange("splitDamage", 10.0D, 0.0D, 10000.0D);
        BURN_SECONDS = b.comment("빨간빛에 맞은 적이 불타는 시간(초)").defineInRange("burnSeconds", 3.0D, 0.0D, 60.0D);
        BURN_DAMAGE = b.comment("불타는 동안 0.5초마다 주는 피해").defineInRange("burnDamage", 1.5D, 0.0D, 10000.0D);
        FREEZE_SECONDS = b.comment("파란빛에 맞은 적이 얼어 있는 시간(초). 보스는 느려지기만 합니다").defineInRange("freezeSeconds", 2.3D, 0.0D, 60.0D);
        PRISMS_COOLDOWN = b.comment("떠다니는 프리즘을 다시 쓰기까지 걸리는 시간(초)").defineInRange("prismsCooldown", 20, 1, 3600);
        PRISMS_SECONDS = b.comment("프리즘 셋이 떠 있는 시간(초)").defineInRange("prismsSeconds", 10, 1, 600);
        BEND_SHARE = b.comment("프리즘에서 꺾여 나간 빛 하나의 피해 (0.7 = 빛줄기의 70%)").defineInRange("bendShare", 0.7D, 0.0D, 100.0D);
        FLASH_COOLDOWN = b.comment("눈부신 섬광을 다시 쓰기까지 걸리는 시간(초)").defineInRange("flashCooldown", 14, 1, 3600);
        FLASH_DAMAGE = b.comment("눈부신 섬광의 피해").defineInRange("flashDamage", 6.0D, 0.0D, 10000.0D);
        FLASH_RADIUS = b.comment("눈부신 섬광이 닿는 반지름(칸)").defineInRange("flashRadius", 5.0D, 1.0D, 32.0D);
        DAZE_SECONDS = b.comment("눈이 부신 적이 헤매는 시간(초). 보스는 느려지기만 합니다").defineInRange("dazeSeconds", 3.5D, 0.0D, 60.0D);
        ULTIMATE_COOLDOWN = b.comment("궁극기를 다시 쓰기까지 걸리는 시간(초)").defineInRange("ultimateCooldown", 45, 10, 3600);
        CAGE_BOUNCE_DAMAGE = b.comment("거울 감옥: 튕기는 빛에 한 번 스칠 때의 피해").defineInRange("cageBounceDamage", 2.5D, 0.0D, 10000.0D);
        CAGE_BREAK_DAMAGE = b.comment("거울 감옥: 감옥이 깨지며 터질 때의 피해").defineInRange("cageBreakDamage", 22.0D, 0.0D, 10000.0D);
        CLONE_BEAM_DAMAGE = b.comment("여섯 빛깔 분신: 분신 하나가 쏜 빛의 피해").defineInRange("cloneBeamDamage", 5.0D, 0.0D, 10000.0D);
        CLONE_BURST_DAMAGE = b.comment("여섯 빛깔 분신: 하나로 합쳐지며 터질 때의 피해").defineInRange("cloneBurstDamage", 24.0D, 0.0D, 10000.0D);
        GAZE_BEAM_DAMAGE = b.comment("하늘의 눈: 땅을 훑는 빛의 피해").defineInRange("gazeBeamDamage", 14.0D, 0.0D, 10000.0D);
        GAZE_CRYSTAL_DAMAGE = b.comment("하늘의 눈: 솟은 수정이 터질 때의 피해").defineInRange("gazeCrystalDamage", 20.0D, 0.0D, 10000.0D);
        b.pop();
        SPEC = b.build();
    }

    private PrismConfig() {}
}
