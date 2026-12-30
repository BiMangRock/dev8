package changmin.changmin_villager_turret.queen;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

/** 황금 여왕의 숫자. 뜻은 src/main/parts/queen/정한값.md 에도 적혀 있습니다. */
public final class QueenConfig {

    public static final ForgeConfigSpec SPEC;

    // 자라는 레벨
    public static final IntValue MOUNT_LEVEL;
    public static final IntValue GUARD_LEVEL;
    public static final IntValue AWAKEN_LEVEL;

    // 금
    static final IntValue GOLD_1;
    static final IntValue GOLD_2;
    static final IntValue GOLD_3;
    public static final IntValue GOLD_PER_KILL;
    static final IntValue GOLD_SECONDS;
    static final DoubleValue GATHER_RANGE;

    // 기술
    public static final DoubleValue RANGE;
    public static final IntValue TOSS_TICKS;
    public static final DoubleValue TOSS_DAMAGE;
    static final IntValue BRIBE_COOLDOWN;
    public static final IntValue BRIBE_SECONDS;
    static final IntValue BRIBE_LIMIT;
    static final IntValue VAULT_COOLDOWN;
    public static final DoubleValue VAULT_DAMAGE;
    static final DoubleValue VAULT_DAMAGE_PER_GOLD;

    // 탈것, 근위대, 각성
    static final IntValue CHARGE_COOLDOWN;
    static final DoubleValue CHARGE_DAMAGE;
    public static final DoubleValue GUARD_DAMAGE;
    static final DoubleValue GUARD_HEALTH;
    static final IntValue GUARD_RETURN;
    static final DoubleValue RAIN_DAMAGE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("growth");
        MOUNT_LEVEL = b.comment("탈것(호박 마차와 사자 가마 가운데 하나)을 얻는 레벨").defineInRange("mountLevel", 5, 2, 1000);
        GUARD_LEVEL = b.comment("황금 근위대 둘이 오는 레벨").defineInRange("guardLevel", 10, 2, 1000);
        AWAKEN_LEVEL = b.comment("각성해서 날아다니는 레벨").defineInRange("awakenLevel", 15, 2, 1000);
        b.pop();
        b.push("gold");
        GOLD_1 = b.comment("넉넉한 모습이 되는 데 필요한 금").defineInRange("tier1", 6, 1, 1000);
        GOLD_2 = b.comment("부자 모습이 되는 데 필요한 금").defineInRange("tier2", 14, 2, 1000);
        GOLD_3 = b.comment("금이 가득한 모습이 되는 데 필요한 금").defineInRange("tier3", 24, 3, 1000);
        GOLD_PER_KILL = b.comment("여왕 가까이에서 쓰러진 적이 떨어뜨리는 금").defineInRange("perKill", 2, 0, 20);
        GOLD_SECONDS = b.comment("떨어진 금이 사라지기까지의 시간(초)").defineInRange("seconds", 40, 5, 600);
        GATHER_RANGE = b.comment("금을 주우러 갈 수 있는 거리(칸, 처음 놓인 자리에서)").defineInRange("gatherRange", 12.0D, 2.0D, 48.0D);
        b.pop();
        b.push("skills");
        RANGE = b.comment("적을 알아보는 거리(칸)").defineInRange("range", 14.0D, 4.0D, 64.0D);
        TOSS_TICKS = b.comment("금화를 다시 던지기까지 걸리는 시간(20 = 1초)").defineInRange("tossTicks", 50, 24, 1200);
        TOSS_DAMAGE = b.comment("금화 하나의 피해. 부자일수록 한 단계에 25%씩 세집니다").defineInRange("tossDamage", 3.0D, 0.0D, 1000.0D);
        BRIBE_COOLDOWN = b.comment("다시 매수하기까지 걸리는 시간(초)").defineInRange("bribeCooldown", 16, 3, 3600);
        BRIBE_SECONDS = b.comment("매수된 적이 여왕 편에서 싸우는 시간(초)").defineInRange("bribeSeconds", 9, 1, 3600);
        BRIBE_LIMIT = b.comment("한 여왕이 한꺼번에 매수할 수 있는 수").defineInRange("bribeLimit", 2, 1, 20);
        VAULT_COOLDOWN = b.comment("황금 금고를 다시 떨어뜨리기까지 걸리는 시간(초). 금도 2단계 이상 모여 있어야 합니다").defineInRange("vaultCooldown", 25, 5, 3600);
        VAULT_DAMAGE = b.comment("금고에 깔린 적이 받는 기본 피해").defineInRange("vaultDamage", 24.0D, 0.0D, 10000.0D);
        VAULT_DAMAGE_PER_GOLD = b.comment("쓴 금 하나마다 더해지는 피해").defineInRange("vaultDamagePerGold", 1.0D, 0.0D, 1000.0D);
        b.pop();
        b.push("court");
        CHARGE_COOLDOWN = b.comment("탈것이 다시 돌진하기까지 걸리는 시간(초)").defineInRange("chargeCooldown", 14, 3, 3600);
        CHARGE_DAMAGE = b.comment("돌진에 받힌 적이 받는 피해").defineInRange("chargeDamage", 10.0D, 0.0D, 1000.0D);
        GUARD_DAMAGE = b.comment("근위대의 도끼창 피해").defineInRange("guardDamage", 7.0D, 0.0D, 1000.0D);
        GUARD_HEALTH = b.comment("근위대의 체력").defineInRange("guardHealth", 50.0D, 1.0D, 1000.0D);
        GUARD_RETURN = b.comment("쓰러진 근위대가 돌아오기까지 걸리는 시간(초)").defineInRange("guardReturn", 25, 1, 3600);
        RAIN_DAMAGE = b.comment("날아다닐 때 떨어지는 금화의 피해(0.5초마다)").defineInRange("rainDamage", 1.5D, 0.0D, 1000.0D);
        b.pop();
        SPEC = b.build();
    }

    private QueenConfig() {}

    /** 그 단계가 되는 데 필요한 금 */
    static int goldFor(int tier) {
        return tier <= 0 ? 0 : tier == 1 ? GOLD_1.get() : tier == 2 ? Math.max(GOLD_1.get(), GOLD_2.get()) : Math.max(GOLD_2.get(), GOLD_3.get());
    }
}
