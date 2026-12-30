package changmin.changmin_villager_turret.rock;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class RockEntities {

    public static final RegistryObject<EntityType<RockKidEntity>> ROCK_KID = register("rock_kid",
            EntityType.Builder.<RockKidEntity>of(RockKidEntity::new, MobCategory.MISC)
                    .sized(0.7F, 1.95F).clientTrackingRange(8).updateInterval(1).fireImmune());

    public static final RegistryObject<EntityType<RockStoneEntity>> STONE = register("rock_stone",
            prop(RockStoneEntity::new, 0.4F, 0.4F));

    /** 땅 튕기기로 솟은 땅 */
    public static final RegistryObject<EntityType<RockUpheavalEntity>> UPHEAVAL = register("rock_upheaval",
            prop(RockUpheavalEntity::new, 1.6F, 1.0F));

    public static final RegistryObject<EntityType<RockCairnEntity>> CAIRN = register("rock_cairn",
            prop(RockCairnEntity::new, 0.9F, 1.6F));

    public static final RegistryObject<EntityType<RockBoulderEntity>> BOULDER = register("rock_boulder",
            prop(RockBoulderEntity::new, 1.6F, 1.6F));

    public static final RegistryObject<EntityType<RockRidgeEntity>> RIDGE = register("rock_ridge",
            prop(RockRidgeEntity::new, 2.0F, 3.0F));

    private RockEntities() {}

    private static <T extends RockProp> EntityType.Builder<T> prop(EntityType.EntityFactory<T> factory, float width, float height) {
        return EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height).clientTrackingRange(8).updateInterval(1).noSave().noSummon().fireImmune();
    }

    private static <T extends Entity> RegistryObject<EntityType<T>> register(String name, EntityType.Builder<T> builder) {
        return RockModule.ENTITY_TYPES.register(name, () -> builder.build(name));
    }

    static void init() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(ROCK_KID.get(), RockKidEntity.createAttributes().build());
    }
}
