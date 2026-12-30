package changmin.changmin_villager_turret.swallow;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SwallowEntities {

    public static final RegistryObject<EntityType<NightSwallowEntity>> NIGHT_SWALLOW = register("night_swallow",
            EntityType.Builder.<NightSwallowEntity>of(NightSwallowEntity::new, MobCategory.MISC)
                    .sized(0.7F, 1.95F).clientTrackingRange(8).updateInterval(1).fireImmune());

    /** 던진 깃털 단검 */
    public static final RegistryObject<EntityType<FeatherKnifeEntity>> KNIFE = register("swallow_knife",
            EntityType.Builder.<FeatherKnifeEntity>of(FeatherKnifeEntity::new, MobCategory.MISC)
                    .sized(0.3F, 0.3F).clientTrackingRange(8).updateInterval(1).noSave().noSummon());

    private SwallowEntities() {}

    private static <T extends Entity> RegistryObject<EntityType<T>> register(String name, EntityType.Builder<T> builder) {
        return SwallowModule.ENTITY_TYPES.register(name, () -> builder.build(name));
    }

    static void init() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(NIGHT_SWALLOW.get(), NightSwallowEntity.createAttributes().build());
    }
}
