package changmin.changmin_villager_turret.traps.client;

import changmin.changmin_villager_turret.client.TurretPlate;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.traps.TrapTurretEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;

/** 함정 터렛 */
class TrapTurretRenderer extends UnitGeoRenderer<TrapTurretEntity> {

    TrapTurretRenderer(EntityRendererProvider.Context context) {
        super(context, "trap_turret", 0.4F);
    }

    @Override
    public boolean shouldShowName(TrapTurretEntity entity) {
        return entity.isAlive();
    }

    @Override
    protected void renderNameTag(TrapTurretEntity entity, Component displayName, PoseStack pose, MultiBufferSource buffer, int light) {
        TurretPlate.draw(entity, this.modelHeight(entity), this.entityRenderDispatcher, this.getFont(), pose, buffer);
    }
}
