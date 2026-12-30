package changmin.changmin_villager_turret.combat.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.CombatEntities;
import changmin.changmin_villager_turret.combat.ground.CombatBlocks;
import changmin.changmin_villager_turret.combat.ground.EdgeBlock;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.GrassColor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** 화면 쪽 등록 (렌더러 등). 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CombatClient {

    private CombatClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(CombatEntities.FX.get(), FxRenderer::new);
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            CombatBlocks.CUTOUT.forEach(block -> ItemBlockRenderTypes.setRenderLayer(block.get(), RenderType.cutout()));
            ItemBlockRenderTypes.setRenderLayer(CombatBlocks.PERMAFROST_DEEP.get(), RenderType.translucent());
        });
    }

    /** 가장자리 땅에 비치는 잔디 색 */
    @SubscribeEvent
    public static void registerColors(RegisterColorHandlersEvent.Block event) {
        event.getBlockColors().register((state, level, pos, tint) -> state.getValue(EdgeBlock.BASE) != EdgeBlock.Base.GRASS ? -1
                        : level != null && pos != null ? BiomeColors.getAverageGrassColor(level, pos) : GrassColor.get(0.5D, 1.0D),
                CombatBlocks.PERMAFROST_EDGE.get(), CombatBlocks.TOADSTOOL_EDGE.get());
    }

    @SubscribeEvent
    public static void registerReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> {
            BoxModel.clear();
            ComboFilm.clear();
        });
    }
}
