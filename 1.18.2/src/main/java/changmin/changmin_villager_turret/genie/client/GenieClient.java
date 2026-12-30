package changmin.changmin_villager_turret.genie.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.FlyingGeoRenderer;
import changmin.changmin_villager_turret.genie.GenieModule;
import changmin.changmin_villager_turret.genie.wish.TreasureEntity;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 화면 쪽 등록 (렌더러 등). 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GenieClient {

    private GenieClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GenieModule.LAMP.get(), context -> new FlyingGeoRenderer<>(context, "genie_lamp", 1.0F));
        event.registerEntityRenderer(GenieModule.GENIE.get(), GenieRenderer::new);
        event.registerEntityRenderer(GenieModule.PROP.get(), GeniePropRenderer::new);
        event.registerEntityRenderer(GenieModule.TREASURE.get(), context ->
                new SizedGeoRenderer<>(context, TreasureEntity::model, treasure -> treasure.isFloating() ? 2.0F : 1.2F));
        event.registerEntityRenderer(GenieModule.CLOUD.get(), context -> new SizedGeoRenderer<>(context, cloud -> "rain_cloud",
                cloud -> 1.25F * cloud.grown(Minecraft.getInstance().getFrameTime())));
        event.registerEntityRenderer(GenieModule.CHICKEN.get(), WishChickenRenderer::new);
    }
}
