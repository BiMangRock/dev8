package changmin.changmin_villager_turret.signs;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.signs.net.SignsNetwork;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/** 싸움을 알아보기 쉽게 하는 표시: 보스 체력바, 영웅 궁극기 목록, 사거리, 레벨업, 피해 숫자, 적 체력 막대, 기절과 느려짐, 터렛 놓기, 자원 */
public final class SignsModule {

    private SignsModule() {}

    public static void init() {
        SignsNetwork.register();
        // config/changmin_villager_turret-signs-client.toml. 가이드북의 도움말 쪽에서도 켜고 끕니다.
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ModLoadingContext.get().registerConfig(
                ModConfig.Type.CLIENT, SignsClientConfig.SPEC, changmin_villager_turret.MODID + "-signs-client.toml"));
    }
}
