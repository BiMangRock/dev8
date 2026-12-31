package changmin.changmin_villager_turret.dare.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.dare.DareModule;
import changmin.changmin_villager_turret.dare.abyss.client.AbyssGateRenderer;
import changmin.changmin_villager_turret.dare.devil.client.DuelHud;
import changmin.changmin_villager_turret.dare.devil.client.ImpRenderer;
import changmin.changmin_villager_turret.dare.devil.client.TrueDevilRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.gui.ForgeIngameGui;
import net.minecraftforge.client.gui.OverlayRegistry;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** 화면 쪽 등록 (렌더러, 화면 표시). 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DareClient {

    private DareClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DareModule.ABYSS_GATE.get(), AbyssGateRenderer::new);
        event.registerEntityRenderer(DareModule.TRUE_DEVIL.get(), TrueDevilRenderer::new);
        event.registerEntityRenderer(DareModule.IMP.get(), ImpRenderer::new);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        heads(event.getRenderer(EntityType.ZOMBIE));
        heads(event.getRenderer(EntityType.HUSK));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void heads(Object renderer) {
        if (renderer instanceof LivingEntityRenderer living && living.getModel() instanceof HumanoidModel) living.addLayer(new CurseHeadLayer<LivingEntity, HumanoidModel<LivingEntity>>(living));
    }

    @SubscribeEvent
    public static void registerOverlays(FMLClientSetupEvent event) {
        event.enqueueWork(() -> OverlayRegistry.registerOverlayAbove(ForgeIngameGui.BOSS_HEALTH_ELEMENT, "Dare HUD", (gui, pose, partialTick, width, height) -> {
            Pen pen = new Pen(pose);
            PlateHud.render(pen);
            DuelHud.render(pen, width);
        }));
    }
}
