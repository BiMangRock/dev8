package changmin.changmin_villager_turret.prism;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PrismEntities {

    public static final RegistryObject<EntityType<PrismMageEntity>> PRISM_MAGE = PrismModule.ENTITY_TYPES.register("prism_mage",
            () -> EntityType.Builder.<PrismMageEntity>of(PrismMageEntity::new, MobCategory.MISC)
                    .sized(0.7F, 2.2F).clientTrackingRange(8).updateInterval(1).fireImmune().build("prism_mage"));

    private PrismEntities() {}

    static void init() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(PRISM_MAGE.get(), PrismMageEntity.createAttributes().build());
    }
}
