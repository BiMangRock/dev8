package changmin.changmin_villager_turret.client.geo;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;

/** 방금 그린 자세 그대로 빛나는 픽셀만 한 번 더 그리는 겹 */
class UnitGlowLayer<T extends Entity & GeoAnimatable> extends GeoRenderLayer<T> {

    UnitGlowLayer(GeoEntityRenderer<T> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack pose, T entity, BakedGeoModel model, RenderType drawn, MultiBufferSource buffer, VertexConsumer consumer,
                       float partialTick, int light, int overlay) {
        if (entity instanceof LivingEntity && entity.isInvisible()) return;
        float strength = GlowRenderType.strength(entity);
        if (strength <= 0.0F) return;
        RenderType type = GlowRenderType.glow(GlowRenderType.maskOf(this.getTextureResource(entity)));
        this.getRenderer().reRender(model, pose, buffer, entity, type, buffer.getBuffer(type), partialTick,
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, strength);
    }
}
