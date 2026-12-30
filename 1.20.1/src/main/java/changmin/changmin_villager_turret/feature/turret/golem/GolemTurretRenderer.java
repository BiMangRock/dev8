package changmin.changmin_villager_turret.feature.turret.golem;

import changmin.changmin_villager_turret.client.TurretPlate;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;

/** 철골렘 터렛과 눈골렘 터렛 공용 렌더러 */
public class GolemTurretRenderer<T extends GolemTurretEntity> extends UnitGeoRenderer<T> {

    public GolemTurretRenderer(EntityRendererProvider.Context context, String name) {
        super(context, name, 0.5F);
    }

    @Override
    public boolean shouldShowName(T entity) {
        return entity.isAlive();
    }

    @Override
    protected void renderNameTag(T entity, Component displayName, PoseStack pose, MultiBufferSource buffer, int light) {
        TurretPlate.draw(entity, this.modelHeight(entity), this.entityRenderDispatcher, this.getFont(), pose, buffer);
    }
}
