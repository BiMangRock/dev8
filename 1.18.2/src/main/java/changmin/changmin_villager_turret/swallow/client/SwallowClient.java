package changmin.changmin_villager_turret.swallow.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.swallow.FeatherKnifeEntity;
import changmin.changmin_villager_turret.swallow.SwallowEntities;
import changmin.changmin_villager_turret.swallow.SwallowFeather;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ParticleFactoryRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 화면 쪽 등록과 던진 단검의 그림. 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SwallowClient {

    private SwallowClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SwallowEntities.NIGHT_SWALLOW.get(), NightSwallowRenderer::new);
        event.registerEntityRenderer(SwallowEntities.KNIFE.get(), Knife::new);
    }

    @SubscribeEvent
    public static void registerParticles(ParticleFactoryRegisterEvent event) {
        ParticleEngine engine = Minecraft.getInstance().particleEngine;
        engine.register(SwallowFeather.NIGHT.get(), SwallowFeatherParticle::of);
        engine.register(SwallowFeather.RUST.get(), SwallowFeatherParticle::of);
        engine.register(SwallowFeather.SKY.get(), SwallowFeatherParticle::of);
    }

    private static final class Knife extends EntityRenderer<FeatherKnifeEntity> {

        private static final ResourceLocation TEXTURE = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/swallow_knife.png");
        /** 날아가면서 결을 따라 기울어진 정도(도) */
        private static final float BANK = 42.0F;

        private final Piece piece = new Piece("swallow_knife", "fly", true);

        Knife(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public void render(FeatherKnifeEntity knife, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            if (knife.tickCount < 1) return;
            pose.pushPose();
            pose.translate(0.0D, knife.getBbHeight() * 0.5D, 0.0D);
            pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - knife.aimYaw()));
            pose.mulPose(Vector3f.XP.rotationDegrees(-knife.aimPitch()));
            pose.mulPose(Vector3f.ZP.rotationDegrees(BANK));
            this.piece.pose(0.0D);
            this.piece.draw(pose, buffer, light, bone -> true, null);
            this.piece.drawGlow(pose, buffer, bone -> true);
            pose.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(FeatherKnifeEntity knife) {
            return TEXTURE;
        }
    }
}
