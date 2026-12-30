package changmin.changmin_villager_turret.roulette.client;

import changmin.changmin_villager_turret.rewards.client.PropModel;
import changmin.changmin_villager_turret.roulette.effect.Looks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** 악마와 대등한 자의 머리에 붙는 작은 뿔 */
class HornsLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    /** 도안에서 목이 있는 높이(블록) */
    private static final double NECK = 1.5D;

    HornsLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float age, float yaw, float pitch) {
        if (player.isInvisible() || !Looks.of(player).isProud()) return;
        PropModel horns = PropModel.get("roulette/proud_horns");
        if (horns == null) return;
        pose.pushPose();
        this.getParentModel().head.translateAndRotate(pose);
        pose.scale(-1.0F, -1.0F, 1.0F);
        pose.translate(0.0D, -NECK, 0.0D);
        horns.renderStill(pose, buffers, light);
        pose.popPose();
    }
}
