package changmin.changmin_villager_turret.moth;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

/** 나방 마녀의 숫자. 뜻은 src/main/parts/moth/정한값.md 에도 적혀 있습니다. */
public final class MothConfig {

    public static final ForgeConfigSpec SPEC;

    public static final IntValue POWDER_LEVEL;
    public static final IntValue COCOON_LEVEL;
    public static final IntValue CHAIN_LEVEL;
    public static final IntValue MOON_LEVEL;

    public static final DoubleValue RANGE;
    public static final IntValue MOTH_TICKS;
    public static final DoubleValue MOTH_DAMAGE;
    static final DoubleValue BIG_MOTH_DAMAGE;
    static final IntValue LANTERN_COOLDOWN;
    public static final DoubleValue LANTERN_DAMAGE;
    static final DoubleValue LANTERN_RANGE;
    static final IntValue LANTERN_LIMIT;
    static final IntValue POWDER_COOLDOWN;
    public static final DoubleValue POWDER_SECONDS;
    static final IntValue COCOON_COOLDOWN;
    static final IntValue COCOON_SECONDS;
    public static final DoubleValue COCOON_HEALTH;
    static final DoubleValue COCOON_DAMAGE;
    static final IntValue CHAIN_COOLDOWN;
    static final DoubleValue CHAIN_SECONDS;
    static final DoubleValue CHAIN_RANGE;
    static final DoubleValue CHAIN_DAMAGE;
    public static final DoubleValue CHAIN_ECHO_DAMAGE;
    static final DoubleValue CHAIN_PULL_DAMAGE;
    static final IntValue MOON_COOLDOWN;
    static final DoubleValue MOON_SWARM_DAMAGE;
    public static final DoubleValue MOON_BEAM_DAMAGE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("growth");
        POWDER_LEVEL = b.comment("잠가루를 배우는 레벨").defineInRange("powderLevel", 2, 1, 1000);
        COCOON_LEVEL = b.comment("고치 보호막을 배우는 레벨").defineInRange("cocoonLevel", 3, 1, 1000);
        CHAIN_LEVEL = b.comment("달실 사슬을 배우는 레벨").defineInRange("chainLevel", 4, 1, 1000);
        MOON_LEVEL = b.comment("궁극기 보름달을 배우는 레벨").defineInRange("moonLevel", 5, 1, 1000);
        b.pop();
        b.push("skills");
        RANGE = b.comment("적을 알아보는 거리(칸)").defineInRange("range", 14.0D, 4.0D, 64.0D);
        MOTH_TICKS = b.comment("빛나방을 다시 날리기까지 걸리는 시간(20 = 1초)").defineInRange("mothTicks", 60, 48, 1200);
        MOTH_DAMAGE = b.comment("작은 빛나방 하나의 피해").defineInRange("mothDamage", 3.0D, 0.0D, 1000.0D);
        BIG_MOTH_DAMAGE = b.comment("꿰뚫고 지나가는 큰 빛나방의 피해. 작은 빛나방의 몇 배인지").defineInRange("bigMothTimes", 2.0D, 0.0D, 100.0D);
        LANTERN_COOLDOWN = b.comment("달빛 등불을 다시 세우기까지 걸리는 시간(초)").defineInRange("lanternCooldown", 18, 6, 3600);
        LANTERN_DAMAGE = b.comment("등불이 터질 때의 피해").defineInRange("lanternDamage", 14.0D, 0.0D, 10000.0D);
        LANTERN_RANGE = b.comment("등불이 적을 꾀어내는 거리(칸)").defineInRange("lanternRange", 7.0D, 1.0D, 32.0D);
        LANTERN_LIMIT = b.comment("등불 하나가 한꺼번에 꾀어내는 수").defineInRange("lanternLimit", 8, 1, 100);
        POWDER_COOLDOWN = b.comment("잠가루를 다시 뿌리기까지 걸리는 시간(초)").defineInRange("powderCooldown", 16, 4, 3600);
        POWDER_SECONDS = b.comment("잠드는 시간(초). 보스는 잠들지 않고 느려집니다").defineInRange("powderSeconds", 4.0D, 0.0D, 600.0D);
        COCOON_COOLDOWN = b.comment("고치를 다시 씌우기까지 걸리는 시간(초)").defineInRange("cocoonCooldown", 20, 4, 3600);
        COCOON_SECONDS = b.comment("고치가 남아 있는 시간(초)").defineInRange("cocoonSeconds", 5, 1, 600);
        COCOON_HEALTH = b.comment("고치가 대신 막아 주는 피해").defineInRange("cocoonHealth", 40.0D, 1.0D, 10000.0D);
        COCOON_DAMAGE = b.comment("고치가 터질 때 둘레의 적이 받는 피해").defineInRange("cocoonDamage", 8.0D, 0.0D, 10000.0D);
        CHAIN_COOLDOWN = b.comment("달실 사슬을 다시 던지기까지 걸리는 시간(초)").defineInRange("chainCooldown", 14, 6, 3600);
        CHAIN_SECONDS = b.comment("사슬이 적을 묶어 두는 시간(초). 보스는 묶이지 않고 느려집니다").defineInRange("chainSeconds", 5.0D, 1.0D, 600.0D);
        CHAIN_RANGE = b.comment("사슬이 닿는 거리(칸)").defineInRange("chainRange", 10.0D, 2.0D, 32.0D);
        CHAIN_DAMAGE = b.comment("사슬이 처음 감길 때의 피해").defineInRange("chainDamage", 6.0D, 0.0D, 10000.0D);
        CHAIN_ECHO_DAMAGE = b.comment("묶인 적이 나방에 맞을 때마다 더 꽂히는 사슬의 피해").defineInRange("chainEchoDamage", 4.0D, 0.0D, 10000.0D);
        CHAIN_PULL_DAMAGE = b.comment("마지막에 잡아당길 때 꽂힌 사슬 하나마다의 피해").defineInRange("chainPullDamage", 2.0D, 0.0D, 10000.0D);
        MOON_COOLDOWN = b.comment("보름달을 다시 부르기까지 걸리는 시간(초)").defineInRange("moonCooldown", 40, 8, 3600);
        MOON_SWARM_DAMAGE = b.comment("쏟아지는 나방 떼의 피해(0.25초마다 여섯 번)").defineInRange("moonSwarmDamage", 2.0D, 0.0D, 1000.0D);
        MOON_BEAM_DAMAGE = b.comment("달빛 기둥의 피해. 가장자리에서는 60%까지 줄어듭니다").defineInRange("moonBeamDamage", 32.0D, 0.0D, 10000.0D);
        b.pop();
        SPEC = b.build();
    }

    private MothConfig() {}
}
