package changmin.changmin_villager_turret.seolya;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SeolyaEntities {

    public static final RegistryObject<EntityType<SeolyaEntity>> SEOLYA = SeolyaModule.ENTITY_TYPES.register("seolya",
            () -> EntityType.Builder.<SeolyaEntity>of(SeolyaEntity::new, MobCategory.MISC)
                    .sized(0.7F, 1.95F).clientTrackingRange(8).updateInterval(1).fireImmune().build("seolya"));

    private SeolyaEntities() {}

    static void init() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(SEOLYA.get(), SeolyaEntity.createAttributes().build());
    }
}
