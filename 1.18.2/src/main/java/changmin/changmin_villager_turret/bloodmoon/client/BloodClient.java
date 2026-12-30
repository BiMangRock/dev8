package changmin.changmin_villager_turret.bloodmoon.client;

import changmin.changmin_villager_turret.bloodmoon.BloodEntities;
import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 화면 쪽 등록. 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BloodClient {

    private BloodClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(BloodEntities.BLOOD_MOON.get(), BloodMoonRenderer::new);
    }
}
