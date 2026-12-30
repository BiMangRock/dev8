package changmin.changmin_villager_turret.traps;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

import java.util.HashMap;
import java.util.Map;

/** 상점 도구의 숫자. 뜻은 src/main/parts/traps/정한값.md 에도 적혀 있습니다. */
public final class TrapsConfig {

    public static final ForgeConfigSpec SPEC;

    // 함정
    static final IntValue SPIKE_USES;
    static final DoubleValue SPIKE_DAMAGE;
    static final IntValue STICKY_SECONDS;
    static final IntValue STICKY_SLOWNESS;
    static final DoubleValue BARREL_DAMAGE;
    static final DoubleValue BARREL_RADIUS;
    static final IntValue SPRING_USES;
    static final DoubleValue SPRING_DAMAGE;
    static final IntValue BOULDER_USES;
    static final IntValue BOULDER_REST;
    static final DoubleValue BOULDER_DAMAGE;
    static final DoubleValue BOULDER_REACH;
    static final IntValue PLANT_USES;
    static final IntValue PLANT_REST;
    static final DoubleValue PLANT_LIMIT;
    static final DoubleValue PLANT_BITE;
    static final DoubleValue DUMMY_HEALTH;
    static final DoubleValue DUMMY_RANGE;

    // 함정 터렛
    static final IntValue TOSS_TICKS;
    public static final IntValue TOSS_REACH;
    public static final IntValue TOSS_LIMIT;

    public static final IntValue TURRET_PRICE;

    // 신호탄
    static final IntValue[] GOLEM_COUNT = new IntValue[4];
    static final DoubleValue[] GOLEM_HEALTH = new DoubleValue[4];
    static final DoubleValue[] GOLEM_DAMAGE = new DoubleValue[4];
    static final IntValue GOLEM_LIMIT;
    static final IntValue RAIN_ARROWS;
    static final DoubleValue RAIN_DAMAGE;
    static final DoubleValue RAIN_RADIUS;

    // 수리 키트와 수수께끼 알
    static final DoubleValue REPAIR_RANGE;
    static final DoubleValue HERO_CHANCE;

