package changmin.changmin_villager_turret.feature.turret.bee_summoner_turret;

import changmin.changmin_villager_turret.client.TurretPlate;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;

public class BeeSummonerTurretRenderer extends UnitGeoRenderer<BeeSummonerTurretEntity> {

    private static final int COLOR = 0xFFCC33;

    public BeeSummonerTurretRenderer(EntityRendererProvider.Context context) {
        super(context, "bee_summoner_turret", 0.5F);
    }

    @Override
    public boolean shouldShowName(BeeSummonerTurretEntity entity) {
        return entity.isAlive();
    }

    @Override
    protected void renderNameTag(BeeSummonerTurretEntity entity, Component displayName, PoseStack pose, MultiBufferSource buffer, int light) {
        TurretPlate.draw(entity, this.modelHeight(entity), this.entityRenderDispatcher, this.getFont(), pose, buffer, skill(entity), false);
    }

    private static TurretPlate.Skill skill(BeeSummonerTurretEntity entity) {
        int left = entity.getSummonCooldown();
        return left <= 0 ? TurretPlate.Skill.ready(COLOR) : TurretPlate.Skill.waiting(left, 1.0F - left / (float) Math.max(1, entity.getCalculatedCooldown()), COLOR);
    }
}
