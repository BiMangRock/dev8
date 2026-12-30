package changmin.changmin_villager_turret.crane;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CraneEntities {

    public static final RegistryObject<EntityType<CloudCraneEntity>> CLOUD_CRANE = CraneModule.ENTITY_TYPES.register("cloud_crane",
            () -> EntityType.Builder.<CloudCraneEntity>of(CloudCraneEntity::new, MobCategory.MISC)
                    .sized(0.7F, 1.95F).clientTrackingRange(8).updateInterval(1).fireImmune().build("cloud_crane"));

    private CraneEntities() {}

    static void init() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(CLOUD_CRANE.get(), CloudCraneEntity.createAttributes().build());
    }
}
