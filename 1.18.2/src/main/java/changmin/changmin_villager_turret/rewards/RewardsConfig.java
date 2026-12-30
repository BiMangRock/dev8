package changmin.changmin_villager_turret.rewards;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** 보상 묶음의 숫자. serverconfig/changmin_villager_turret-rewards.toml 에서 바꿉니다. */
public final class RewardsConfig {

    public static final ForgeConfigSpec SPEC;

    /** 상자 한 등급의 내용. 값은 "이름 개수" 또는 "이름 개수 무게" */
    private record ChestValues(ForgeConfigSpec.ConfigValue<String> first, ForgeConfigSpec.ConfigValue<String> second,
                               ForgeConfigSpec.ConfigValue<List<? extends String>> third) {}

    private static final Map<ChestTier, ChestValues> CHESTS = new EnumMap<>(ChestTier.class);

    static final ForgeConfigSpec.DoubleValue HARVEST_MULTIPLIER;
    static final ForgeConfigSpec.IntValue MEDALS_PER_UPGRADE;
    static final ForgeConfigSpec.DoubleValue STREAK_BONUS;
    static final ForgeConfigSpec.DoubleValue STREAK_BONUS_MAX;
    static final ForgeConfigSpec.DoubleValue GOLDEN_WAVE_MULTIPLIER;

    static final ForgeConfigSpec.DoubleValue TREASURE_CHANCE;
    static final ForgeConfigSpec.IntValue TREASURE_COUNT;
    static final ForgeConfigSpec.IntValue TREASURE_SECONDS;
    static final ForgeConfigSpec.IntValue SACK_EMERALD_MIN;
    static final ForgeConfigSpec.IntValue SACK_EMERALD_MAX;
    static final ForgeConfigSpec.IntValue SACK_TOKENS;
    static final ForgeConfigSpec.DoubleValue SACK_MID_CHANCE;

    static final ForgeConfigSpec.IntValue STATUE_RADIUS;
    static final ForgeConfigSpec.DoubleValue APPLE_HEAL;
    static final ForgeConfigSpec.DoubleValue HEART_HEALTH;
    static final ForgeConfigSpec.IntValue GOLEM_SECONDS;
    static final ForgeConfigSpec.DoubleValue GOLEM_HEALTH;
    static final ForgeConfigSpec.DoubleValue GOLEM_DAMAGE;
    static final ForgeConfigSpec.DoubleValue BOSS_DAMAGE;
    static final ForgeConfigSpec.DoubleValue BOSS_HELMET_DROP;
    static final ForgeConfigSpec.DoubleValue SWORD_DAMAGE;
    static final ForgeConfigSpec.IntValue CREEPER_SECONDS;
    static final ForgeConfigSpec.DoubleValue CREEPER_RANGE;
    static final ForgeConfigSpec.DoubleValue CREEPER_DAMAGE;
    static final ForgeConfigSpec.DoubleValue HEAL_BONUS;
    static final ForgeConfigSpec.DoubleValue SHOP_BONUS;

    static final ForgeConfigSpec.IntValue THRONE_NUGGETS;
    static final ForgeConfigSpec.IntValue THRONE_EMERALDS;
    static final ForgeConfigSpec.IntValue THRONE_TOKENS;
    static final ForgeConfigSpec.ConfigValue<List<? extends String>> THRONE_TREASURES;

