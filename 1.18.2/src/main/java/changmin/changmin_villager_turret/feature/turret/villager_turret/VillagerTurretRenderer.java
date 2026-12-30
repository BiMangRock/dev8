package changmin.changmin_villager_turret.feature.turret.villager_turret;

import changmin.changmin_villager_turret.client.TurretPlate;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;

public class VillagerTurretRenderer extends UnitGeoRenderer<VillagerTurretEntity> {

    public VillagerTurretRenderer(EntityRendererProvider.Context context) {
        super(context, "villager_turret", 0.5F);
    }

    @Override
    public boolean shouldShowName(VillagerTurretEntity entity) {
        return entity.isAlive();
    }

    @Override
    protected void renderNameTag(VillagerTurretEntity entity, Component displayName, PoseStack pose, MultiBufferSource buffer, int light) {
        TurretPlate.draw(entity, this.modelHeight(entity), this.entityRenderDispatcher, this.getFont(), pose, buffer);
    }
}
