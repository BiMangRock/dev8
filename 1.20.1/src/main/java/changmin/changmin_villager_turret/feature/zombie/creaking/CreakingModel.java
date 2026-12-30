package changmin.changmin_villager_turret.feature.zombie.creaking;

import changmin.changmin_villager_turret.changmin_villager_turret;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class CreakingModel extends GeoModel<CreakingEntity> {
    @Override
    public ResourceLocation getModelResource(CreakingEntity object) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "geo/creaking.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(CreakingEntity object) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "textures/entity/creaking.png");
    }

    @Override
    public ResourceLocation getAnimationResource(CreakingEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "animations/creaking.animation.json");
    }
}