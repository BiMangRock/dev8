package changmin.changmin_villager_turret.rock.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.rock.RockEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 화면 쪽 등록. 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RockClient {

    private RockClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RockEntities.ROCK_KID.get(), RockKidRenderer::new);
        event.registerEntityRenderer(RockEntities.STONE.get(), RockPropRenderer::new);
        event.registerEntityRenderer(RockEntities.UPHEAVAL.get(), RockPropRenderer::new);
        event.registerEntityRenderer(RockEntities.CAIRN.get(), RockPropRenderer::new);
        event.registerEntityRenderer(RockEntities.BOULDER.get(), RockPropRenderer::new);
        event.registerEntityRenderer(RockEntities.RIDGE.get(), RockPropRenderer::new);
    }
}
