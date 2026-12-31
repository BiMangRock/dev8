package changmin.changmin_villager_turret.dare.client;

import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/** 심연의 저주: 머리만 커진 좀비와, 내 얼굴을 한 좀비 */
class CurseHeadLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {

    CurseHeadLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T foe, float limbSwing, float limbSwingAmount, float partialTick, float age, float yaw, float pitch) {
        if (foe.isInvisible() || Minecraft.getInstance().player == null) return;
        boolean big = Live.has(foe, Fx.BIG_HEADS), mine = Live.has(foe, Fx.MY_FACE);
        if (!big && !mine) return;
        ResourceLocation skin = mine ? Minecraft.getInstance().player.getSkinTextureLocation() : this.getTextureLocation(foe);
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(skin));
        float scale = big ? 3.0F : 1.03F;
        pose.pushPose();
        pose.scale(scale, scale, scale);
        int overlay = LivingEntityRenderer.getOverlayCoords(foe, 0.0F);
        this.getParentModel().head.render(pose, consumer, light, overlay);
        if (mine) this.getParentModel().hat.render(pose, consumer, light, overlay);
        pose.popPose();
    }
}
