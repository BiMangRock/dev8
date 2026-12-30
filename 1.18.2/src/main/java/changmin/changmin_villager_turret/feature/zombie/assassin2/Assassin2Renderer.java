package changmin.changmin_villager_turret.feature.zombie.assassin2;

import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;

import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class Assassin2Renderer extends UnitGeoRenderer<Assassin2Entity> {

    public Assassin2Renderer(EntityRendererProvider.Context context) {
        super(context, "assassin2", 0.5F);
    }
}
