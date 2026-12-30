package changmin.changmin_villager_turret.client.geo;

import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib3.model.AnimatedGeoModel;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;
import software.bernie.geckolib3.renderers.geo.GeoLayerRenderer;

/** 방금 그린 자세 그대로 빛나는 픽셀만 한 번 더 그리는 겹 */
class UnitGlowLayer<T extends LivingEntity & AnimatedUnit> extends GeoLayerRenderer<T> {

    private final GeoEntityRenderer<T> renderer;
    private final AnimatedGeoModel<T> model;

    UnitGlowLayer(GeoEntityRenderer<T> renderer, AnimatedGeoModel<T> model) {
        super(renderer);
        this.renderer = renderer;
        this.model = model;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, T entity, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (entity.isInvisible()) return;
        float strength = GlowRenderType.strength(entity);
        if (strength <= 0.0F) return;
        RenderType type = GlowRenderType.glow(GlowRenderType.maskOf(this.model.getTextureLocation(entity)));
        this.renderer.render(this.model.getModel(this.model.getModelLocation(entity)), entity, partialTick, type, poseStack,
                buffer, buffer.getBuffer(type), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, strength);
    }
}
