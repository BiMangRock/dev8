package changmin.changmin_villager_turret.feature.zombie.zombie_commander;

import changmin.changmin_villager_turret.roulette.client.ClientLooks;
import changmin.changmin_villager_turret.changmin_villager_turret;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;

public class ZombieCommanderRenderer extends GeoEntityRenderer<ZombieCommanderEntity> {
    public ZombieCommanderRenderer(EntityRendererProvider.Context context) {
        super(context, new ZombieCommanderModel());
    }

    /** 악마의 룰렛에 걸려 커지거나 작아진 몹 */
    @Override
    public void render(ZombieCommanderEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        ClientLooks.scale(entity, pose);
        super.render(entity, yaw, partialTick, pose, buffers, light);
        pose.popPose();
    }

    @Override public ResourceLocation getTextureLocation(ZombieCommanderEntity instance) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "textures/entity/zombie_commander.png");
    }
}
