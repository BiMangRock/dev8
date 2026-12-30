package changmin.changmin_villager_turret.genie.client;

import changmin.changmin_villager_turret.genie.GeniePropEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib3.core.util.Color;

/** 연기와 얼음. 얼음만 비쳐 보입니다. */
class GeniePropRenderer extends SizedGeoRenderer<GeniePropEntity> {

    private static final Color CLEAR = Color.ofRGBA(1.0F, 1.0F, 1.0F, 0.56F);

    GeniePropRenderer(EntityRendererProvider.Context context) {
        super(context, GeniePropEntity::model, GeniePropEntity::size);
    }

    private static boolean isIce(GeniePropEntity prop) {
        return prop.model().equals(GeniePropEntity.ICE);
    }

    @Override
    public Color getRenderColor(GeniePropEntity prop, float partialTick, PoseStack pose, MultiBufferSource buffer, VertexConsumer consumer, int light) {
        return isIce(prop) ? CLEAR : super.getRenderColor(prop, partialTick, pose, buffer, consumer, light);
    }

    @Override
    public RenderType getRenderType(GeniePropEntity prop, float partialTick, PoseStack pose, MultiBufferSource buffer,
                                    VertexConsumer consumer, int light, ResourceLocation texture) {
        return isIce(prop) ? RenderType.entityTranslucentCull(texture) : super.getRenderType(prop, partialTick, pose, buffer, consumer, light, texture);
    }
}
