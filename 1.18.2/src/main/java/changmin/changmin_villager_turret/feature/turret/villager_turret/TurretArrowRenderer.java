package changmin.changmin_villager_turret.feature.turret.villager_turret;

import changmin.changmin_villager_turret.client.geo.FlyingGeoRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** 강화에 따라 촉이 달라지는 화살. 강공격 화살은 더 큽니다. */
public class TurretArrowRenderer extends FlyingGeoRenderer<TurretArrow> {

    public TurretArrowRenderer(EntityRendererProvider.Context context) {
        super(context, TurretArrow::modelName, 1.0F);
    }

    @Override
    public void render(TurretArrow arrow, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        if (arrow.isSpent()) return;
        pose.pushPose();
        pose.scale(arrow.scale(), arrow.scale(), arrow.scale());
        super.render(arrow, yaw, partialTick, pose, buffers, light);
        pose.popPose();
    }
}
