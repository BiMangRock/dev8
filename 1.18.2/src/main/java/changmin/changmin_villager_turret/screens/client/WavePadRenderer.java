package changmin.changmin_villager_turret.screens.client;

import changmin.changmin_villager_turret.client.geo.FlyingGeoRenderer;
import changmin.changmin_villager_turret.screens.pad.WavePadEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib3.geo.render.built.GeoModel;

import java.util.List;

/** 웨이브 시작 발판. 못 막은 단계를 다시 할 때는 검과 방패 대신 RE 표지판을 띄웁니다. */
final class WavePadRenderer extends FlyingGeoRenderer<WavePadEntity> {

    WavePadRenderer(EntityRendererProvider.Context context, float scale) {
        super(context, "wave_pad", scale);
    }

    @Override
    public void render(GeoModel model, WavePadEntity pad, float partialTick, RenderType type, PoseStack pose, MultiBufferSource buffer,
                       VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha) {
        for (String bone : List.of("sword_r", "sword_l", "shield")) model.getBone(bone).ifPresent(it -> it.setHidden(pad.isRetry()));
        model.getBone("retry").ifPresent(it -> it.setHidden(!pad.isRetry()));
        super.render(model, pad, partialTick, type, pose, buffer, consumer, light, overlay, red, green, blue, alpha);
    }
}
