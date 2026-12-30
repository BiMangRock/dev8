package changmin.changmin_villager_turret.banners.client;

import changmin.changmin_villager_turret.banners.BannerEntity;
import changmin.changmin_villager_turret.banners.BannerKind;
import changmin.changmin_villager_turret.banners.BannersModule;
import changmin.changmin_villager_turret.banners.area.AreaBlocks;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.FlyingGeoRenderer;
import changmin.changmin_villager_turret.combat.ground.EdgeBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.GrassColor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ColorHandlerEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** 화면 쪽 등록 (렌더러 등). 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BannersClient {

    /** 도안은 32칸이 1블록이라 절반으로 그립니다. */
    private static final float SCALE = 0.5F;

    private BannersClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(BannersModule.REWARD_BANNER.get(), BannerRenderer::new);
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            AreaBlocks.CUTOUT.forEach(block -> ItemBlockRenderTypes.setRenderLayer(block.get(), RenderType.cutout()));
            ItemBlockRenderTypes.setRenderLayer(AreaBlocks.PERMAFROST_DEEP.get(), RenderType.translucent());
        });
    }

    /** 가장자리 땅에 비치는 잔디 색 */
    @SubscribeEvent
    public static void registerColors(ColorHandlerEvent.Block event) {
        event.getBlockColors().register((state, level, pos, tint) -> state.getValue(EdgeBlock.BASE) != EdgeBlock.Base.GRASS ? -1
                        : level != null && pos != null ? BiomeColors.getAverageGrassColor(level, pos) : GrassColor.get(0.5D, 1.0D),
                AreaBlocks.PERMAFROST_EDGE.get(), AreaBlocks.TOADSTOOL_EDGE.get());
    }

    /** 갈라진 돌판의 그림은 어느 블록 모델에도 나오지 않아 따로 올립니다. */
    @SubscribeEvent
    public static void stitch(TextureStitchEvent.Pre event) {
        if (event.getAtlas().location().equals(InventoryMenu.BLOCK_ATLAS)) FirePlate.textures().forEach(event::addSprite);
    }

    /** 바뀐 땅은 원래 땅보다 조금 솟아 있어 배너도 그만큼 올려 그립니다. */
    private static final class BannerRenderer extends FlyingGeoRenderer<BannerEntity> {

        BannerRenderer(EntityRendererProvider.Context context) {
            super(context, banner -> banner.kind().model(banner.count()), SCALE);
        }

        @Override
        public void render(BannerEntity banner, float yaw, float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
            float lift = banner.kind() == BannerKind.FIRE ? 4.0F : banner.kind().isArea() ? 2.0F : 0.0F;
            stack.pushPose();
            stack.translate(0.0D, lift / 16.0F, 0.0D);
            super.render(banner, yaw, partialTick, stack, buffers, light);
            stack.popPose();
        }
    }

    @Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
    public static final class Frames {

        @SubscribeEvent
        public static void onStage(RenderLevelStageEvent event) {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) return;
            MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
            boolean drawn = false;
            for (FireView fire : AreaView.fires()) {
                fire.draw(event, buffers);
                drawn = true;
            }
            if (drawn) buffers.endBatch();
        }
    }
}
