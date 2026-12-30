package changmin.changmin_villager_turret.signs;

import net.minecraftforge.common.ForgeConfigSpec;

/** 플레이어마다 다른 표시 설정. 화면 쪽에서만 불러옵니다. */
public final class SignsClientConfig {

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue BOSS_BAR;
    public static final ForgeConfigSpec.BooleanValue HERO_LIST;
    public static final ForgeConfigSpec.BooleanValue DAMAGE_NUMBERS;
    public static final ForgeConfigSpec.BooleanValue FOE_BARS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        BOSS_BAR = b.comment("화면 위의 보스 체력바").define("bossBar", true);
        HERO_LIST = b.comment("화면 왼쪽의 영웅 궁극기 목록").define("heroList", true);
        DAMAGE_NUMBERS = b.comment("적이 맞을 때 튀어 오르는 피해 숫자").define("damageNumbers", true);
        FOE_BARS = b.comment("맞은 적의 머리 위에 뜨는 작은 체력 막대").define("foeBars", true);
        SPEC = b.build();
    }

    private SignsClientConfig() {}
}
