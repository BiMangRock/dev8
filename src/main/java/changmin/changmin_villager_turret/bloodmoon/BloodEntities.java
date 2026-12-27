package changmin.changmin_villager_turret.bloodmoon;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BloodEntities {

    public static final RegistryObject<EntityType<BloodMoonEntity>> BLOOD_MOON = BloodModule.ENTITY_TYPES.register("blood_moon",
            () -> EntityType.Builder.<BloodMoonEntity>of(BloodMoonEntity::new, MobCategory.MISC)
                    .sized(0.8F, 1.95F).clientTrackingRange(8).updateInterval(1).fireImmune().build("blood_moon"));

    private BloodEntities() {}

    static void init() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(BLOOD_MOON.get(), BloodMoonEntity.createAttributes().build());
    }
}
