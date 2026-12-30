package changmin.changmin_villager_turret.feature.zombie.demon1;

import changmin.changmin_villager_turret.roulette.client.ClientLooks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;

public class Demon1Renderer extends GeoEntityRenderer<Demon1Entity> {
    public Demon1Renderer(EntityRendererProvider.Context context) {
        super(context, new Demon1Model());
        this.shadowRadius = 0.4F;
    }

    /** 악마의 룰렛에 걸려 커지거나 작아진 몹 */
    @Override
    public void render(Demon1Entity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        ClientLooks.scale(entity, pose);
        super.render(entity, yaw, partialTick, pose, buffers, light);
        pose.popPose();
    }
}