package changmin.changmin_villager_turret.feature.zombie.healer_zombie;

import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class HealerZombieRenderer extends UnitGeoRenderer<HealerZombieEntity> {
    public HealerZombieRenderer(EntityRendererProvider.Context context) {
        super(context, entity -> entity.isFemale() ? "healer_zombie_f" : "healer_zombie", 0.5F);
    }
}
