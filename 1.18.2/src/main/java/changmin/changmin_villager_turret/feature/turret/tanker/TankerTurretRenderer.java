package changmin.changmin_villager_turret.feature.turret.tanker;

import changmin.changmin_villager_turret.client.TurretPlate;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;

public class TankerTurretRenderer extends UnitGeoRenderer<TankerTurretEntity> {

    public TankerTurretRenderer(EntityRendererProvider.Context context) {
        super(context, "tanker_turret", 0.5F);
    }

    @Override
    public void render(TankerTurretEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        super.render(entity, yaw, partialTick, pose, buffer, light);
        changmin.changmin_villager_turret.combat.client.TauntWard.render(entity, partialTick, pose, buffer, light);
    }

    @Override
    public boolean shouldShowName(TankerTurretEntity entity) {
        return entity.isAlive();
    }

    @Override
    protected void renderNameTag(TankerTurretEntity entity, Component displayName, PoseStack pose, MultiBufferSource buffer, int light) {
        TurretPlate.draw(entity, this.modelHeight(entity), this.entityRenderDispatcher, this.getFont(), pose, buffer, null, entity.getIsTaunting());
    }
}
