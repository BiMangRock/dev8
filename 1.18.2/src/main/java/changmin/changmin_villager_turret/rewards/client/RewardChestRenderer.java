package changmin.changmin_villager_turret.rewards.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.rewards.RewardChestEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** 보상 상자. 열면 선물이 위로 떠오르고, 고른 것은 사라집니다. */
class RewardChestRenderer extends EntityRenderer<RewardChestEntity> {

    /** 뚜껑이 열리고 선물이 나오기 시작하는 때(초) */
    private static final float GIFTS_OUT = 0.62F;
    private static final float GIFT_GAP = 1.1F;
    private static final float GIFT_HEIGHT = 1.95F;
    private static final float GIFT_SIZE = 0.8F;

    RewardChestRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.7F;
    }

    @Override
    public void render(RewardChestEntity chest, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        PropModel model = PropModel.get(chest.tier().model());
        if (model == null) return;
        float seconds = chest.stateSeconds(partialTick);
        String clip = switch (chest.state()) {
            case DROPPING -> "drop";
            case CLOSED -> "idle";
            case OPEN -> seconds < model.length("open") ? "open" : "opened";
            case DONE -> "close";
        };
        float clipSeconds = clip.equals("opened") ? seconds - model.length("open") : seconds;
        boolean loop = clip.equals("idle") || clip.equals("opened");

        pose.pushPose();
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - Mth.rotLerp(partialTick, chest.yRotO, chest.getYRot())));
        pose.pushPose();
        pose.scale(PropModel.SCALE, PropModel.SCALE, PropModel.SCALE);
        model.render(pose, buffers, clip, clipSeconds, loop, light, OverlayTexture.NO_OVERLAY, true);
        pose.popPose();
        if (chest.state() == RewardChestEntity.State.OPEN) renderGifts(chest, seconds - GIFTS_OUT, pose, buffers, light);
        pose.popPose();
        super.render(chest, yaw, partialTick, pose, buffers, light);
    }

    private static void renderGifts(RewardChestEntity chest, float seconds, PoseStack pose, MultiBufferSource buffers, int light) {
        int bright = LightTexture.pack(Math.max(12, LightTexture.block(light)), LightTexture.sky(light));
        for (int i = 0; i < chest.gifts(); i++) {
            float shown = Mth.clamp((seconds - i * 0.12F) / 0.5F, 0.0F, 1.0F);
            if (shown <= 0.0F || chest.isTaken(i)) continue;
            float eased = 1.0F - (1.0F - shown) * (1.0F - shown);
            pose.pushPose();
            pose.translate(((chest.gifts() - 1) / 2.0D - i) * GIFT_GAP * eased, Mth.lerp(eased, 0.5F, GIFT_HEIGHT) + 0.05F * Mth.sin(seconds * 2.0F + i * 2.0F), 0.0D);
            pose.mulPose(Vector3f.YP.rotationDegrees(Mth.sin(seconds * 0.9F + i) * 28.0F));
            PropItemRenderer.drawFloating(chest.gift(i), pose, buffers, GIFT_SIZE * eased, bright);
            pose.popPose();
        }
    }

    @Override
    protected boolean shouldShowName(RewardChestEntity chest) {
        return false;
    }

    @Override
    public ResourceLocation getTextureLocation(RewardChestEntity chest) {
        return new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/" + chest.tier().model() + ".png");
    }
}
