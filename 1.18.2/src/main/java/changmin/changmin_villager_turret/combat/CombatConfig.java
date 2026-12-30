package changmin.changmin_villager_turret.combat;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * 전투 묶음의 설정. 계획서에서 [제안]이나 [미정]이던 숫자는 모두 여기 있습니다.
 * 어떤 값을 왜 정했는지는 src/main/parts/combat/정한값.md 에 적어 둡니다.
 */
public final class CombatConfig {

    public static final ForgeConfigSpec SPEC;

    // ── 강화 투사체 ──
    public static final ForgeConfigSpec.IntValue SHOTS_PER_FIELD;
    public static final ForgeConfigSpec.IntValue MIN_TURRET_LEVEL;
    public static final ForgeConfigSpec.IntValue ENEMY_SHOTS_PER_FIELD;
    public static final ForgeConfigSpec.DoubleValue FIELD_RADIUS;
    public static final ForgeConfigSpec.DoubleValue FIELD_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue ENEMY_FIELD_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue FREEZE_SECONDS;
    public static final ForgeConfigSpec.DoubleValue GARDEN_HEAL;
    public static final ForgeConfigSpec.IntValue NEST_MAGGOTS;
    public static final ForgeConfigSpec.IntValue MAX_EFFECTS;

    // ── 강화+ ──
    public static final ForgeConfigSpec.DoubleValue PLUS_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue PLUS_RADIUS;
    public static final ForgeConfigSpec.IntValue PLUS_PER_TURRET;
    public static final ForgeConfigSpec.DoubleValue TREE_HEAL;
    public static final ForgeConfigSpec.DoubleValue SHATTER_DAMAGE;
    public static final ForgeConfigSpec.IntValue MAX_STATUES;
    public static final ForgeConfigSpec.DoubleValue PERMANENT_SIZE;

    // ── 조합 공격 ──
    public static final ForgeConfigSpec.BooleanValue COMBOS;
    public static final ForgeConfigSpec.DoubleValue COMBO_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue COMBO_HEAL;
    public static final ForgeConfigSpec.DoubleValue COMBO_REST;
    public static final ForgeConfigSpec.DoubleValue COMBO_GAP;
    public static final ForgeConfigSpec.IntValue COMBO_MAX;
    public static final ForgeConfigSpec.DoubleValue COMBO_MEMORY;

    // ── 캐리 모드 ──
    public static final ForgeConfigSpec.IntValue CARRY_LEVEL;
    public static final ForgeConfigSpec.IntValue CARRY_RESOURCE_LEVEL;
    public static final ForgeConfigSpec.IntValue CARRY_RANGE;
    public static final ForgeConfigSpec.IntValue CARRY_MAX_RANGE;
    public static final ForgeConfigSpec.DoubleValue CARRY_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue CARRY_TANK_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue CARRY_HAMMER_DAMAGE;

    // ── 땅 블록 ──
    public static final ForgeConfigSpec.BooleanValue GROUND_EFFECTS;
    public static final ForgeConfigSpec.DoubleValue POISON_GROUND_DAMAGE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("강화 투사체: 상점에서 강화를 사면 몇 발에 한 번, 맞은 자리에 효과가 남습니다.").push("enhanced_shots");
        SHOTS_PER_FIELD = b.comment("터렛이 몇 발 쏠 때마다 강화 효과가 한 번 나가는지. 여러 발을 한꺼번에 쏘면 한 발로 셉니다.")
                .defineInRange("shotsPerField", 5, 1, 1000);
        MIN_TURRET_LEVEL = b.comment("강화 효과를 쓸 수 있는 터렛의 최소 레벨")
                .defineInRange("minTurretLevel", 1, 1, 1000);
        ENEMY_SHOTS_PER_FIELD = b.comment("좀비 진영의 투사체는 몇 발에 한 번 강화 효과가 나가는지. 0이면 쓰지 않습니다.")
                .defineInRange("enemyShotsPerField", 5, 0, 1000);
        FIELD_RADIUS = b.comment("효과가 닿는 반경(블록). 그림의 크기는 바뀌지 않습니다.")
                .defineInRange("radius", 3.0D, 0.5D, 16.0D);
        FIELD_DAMAGE = b.comment("터렛 쪽 효과의 피해 배율").defineInRange("damageScale", 1.0D, 0.0D, 100.0D);
        ENEMY_FIELD_DAMAGE = b.comment("좀비 진영 효과의 피해 배율").defineInRange("enemyDamageScale", 1.0D, 0.0D, 100.0D);
        FREEZE_SECONDS = b.comment("서리 결계가 얼리는 시간(초)").defineInRange("freezeSeconds", 3.0D, 0.0D, 600.0D);
        GARDEN_HEAL = b.comment("치유 꽃밭이 0.5초마다 회복시키는 체력").defineInRange("gardenHeal", 1.0D, 0.0D, 100.0D);
        NEST_MAGGOTS = b.comment("구더기 알집에서 나오는 구더기 수").defineInRange("nestMaggots", 3, 0, 10);
        MAX_EFFECTS = b.comment("한 월드에 동시에 있을 수 있는 큰 효과의 수. 넘으면 오래된 것부터 사라집니다.")
                .defineInRange("maxEffects", 20, 1, 200);
        b.pop();

