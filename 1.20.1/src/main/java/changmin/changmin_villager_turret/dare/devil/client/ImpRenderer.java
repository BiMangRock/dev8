package changmin.changmin_villager_turret.dare.devil.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.dare.devil.ImpEntity;
import changmin.changmin_villager_turret.rewards.client.PropModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** 꼬마 악마. 룰렛의 악마를 작게 그립니다. */
public class ImpRenderer extends EntityRenderer<ImpEntity> {

    private static final ResourceLocation TEXTURE = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/roulette/devil.png");
    private static final float SCALE = 0.5F * PropModel.BLOCK;

    public ImpRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.25F;
    }

    @Override
    public void render(ImpEntity imp, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        PropModel model = PropModel.get("roulette/devil");
        if (model == null) return;
        float t = (imp.tickCount + partialTick) / 20.0F;
        pose.pushPose();
        pose.translate(0.0D, 0.06D * Mth.sin(t * 2.6F), 0.0D);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - Mth.rotLerp(partialTick, imp.yRotO, imp.getYRot())));
        pose.scale(SCALE, SCALE, SCALE);
        if (imp.isLaughing()) model.render(pose, buffers, "laugh", imp.laughSeconds(partialTick), false, light, OverlayTexture.NO_OVERLAY, false);
        else model.render(pose, buffers, "idle", t, true, light, OverlayTexture.NO_OVERLAY, false);
        pose.popPose();
        super.render(imp, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(ImpEntity imp) {
        return TEXTURE;
    }
}
