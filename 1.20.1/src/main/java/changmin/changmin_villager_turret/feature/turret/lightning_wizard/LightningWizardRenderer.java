package changmin.changmin_villager_turret.feature.turret.lightning_wizard;

import changmin.changmin_villager_turret.client.TurretPlate;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;

public class LightningWizardRenderer extends UnitGeoRenderer<LightningWizardEntity> {

    public LightningWizardRenderer(EntityRendererProvider.Context context) {
        super(context, "lightning_wizard", 0.5F);
    }

    @Override
    public boolean shouldShowName(LightningWizardEntity entity) {
        return entity.isAlive();
    }

    @Override
    protected void renderNameTag(LightningWizardEntity entity, Component displayName, PoseStack pose, MultiBufferSource buffer, int light) {
        TurretPlate.draw(entity, this.modelHeight(entity), this.entityRenderDispatcher, this.getFont(), pose, buffer, skill(entity), false);
    }

    private static TurretPlate.Skill skill(LightningWizardEntity entity) {
        int storm = entity.getUltActiveTime(), left = entity.getUltCooldown();
        if (storm > 0) return TurretPlate.Skill.storm(storm / (60.0F + entity.getUltDurationLevel() * 20.0F), 0x5FE4FF);
        return left <= 0 ? TurretPlate.Skill.ready(0xFFC04A) : TurretPlate.Skill.waiting(left, 1.0F - left / 1200.0F, 0xFFC04A);
    }
}