    /** 도구 쪽에서 파는 물건의 값(에메랄드) */
    private static final Map<String, IntValue> PRICES = new HashMap<>();

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("traps");
        SPIKE_USES = b.comment("가시 바닥이 이만큼 찌르면 부서집니다").defineInRange("spikeUses", 30, 1, 10000);
        SPIKE_DAMAGE = b.comment("가시 바닥이 한 번 찌르는 피해").defineInRange("spikeDamage", 7.0D, 0.0D, 10000.0D);
        STICKY_SECONDS = b.comment("좀비가 처음 밟은 뒤 끈끈이가 마르는 시간(초)").defineInRange("stickySeconds", 60, 1, 36000);
        STICKY_SLOWNESS = b.comment("끈끈이의 느려짐 단계. 5면 75% 느려집니다. 보스는 2단계까지만 걸립니다").defineInRange("stickySlowness", 5, 1, 6);
        BARREL_DAMAGE = b.comment("폭탄 통 한가운데의 피해. 가장자리는 절반입니다").defineInRange("barrelDamage", 34.0D, 0.0D, 10000.0D);
        BARREL_RADIUS = b.comment("폭탄 통이 터지는 반지름(칸)").defineInRange("barrelRadius", 3.5D, 1.0D, 12.0D);
        SPRING_USES = b.comment("용수철 발판이 이만큼 튕기면 부서집니다").defineInRange("springUses", 20, 1, 10000);
        SPRING_DAMAGE = b.comment("용수철 발판이 튕길 때의 피해. 떨어지며 받는 피해는 따로입니다").defineInRange("springDamage", 2.0D, 0.0D, 10000.0D);
        BOULDER_USES = b.comment("구르는 바위를 굴릴 수 있는 횟수").defineInRange("boulderUses", 5, 1, 10000);
        BOULDER_REST = b.comment("새 바위가 올라오는 시간(초)").defineInRange("boulderRest", 12, 2, 3600);
        BOULDER_DAMAGE = b.comment("구르는 바위가 치고 간 적마다 주는 피해").defineInRange("boulderDamage", 18.0D, 0.0D, 10000.0D);
        BOULDER_REACH = b.comment("바위가 굴러가는 거리(칸)").defineInRange("boulderReach", 14.0D, 3.0D, 32.0D);
        PLANT_USES = b.comment("덥석 꽃이 이만큼 먹으면 시듭니다").defineInRange("plantUses", 12, 1, 10000);
        PLANT_REST = b.comment("덥석 꽃이 한 마리를 문 뒤 다시 물기까지 걸리는 시간(초)").defineInRange("plantRest", 7, 4, 3600);
        PLANT_LIMIT = b.comment("덥석 꽃이 통째로 삼킬 수 있는 좀비의 최대 체력. 이보다 튼튼하면 물기만 합니다").defineInRange("plantLimit", 100.0D, 0.0D, 10000.0D);
        PLANT_BITE = b.comment("삼킬 수 없는 적을 문 피해").defineInRange("plantBite", 24.0D, 0.0D, 10000.0D);
        DUMMY_HEALTH = b.comment("주민 허수아비의 체력").defineInRange("dummyHealth", 60.0D, 1.0D, 10000.0D);
        DUMMY_RANGE = b.comment("주민 허수아비가 좀비를 속이는 거리(칸)").defineInRange("dummyRange", 10.0D, 1.0D, 32.0D);
        b.pop().push("trap_turret");
        TOSS_TICKS = b.comment("함정을 던지는 간격(20 = 1초)").defineInRange("tossTicks", 80, 20, 12000);
        TOSS_REACH = b.comment("함정을 던지는 거리(칸)").defineInRange("tossReach", 3, 1, 8);
        TOSS_LIMIT = b.comment("한꺼번에 깔아 두는 함정의 수").defineInRange("tossLimit", 8, 1, 64);
        TURRET_PRICE = b.comment("상점에서 파는 함정 터렛 알의 값(다이아몬드)").defineInRange("price", 4, 1, 64);
        b.pop().push("signals");
        int[] count = {2, 3, 4, 5};
        double[] health = {40.0D, 80.0D, 140.0D, 220.0D};
        double[] damage = {6.0D, 10.0D, 15.0D, 22.0D};
        for (int i = 0; i < 4; i++) {
            GOLEM_COUNT[i] = b.comment((i + 1) + "등급 신호탄으로 내려오는 돌골렘의 수").defineInRange("golemCount" + (i + 1), count[i], 1, 32);
            GOLEM_HEALTH[i] = b.comment((i + 1) + "등급 돌골렘의 체력").defineInRange("golemHealth" + (i + 1), health[i], 1.0D, 1024.0D);
            GOLEM_DAMAGE[i] = b.comment((i + 1) + "등급 돌골렘의 공격력").defineInRange("golemDamage" + (i + 1), damage[i], 0.0D, 1024.0D);
        }
        GOLEM_LIMIT = b.comment("한 사람이 함께 둘 수 있는 돌골렘의 수").defineInRange("golemLimit", 20, 1, 200);
        RAIN_ARROWS = b.comment("화살비 신호탄으로 쏟아지는 화살의 수").defineInRange("rainArrows", 48, 1, 200);
        RAIN_DAMAGE = b.comment("쏟아지는 화살 하나의 피해").defineInRange("rainDamage", 9.0D, 0.0D, 10000.0D);
        RAIN_RADIUS = b.comment("화살이 쏟아지는 반지름(칸)").defineInRange("rainRadius", 6.0D, 1.0D, 24.0D);
        b.pop().push("others");
        REPAIR_RANGE = b.comment("터렛 수리 키트가 닿는 거리(칸)").defineInRange("repairRange", 8.0D, 1.0D, 64.0D);
        HERO_CHANCE = b.comment("수수께끼 알에서 영웅이 나올 확률 (0.01 = 1%)").defineInRange("heroChance", 0.01D, 0.0D, 1.0D);
        b.pop().comment("상점의 도구 쪽에서 한 번 사는 값(에메랄드). 가시 바닥과 끈끈이는 4개씩 팝니다").push("prices");
        price(b, "spike_trap", 4);
        price(b, "sticky_trap", 4);
        price(b, "bomb_barrel", 8);
        price(b, "spring_pad", 6);
        price(b, "boulder_ramp", 12);
        price(b, "snap_plant", 10);
        price(b, "decoy_dummy", 8);
        price(b, "signal_golem_1", 12);
        price(b, "signal_golem_2", 28);
        price(b, "signal_golem_3", 60);
        price(b, "signal_golem_4", 120);
        price(b, "signal_arrow", 16);
        price(b, "repair_kit", 12);
        price(b, "mystery_egg", 6);
        b.pop();
        SPEC = b.build();
    }

    private TrapsConfig() {}

    private static void price(ForgeConfigSpec.Builder b, String id, int value) {
        PRICES.put(id, b.defineInRange(id, value, 1, 1000));
    }

    public static int price(String id) {
        return PRICES.get(id).get();
    }
}
