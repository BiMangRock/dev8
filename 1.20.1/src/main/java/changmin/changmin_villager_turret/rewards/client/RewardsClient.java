package changmin.changmin_villager_turret.rewards.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.rewards.RewardsModule;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;

/** 화면 쪽 등록 (렌더러 등). 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RewardsClient {

    private RewardsClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RewardsModule.REWARD_CHEST.get(), RewardChestRenderer::new);
        event.registerEntityRenderer(RewardsModule.SEAT.get(), NoopRenderer::new);
        event.registerBlockEntityRenderer(RewardsModule.PROP_ENTITY.get(), PropBlockRenderer::new);
        event.registerBlockEntityRenderer(RewardsModule.STATUE_ENTITY.get(), PropBlockRenderer::new);
        event.registerBlockEntityRenderer(RewardsModule.FLAG_ENTITY.get(), PropBlockRenderer::new);
        event.registerBlockEntityRenderer(RewardsModule.BELL_ENTITY.get(), PropBlockRenderer::new);
        event.registerBlockEntityRenderer(RewardsModule.THRONE_ENTITY.get(), GoldenThroneRenderer::new);
    }

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        ShineRenderType.register(event);
    }

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> PropModel.clearCache());
    }
}
