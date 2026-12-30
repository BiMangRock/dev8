package changmin.changmin_villager_turret.tide;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class TideEntities {

    public static final RegistryObject<EntityType<TideAnchorEntity>> TIDE_ANCHOR = TideModule.ENTITY_TYPES.register("tide_anchor",
            () -> EntityType.Builder.<TideAnchorEntity>of(TideAnchorEntity::new, MobCategory.MISC)
                    .sized(0.7F, 1.95F).clientTrackingRange(8).updateInterval(1).fireImmune().build("tide_anchor"));

    private TideEntities() {}

    static void init() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(TIDE_ANCHOR.get(), TideAnchorEntity.createAttributes().build());
    }
}
