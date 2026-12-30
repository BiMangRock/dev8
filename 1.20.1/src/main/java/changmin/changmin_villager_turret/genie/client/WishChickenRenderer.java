package changmin.changmin_villager_turret.genie.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.genie.wish.WishChickenEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** 닭과 거대 닭 */
class WishChickenRenderer extends GeoEntityRenderer<WishChickenEntity> {

    private static final float SHADOW = 0.3F;

    WishChickenRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
    }

    @Override
    public void render(WishChickenEntity chicken, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float size = chicken.isGiant() ? WishChickenEntity.GIANT_SCALE : 1.0F;
        this.withScale(size);
        this.shadowRadius = SHADOW * size;
        super.render(chicken, yaw, partialTick, pose, buffer, light);
    }

    private static final class Model extends GeoModel<WishChickenEntity> {

        private static ResourceLocation file(String path) {
            return new ResourceLocation(changmin_villager_turret.MODID, path);
        }

        private static final ResourceLocation GEO = file("geo/wish_chicken.geo.json");
        private static final ResourceLocation ANIMATION = file("animations/wish_chicken.animation.json");
        private static final ResourceLocation TEXTURE = file("textures/entity/wish_chicken.png");

        @Override public ResourceLocation getModelResource(WishChickenEntity chicken) { return GEO; }
        @Override public ResourceLocation getAnimationResource(WishChickenEntity chicken) { return ANIMATION; }
        @Override public ResourceLocation getTextureResource(WishChickenEntity chicken) { return TEXTURE; }
    }
}
