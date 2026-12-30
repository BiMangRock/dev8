package changmin.changmin_villager_turret.feature.zombie.demon1;

import changmin.changmin_villager_turret.changmin_villager_turret;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class Demon1Model extends GeoModel<Demon1Entity> {
    @Override
    public ResourceLocation getModelResource(Demon1Entity object) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "geo/demon1.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(Demon1Entity object) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "textures/entity/demon1.png");
    }

    @Override
    public ResourceLocation getAnimationResource(Demon1Entity animatable) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "animations/demon1.animation.json");
    }
}