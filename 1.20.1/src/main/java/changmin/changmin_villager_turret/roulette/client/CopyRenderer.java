package changmin.changmin_villager_turret.roulette.client;

import changmin.changmin_villager_turret.roulette.effect.CopyEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;
import java.util.UUID;

/** 분신. 주인의 스킨으로 그립니다. */
class CopyRenderer extends HumanoidMobRenderer<CopyEntity, PlayerModel<CopyEntity>> {

    private final PlayerModel<CopyEntity> wide;
    private final PlayerModel<CopyEntity> slim;

    CopyRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.wide = this.model;
        this.slim = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
    }

    @Nullable
    private static PlayerInfo info(CopyEntity copy) {
        UUID owner = copy.owner().orElse(null);
        return owner == null || Minecraft.getInstance().getConnection() == null ? null : Minecraft.getInstance().getConnection().getPlayerInfo(owner);
    }

    @Override
    public void render(CopyEntity copy, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        PlayerInfo info = info(copy);
        this.model = info != null && info.getModelName().equals("slim") ? this.slim : this.wide;
        super.render(copy, yaw, partialTick, pose, buffers, light);
    }

    /** 플레이어와 같은 크기로, 살짝 흔들리며 나타납니다. */
    @Override
    protected void scale(CopyEntity copy, PoseStack pose, float partialTick) {
        float grown = Mth.clamp((copy.tickCount + partialTick) / 8.0F, 0.05F, 1.0F) * 0.9375F;
        pose.scale(grown, grown, grown);
    }

    @Override
    public ResourceLocation getTextureLocation(CopyEntity copy) {
        PlayerInfo info = info(copy);
        return info != null ? info.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(copy.owner().orElse(copy.getUUID()));
    }
}
