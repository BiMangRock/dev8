package changmin.changmin_villager_turret.feature.zombie.angel_zombie;

import changmin.changmin_villager_turret.client.geo.FlyingGeoRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** 충격파 고리. 사라질 때는 줄어듭니다. */
public class AngelRingRenderer<T extends AngelRingEntity> extends FlyingGeoRenderer<T> {

    public AngelRingRenderer(EntityRendererProvider.Context context, String name) {
        super(context, name, 1.0F);
    }

    @Override
    public void render(T ring, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float scale = ring.fadeScale(partialTick);
        if (scale <= 0.0F) return;
        poseStack.pushPose();
        poseStack.scale(scale, scale, scale);
        super.render(ring, yaw, partialTick, poseStack, buffer, packedLight);
        poseStack.popPose();
    }
}
