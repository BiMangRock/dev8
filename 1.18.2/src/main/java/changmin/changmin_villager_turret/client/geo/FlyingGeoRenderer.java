package changmin.changmin_villager_turret.client.geo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.renderers.geo.GeoProjectilesRenderer;

import java.util.function.Function;

/** 투사체 공통 렌더러: 날아가는 쪽을 향하고, 빛나는 픽셀을 덧그립니다. */
public class FlyingGeoRenderer<T extends Entity & IAnimatable> extends GeoProjectilesRenderer<T> {

    private boolean drawingGlow = false;

    public FlyingGeoRenderer(EntityRendererProvider.Context context, String name, float scale) {
        this(context, entity -> name, scale);
    }

    public FlyingGeoRenderer(EntityRendererProvider.Context context, Function<T, String> name, float scale) {
        super(context, new FlyingGeoModel<>(name));
        this.widthScale = scale;
        this.heightScale = scale;
        this.shadowRadius = 0.0F;
    }

    @Override
    public RenderType getRenderType(T entity, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                                    VertexConsumer consumer, int packedLight, ResourceLocation texture) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public void render(GeoModel model, T entity, float partialTick, RenderType type, PoseStack poseStack,
                       MultiBufferSource buffer, VertexConsumer consumer, int packedLight, int packedOverlay,
                       float red, float green, float blue, float alpha) {
        super.render(model, entity, partialTick, type, poseStack, buffer, consumer, packedLight, packedOverlay, red, green, blue, alpha);
        if (this.drawingGlow) return;
        float strength = GlowRenderType.strength(entity);
        if (strength <= 0.0F) return;
        this.drawingGlow = true;
        try {
            RenderType glow = GlowRenderType.glow(GlowRenderType.maskOf(this.getTextureLocation(entity)));
            super.render(model, entity, partialTick, glow, poseStack, buffer, buffer.getBuffer(glow),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, strength);
        } finally {
            this.drawingGlow = false;
        }
    }
}
