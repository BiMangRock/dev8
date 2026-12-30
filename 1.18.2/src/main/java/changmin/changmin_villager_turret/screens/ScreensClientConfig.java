package changmin.changmin_villager_turret.screens;

import changmin.changmin_villager_turret.screens.client.BattleHud;
import net.minecraftforge.common.ForgeConfigSpec;

/** 플레이어마다 다른 화면 설정. 화면 쪽에서만 불러옵니다. */
public final class ScreensClientConfig {

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.EnumValue<BattleHud.Mode> HUD_MODE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        HUD_MODE = b.comment("전투 현황판: FULL 전체, SMALL 작게, HIDDEN 숨김").defineEnum("hudMode", BattleHud.Mode.FULL);
        SPEC = b.build();
    }

    private ScreensClientConfig() {}
}
