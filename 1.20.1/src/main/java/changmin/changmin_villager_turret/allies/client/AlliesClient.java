package changmin.changmin_villager_turret.allies.client;

import changmin.changmin_villager_turret.allies.AlliesEntities;
import changmin.changmin_villager_turret.allies.AlliesModule;
import changmin.changmin_villager_turret.allies.gold.GildedEdgeBlock;
import changmin.changmin_villager_turret.allies.gold.GoldBlocks;
import changmin.changmin_villager_turret.allies.gold.StatueForms;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.FlyingGeoRenderer;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.RegistryObject;

/** 화면 쪽 등록 (렌더러 등). 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AlliesClient {

    private AlliesClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AlliesEntities.GOLDEN_STATUE.get(), GoldenStatueRenderer::new);
        event.registerEntityRenderer(AlliesEntities.GOLDEN_BAT.get(), GoldenBatRenderer::new);
        event.registerEntityRenderer(AlliesEntities.GOLD_SHOT.get(), context -> new FlyingGeoRenderer<>(context, shot -> "gold_shot_" + shot.stage().number(), 0.5F));
        event.registerEntityRenderer(AlliesEntities.GILD_BOLT.get(), context -> new FlyingGeoRenderer<>(context, "gild_bolt", 0.5F));
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        StatueForms.listen(GoldenStatueRenderer::onSpawned);
        event.enqueueWork(() -> {
            for (RegistryObject<Block> block : AlliesModule.BLOCKS.getEntries()) {
                ItemBlockRenderTypes.setRenderLayer(block.get(), RenderType.cutoutMipped());
            }
        });
    }

    /** 가장자리 블록의 잔디 부분은 그 자리의 잔디 색을 따릅니다. */
    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.Block event) {
        event.getBlockColors().register((state, level, pos, tint) -> state.getValue(GildedEdgeBlock.BASE) != GildedEdgeBlock.Base.GRASS ? -1
                : level == null || pos == null ? GrassColor.get(0.5D, 1.0D) : BiomeColors.getAverageGrassColor(level, pos), GoldBlocks.GILDED_EDGE.get());
    }
}