    static final ForgeConfigSpec.IntValue MINI_STATUE_LEVEL;
    static final ForgeConfigSpec.IntValue FLAG_SECOND;
    static final ForgeConfigSpec.IntValue FLAG_THIRD;
    static final ForgeConfigSpec.IntValue TRADE_EMERALDS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("보상 상자. \"이름 개수\" 또는 \"이름 개수 무게\". 무게가 클수록 자주 나옵니다.",
                "이름 앞에 minecraft: 가 없으면 이 모드의 물건입니다. statue는 조각상 8개, banner는 보상 배너 9종 가운데 하나입니다.").push("chest");
        chest(b, ChestTier.WOOD, "universal_token_low 2", "minecraft:emerald 8", "courage_medal 1 1");
        chest(b, ChestTier.IRON, "universal_token_low 4", "minecraft:emerald 24", "universal_token_mid 1 6", "statue 1 4", "banner 1 5");
        chest(b, ChestTier.GOLD, "universal_token_mid 2", "condensed_emerald 1",
                "carved_gold_block 4 4", "gold_coin_pile 1 4", "gold_lantern 2 4", "gold_guardian_statue 1 2", "statue 1 6", "hero_ticket_healer 1 2", "banner 1 9");
        chest(b, ChestTier.AMETHYST, "universal_token_high 1", "condensed_emerald 3",
                "carved_diamond_block 4 4", "diamond_cluster 1 4", "diamond_throne 1 2", "brilliant_diamond 1 2", "statue 1 8",
                "hero_ticket_healer 1 2", "hero_ticket_goddess 1 2", "revival_bell 1 3", "golden_bat_egg 1 1", "golden_queen_egg 1 1", "moth_witch_egg 1 1", "night_swallow_egg 1 1", "cloud_crane_egg 1 1", "dawn_mage_egg 1 1", "rock_kid_egg 1 1", "tide_anchor_egg 1 1", "blood_moon_egg 1 1", "prism_mage_egg 1 1", "seolya_egg 1 1", "genie_lamp 1 1", "banner 1 14");
        MEDALS_PER_UPGRADE = b.comment("상자를 한 단계 올리는 데 드는 용기 훈장").defineInRange("medalsPerUpgrade", 3, 1, 64);
        STREAK_BONUS = b.comment("이어서 깰 때마다 첫째, 둘째 칸의 개수가 늘어나는 비율 (0.1 = 10%)").defineInRange("streakBonus", 0.1D, 0.0D, 10.0D);
        STREAK_BONUS_MAX = b.comment("이어서 깬 보너스의 한도 (1.0 = 두 배까지)").defineInRange("streakBonusMax", 1.0D, 0.0D, 10.0D);
        GOLDEN_WAVE_MULTIPLIER = b.comment("황금 변이 웨이브를 깨면 첫째, 둘째 칸의 개수에 곱하는 값").defineInRange("goldenWaveMultiplier", 2.0D, 1.0D, 10.0D);
        b.pop();

        b.comment("자원 수확 주민").push("harvest");
        HARVEST_MULTIPLIER = b.comment("전투 중에 떨어뜨리는 자원의 양 (1.0 = 예전 그대로, 0.5 = 절반)").defineInRange("dropMultiplier", 0.5D, 0.0D, 10.0D);
        b.pop();

        b.comment("도망가는 보물 좀비와 보물 자루").push("treasure");
        TREASURE_CHANCE = b.comment("웨이브에 보물 좀비가 나올 확률").defineInRange("chance", 0.25D, 0.0D, 1.0D);
        TREASURE_COUNT = b.comment("한 번에 나오는 수").defineInRange("count", 1, 1, 10);
        TREASURE_SECONDS = b.comment("도망 다니다가 사라지기까지(초)").defineInRange("seconds", 40, 5, 600);
        SACK_EMERALD_MIN = b.comment("자루의 에메랄드 최소").defineInRange("sackEmeraldMin", 6, 0, 64);
        SACK_EMERALD_MAX = b.comment("자루의 에메랄드 최대").defineInRange("sackEmeraldMax", 12, 0, 64);
        SACK_TOKENS = b.comment("자루의 하급 만능 토큰").defineInRange("sackTokens", 2, 0, 64);
        SACK_MID_CHANCE = b.comment("자루에서 중급 만능 토큰이 하나 더 나올 확률").defineInRange("sackMidTokenChance", 0.15D, 0.0D, 1.0D);
        b.pop();

