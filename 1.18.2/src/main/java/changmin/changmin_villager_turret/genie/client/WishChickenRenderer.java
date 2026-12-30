package changmin.changmin_villager_turret.genie.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.genie.wish.WishChickenEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib3.model.AnimatedGeoModel;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;

/** 닭과 거대 닭 */
class WishChickenRenderer extends GeoEntityRenderer<WishChickenEntity> {

    private static final float SHADOW = 0.3F;

    WishChickenRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
    }

    @Override
    public void render(WishChickenEntity chicken, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float size = chicken.isGiant() ? WishChickenEntity.GIANT_SCALE : 1.0F;
        this.widthScale = size;
        this.heightScale = size;
        this.shadowRadius = SHADOW * size;
        super.render(chicken, yaw, partialTick, pose, buffer, light);
    }

    @Override
    public RenderType getRenderType(WishChickenEntity chicken, float partialTick, PoseStack pose, MultiBufferSource buffer,
                                    VertexConsumer consumer, int light, ResourceLocation texture) {
        return RenderType.entityCutoutNoCull(texture);
    }

    private static final class Model extends AnimatedGeoModel<WishChickenEntity> {

        private static ResourceLocation file(String path) {
            return new ResourceLocation(changmin_villager_turret.MODID, path);
        }

        private static final ResourceLocation GEO = file("geo/wish_chicken.geo.json");
        private static final ResourceLocation ANIMATION = file("animations/wish_chicken.animation.json");
        private static final ResourceLocation TEXTURE = file("textures/entity/wish_chicken.png");

        @Override public ResourceLocation getModelLocation(WishChickenEntity chicken) { return GEO; }
        @Override public ResourceLocation getAnimationFileLocation(WishChickenEntity chicken) { return ANIMATION; }
        @Override public ResourceLocation getTextureLocation(WishChickenEntity chicken) { return TEXTURE; }
    }
}
