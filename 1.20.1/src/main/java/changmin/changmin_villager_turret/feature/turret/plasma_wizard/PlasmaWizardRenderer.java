package changmin.changmin_villager_turret.feature.turret.plasma_wizard;

import changmin.changmin_villager_turret.client.TurretPlate;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;

public class PlasmaWizardRenderer extends UnitGeoRenderer<PlasmaWizardEntity> {

    private static final int COLOR = 0xD58CFF;

    public PlasmaWizardRenderer(EntityRendererProvider.Context context) {
        super(context, "plasma_wizard", 0.5F);
    }

    @Override
    public boolean shouldShowName(PlasmaWizardEntity entity) {
        return entity.isAlive();
    }

    @Override
    protected void renderNameTag(PlasmaWizardEntity entity, Component displayName, PoseStack pose, MultiBufferSource buffer, int light) {
        TurretPlate.draw(entity, this.modelHeight(entity), this.entityRenderDispatcher, this.getFont(), pose, buffer, skill(entity), false);
    }

    private static TurretPlate.Skill skill(PlasmaWizardEntity entity) {
        int left = (int) entity.getCurrentCooldown();
        return left <= 0 ? TurretPlate.Skill.ready(COLOR) : TurretPlate.Skill.waiting(left, 1.0F - left / (float) Math.max(1, entity.getCalculatedCooldown()), COLOR);
    }
}