        b.comment("조각상 8개. 같은 조각상은 여러 개 세워도 하나만 효과가 있습니다.").push("statue");
        STATUE_RADIUS = b.comment("효과가 닿는 거리(블록)").defineInRange("radius", 32, 4, 128);
        APPLE_HEAL = b.comment("승리의 황금사과: 웨이브가 끝나면 회복하는 체력 (최대 체력 대비)").defineInRange("appleHeal", 0.25D, 0.0D, 1.0D);
        HEART_HEALTH = b.comment("다이아 심장: 버틴 터렛에 남는 체력 (최대 체력 대비)").defineInRange("heartHealth", 0.3D, 0.01D, 1.0D);
        GOLEM_SECONDS = b.comment("잠든 철골렘: 함께 싸우는 시간(초)").defineInRange("golemSeconds", 60, 5, 1200);
        GOLEM_HEALTH = b.comment("잠든 철골렘의 체력").defineInRange("golemHealth", 100.0D, 1.0D, 1000.0D);
        GOLEM_DAMAGE = b.comment("잠든 철골렘의 공격력").defineInRange("golemDamage", 10.0D, 0.0D, 1000.0D);
        BOSS_DAMAGE = b.comment("부서진 보스 투구: 보스에게 주는 피해가 늘어나는 비율").defineInRange("bossDamageBonus", 0.25D, 0.0D, 10.0D);
        BOSS_HELMET_DROP = b.comment("좀비 보스가 부서진 보스 투구를 떨어뜨릴 확률").defineInRange("bossHelmetDropChance", 0.2D, 0.0D, 1.0D);
        SWORD_DAMAGE = b.comment("전설의 검: 근처 터렛의 피해가 늘어나는 비율").defineInRange("turretDamageBonus", 0.15D, 0.0D, 10.0D);
        CREEPER_SECONDS = b.comment("크리퍼: 한 번 터진 뒤 다시 터지기까지(초)").defineInRange("creeperSeconds", 12, 1, 600);
        CREEPER_RANGE = b.comment("크리퍼: 적이 이 안에 오면 터뜨림(블록)").defineInRange("creeperRange", 4.0D, 1.0D, 16.0D);
        CREEPER_DAMAGE = b.comment("크리퍼: 터질 때 피해").defineInRange("creeperDamage", 6.0D, 0.0D, 1000.0D);
        HEAL_BONUS = b.comment("황금 천사상: 터렛이 받는 치유가 늘어나는 비율").defineInRange("healBonus", 0.3D, 0.0D, 10.0D);
        SHOP_BONUS = b.comment("주민 상인상: 희귀 장터가 열릴 확률에 더하는 값").defineInRange("rareShopBonus", 0.25D, 0.0D, 1.0D);
        TRADE_EMERALDS = b.comment("상인이 조각상 하나와 바꿔 주는 에메랄드").defineInRange("tradeEmeralds", 16, 1, 64);
        b.pop();

        b.comment("황금 왕좌. 황금 비는 마인크래프트의 하루에 한 번 내립니다.").push("throne");
        THRONE_NUGGETS = b.comment("금 조각").defineInRange("goldNuggets", 64, 0, 640);
        THRONE_EMERALDS = b.comment("에메랄드").defineInRange("emeralds", 16, 0, 640);
        THRONE_TOKENS = b.comment("하급 만능 토큰").defineInRange("lowTokens", 2, 0, 64);
        THRONE_TREASURES = b.comment("마지막에 내려오는 보물 하나 (\"이름 개수 무게\")").defineList("treasures", List.of(
                "carved_gold_block 4 4", "gold_coin_pile 1 4", "gold_lantern 2 4", "gold_guardian_statue 1 2",
                "carved_diamond_block 4 3", "diamond_cluster 1 3", "diamond_throne 1 1", "brilliant_diamond 1 1"), o -> o instanceof String);
        b.pop();

        b.comment("그 밖").push("etc");
        MINI_STATUE_LEVEL = b.comment("터렛이 이 레벨이 되면 미니 동상을 하나 줍니다. (자원 수확 주민은 마지막 5단계)").defineInRange("miniStatueLevel", 20, 2, 1000);
        FLAG_SECOND = b.comment("승리의 깃발이 2단계가 되는 횟수").defineInRange("secondFlagClears", 10, 2, 10000);
        FLAG_THIRD = b.comment("승리의 깃발이 3단계가 되는 횟수").defineInRange("thirdFlagClears", 30, 3, 10000);
        b.pop();

        SPEC = b.build();
    }

    private RewardsConfig() {}

    private static void chest(ForgeConfigSpec.Builder b, ChestTier tier, String first, String second, String... third) {
        b.push(tier.id());
        CHESTS.put(tier, new ChestValues(b.define("first", first), b.define("second", second),
                b.comment("열 때마다 이 가운데 하나가 셋째 칸에 나옵니다.").defineList("third", List.of(third), o -> o instanceof String)));
        b.pop();
    }

    static String first(ChestTier tier) { return CHESTS.get(tier).first().get(); }
    static String second(ChestTier tier) { return CHESTS.get(tier).second().get(); }
    static List<? extends String> third(ChestTier tier) { return CHESTS.get(tier).third().get(); }

    /** 화면 쪽에서 설정이 오기 전에 불러도 기본값을 돌려줍니다. */
    public static int medalsPerUpgrade() { return safe(MEDALS_PER_UPGRADE::get, 3); }
    public static int tradeEmeralds() { return safe(TRADE_EMERALDS::get, 16); }

    private static <T> T safe(Supplier<T> getter, T fallback) {
        try {
            return getter.get();
        } catch (IllegalStateException | NullPointerException e) {
            return fallback;
        }
    }
}