        b.comment("영구동토와 독버섯 땅 블록").push("ground_blocks");
        GROUND_EFFECTS = b.comment("땅을 밟은 적이 느려지고 독 웅덩이에서 다치는지. 플레이어와 아군에게는 아무 일도 없습니다.").define("groundEffects", true);
        POISON_GROUND_DAMAGE = b.comment("독 웅덩이를 밟은 적이 0.5초마다 받는 피해").defineInRange("poisonPoolDamage", 1.0D, 0.0D, 100.0D);
        b.pop();

        b.comment("강화+: 맞은 자리에 흔적이 8~10초 남습니다.").push("enhanced_plus");
        PLUS_DAMAGE = b.comment("흔적의 피해 배율. enhanced_shots의 damageScale과 곱해집니다.").defineInRange("damageScale", 1.0D, 0.0D, 100.0D);
        PLUS_RADIUS = b.comment("흔적이 닿는 범위의 배율. 그림의 크기는 바뀌지 않습니다.").defineInRange("radiusScale", 1.0D, 0.1D, 4.0D);
        PLUS_PER_TURRET = b.comment("터렛 하나가 남겨 둘 수 있는 흔적의 수. 생명의 나무는 늘 하나입니다.").defineInRange("perTurret", 3, 1, 20);
        TREE_HEAL = b.comment("생명의 나무 열매 하나가 회복시키는 체력").defineInRange("treeHeal", 3.0D, 0.0D, 100.0D);
        SHATTER_DAMAGE = b.comment("얼음 조각상이 깨질 때 안에 있던 적이 받는 피해. 녹지 않는 조각상은 이 값과 상관없이 부서집니다.").defineInRange("shatterDamage", 20.0D, 0.0D, 10000.0D);
        MAX_STATUES = b.comment("녹지 않는 조각상의 최대 수. 넘으면 오래된 것부터 부서집니다.").defineInRange("maxStatues", 30, 0, 200);
        PERMANENT_SIZE = b.comment("영구 옵션으로 바뀌는 땅의 크기 배율. 1이면 반경 약 7블록입니다.").defineInRange("permanentSize", 1.0D, 0.2D, 2.0D);
        b.pop();

        b.comment("조합 공격: 다른 종류의 공격이 같은 적에게 이어서 맞으면 터집니다.").push("combos");
        COMBOS = b.comment("조합 공격을 쓸지").define("enabled", true);
        COMBO_DAMAGE = b.comment("조합 공격의 피해 배율. 1이면 가장 큰 폭발이 12입니다.").defineInRange("damageScale", 1.0D, 0.0D, 100.0D);
        COMBO_HEAL = b.comment("치유가 들어가는 조합 하나가 아군마다 회복시키는 체력").defineInRange("heal", 12.0D, 0.0D, 1000.0D);
        COMBO_REST = b.comment("한 번 휘말린 적에게 다시 터질 때까지의 시간(초)").defineInRange("restSeconds", 5.0D, 0.0D, 600.0D);
        COMBO_GAP = b.comment("한 월드에서 조합이 터진 뒤 다음 조합까지의 시간(초)").defineInRange("gapSeconds", 2.0D, 0.0D, 600.0D);
        COMBO_MAX = b.comment("한 월드에 동시에 있을 수 있는 조합 공격의 수. 늘리면 화면이 느려질 수 있습니다.").defineInRange("maxAtOnce", 3, 1, 20);
        COMBO_MEMORY = b.comment("몸에 남은 것(젖음, 독 등)이 이어지는 시간의 배율. 1이면 젖음과 독 8초, 불 6초, 화살 5초, 번개 4초, 블랙홀 3초입니다.").defineInRange("memoryScale", 1.0D, 0.1D, 10.0D);
        b.pop();

        b.comment("캐리 모드: 터렛이 제자리 둘레를 돌아다니며 싸웁니다.").push("carry_mode");
        CARRY_LEVEL = b.comment("캐리 모드가 열리는 터렛 레벨").defineInRange("unlockLevel", 10, 1, 1000);
        CARRY_RESOURCE_LEVEL = b.comment("자원 수확 주민에게 캐리 모드가 열리는 레벨 (이 주민은 레벨이 5까지입니다)").defineInRange("resourceUnlockLevel", 3, 1, 5);
        CARRY_RANGE = b.comment("열렸을 때 돌아다니는 범위(블록). 레벨마다 1씩 늘어납니다.").defineInRange("range", 10, 1, 64);
        CARRY_MAX_RANGE = b.comment("가장 넓은 범위(블록)").defineInRange("maxRange", 20, 1, 64);
        CARRY_DAMAGE = b.comment("이동 모드일 때의 피해 배율. 고정은 1입니다.").defineInRange("damageScale", 0.85D, 0.0D, 10.0D);
        CARRY_TANK_DAMAGE = b.comment("이동 모드 탱커가 방패로 치는 피해. 돌진은 1.5배입니다.").defineInRange("shieldDamage", 4.0D, 0.0D, 1000.0D);
        CARRY_HAMMER_DAMAGE = b.comment("이동 모드 철골렘 터렛이 망치로 치는 피해").defineInRange("hammerDamage", 6.0D, 0.0D, 1000.0D);
        b.pop();

        SPEC = b.build();
    }

    private CombatConfig() {}
}
