package changmin.changmin_villager_turret.feature.zombie.zombie_commander;

import changmin.changmin_villager_turret.changmin_villager_turret;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class ZombieCommanderModel extends GeoModel<ZombieCommanderEntity> {
    @Override
    public ResourceLocation getModelResource(ZombieCommanderEntity object) {
        // 파일 이름을 zombie_commander.geo.json으로 저장하세요.
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "geo/zombie_commander.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(ZombieCommanderEntity object) {
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "textures/entity/zombie_commander.png");
    }

    @Override
    public ResourceLocation getAnimationResource(ZombieCommanderEntity animatable) {
        // 파일 이름을 zombie_commander.animation.json으로 저장하세요.
        return ResourceLocation.fromNamespaceAndPath(changmin_villager_turret.MODID, "animations/zombie_commander.animation.json");
    }
}