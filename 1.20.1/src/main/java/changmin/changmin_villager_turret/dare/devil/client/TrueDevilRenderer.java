package changmin.changmin_villager_turret.dare.devil.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.dare.devil.TrueDevilEntity;
import changmin.changmin_villager_turret.rewards.client.PropModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** 악마 본체. 동작은 서버가 정한 것을 받은 때부터 재생합니다. */
public class TrueDevilRenderer extends EntityRenderer<TrueDevilEntity> {

    private static final ResourceLocation TEXTURE = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/roulette/true_devil.png");
    private static final float SCALE = 2.6F * PropModel.BLOCK;
    private static final int MIN_LIGHT = 10;

    public TrueDevilRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.4F;
    }

    @Override
    public void render(TrueDevilEntity devil, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        PropModel model = PropModel.get("roulette/true_devil");
        if (model == null) return;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - Mth.rotLerp(partialTick, devil.yBodyRotO, devil.yBodyRot)));
        pose.scale(SCALE, SCALE, SCALE);
        int lit = LightTexture.pack(Math.max(MIN_LIGHT, LightTexture.block(light)), LightTexture.sky(light));
        model.render(pose, buffers, devil.clip(), devil.clipSeconds(partialTick), devil.isLooping(), lit,
                OverlayTexture.pack(0.0F, devil.hurtTime > 0), false);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(TrueDevilEntity devil) {
        return TEXTURE;
    }
}
