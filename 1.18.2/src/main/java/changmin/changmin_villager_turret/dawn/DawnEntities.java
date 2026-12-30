package changmin.changmin_villager_turret.dawn;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class DawnEntities {

    public static final RegistryObject<EntityType<DawnMageEntity>> DAWN_MAGE = DawnModule.ENTITY_TYPES.register("dawn_mage",
            () -> EntityType.Builder.<DawnMageEntity>of(DawnMageEntity::new, MobCategory.MISC)
                    .sized(0.7F, 1.95F).clientTrackingRange(8).updateInterval(1).fireImmune().build("dawn_mage"));

    private DawnEntities() {}

    static void init() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(DAWN_MAGE.get(), DawnMageEntity.createAttributes().build());
    }
}
