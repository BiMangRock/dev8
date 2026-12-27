package changmin.changmin_villager_turret.potions;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.EnumMap;
import java.util.Map;

/** 터렛 강화 물약 설정. 서버가 정한 값이 접속한 사람에게도 맞춰집니다. 기본값은 모두 제안값입니다. */
public final class PotionsConfig {

    public static final ForgeConfigSpec SPEC;

    private static final Map<PotionKind, ForgeConfigSpec.IntValue> SECONDS = new EnumMap<>(PotionKind.class);
    public static final ForgeConfigSpec.DoubleValue POWER_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue RELOAD_SPEED;
    public static final ForgeConfigSpec.DoubleValue RANGE_REACH;
    public static final ForgeConfigSpec.DoubleValue DEFENSE_BLOCK;
    public static final ForgeConfigSpec.DoubleValue REGEN_HEAL;
    public static final ForgeConfigSpec.DoubleValue WISDOM_XP;
    public static final ForgeConfigSpec.IntValue PRICE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("seconds");
        for (PotionKind kind : PotionKind.values()) {
            SECONDS.put(kind, b.comment("효과가 이어지는 시간(초)").defineInRange(kind.id, kind == PotionKind.WISDOM ? 180 : 90, 1, 3600));
        }
        b.pop();
        b.push("effect");
        POWER_DAMAGE = b.comment("공격력 물약: 피해(치유 토템은 치유량)의 배수").defineInRange("powerDamage", 2.0D, 1.0D, 20.0D);
        RELOAD_SPEED = b.comment("재장전 물약: 쏘고 부르고 도발하는 속도의 배수").defineInRange("reloadSpeed", 1.85D, 1.0D, 10.0D);
        RANGE_REACH = b.comment("사거리 물약: 사거리의 배수").defineInRange("rangeReach", 1.5D, 1.0D, 4.0D);
        DEFENSE_BLOCK = b.comment("방어 물약: 막아 내는 피해의 비율").defineInRange("defenseBlock", 0.75D, 0.0D, 1.0D);
        REGEN_HEAL = b.comment("회복 물약: 심장이 한 번 뛸 때(1.15초) 채우는 최대 체력의 비율").defineInRange("regenHeal", 0.04D, 0.0D, 1.0D);
        WISDOM_XP = b.comment("경험치 물약: 얻는 경험치의 배수").defineInRange("wisdomXp", 2.0D, 1.0D, 20.0D);
        b.pop();
        b.push("shop");
        PRICE = b.comment("희귀 장터에서 파는 값 (에메랄드)").defineInRange("price", 24, 1, 64);
        b.pop();
        SPEC = b.build();
    }

    private PotionsConfig() {}

    public static int seconds(PotionKind kind) {
        return SECONDS.get(kind).get();
    }
}
