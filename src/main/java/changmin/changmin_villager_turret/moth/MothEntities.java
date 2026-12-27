package changmin.changmin_villager_turret.moth;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class MothEntities {

    public static final RegistryObject<EntityType<MothWitchEntity>> MOTH_WITCH = register("moth_witch",
            EntityType.Builder.<MothWitchEntity>of(MothWitchEntity::new, MobCategory.MISC)
                    .sized(0.7F, 1.95F).clientTrackingRange(8).updateInterval(1).fireImmune());

    /** 날아가는 빛나방 */
    public static final RegistryObject<EntityType<MothShotEntity>> SHOT = register("moth_light",
            EntityType.Builder.<MothShotEntity>of(MothShotEntity::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(1).noSave().noSummon());

    public static final RegistryObject<EntityType<MothLanternEntity>> LANTERN = register("moth_lantern",
            EntityType.Builder.<MothLanternEntity>of(MothLanternEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.9F).clientTrackingRange(8).noSave().noSummon().fireImmune());

    public static final RegistryObject<EntityType<MothCocoonEntity>> COCOON = register("moth_cocoon",
            EntityType.Builder.<MothCocoonEntity>of(MothCocoonEntity::new, MobCategory.MISC)
                    .sized(1.0F, 2.0F).clientTrackingRange(8).updateInterval(1).noSave().noSummon().fireImmune());

    public static final RegistryObject<EntityType<MothMoonEntity>> MOON = register("moth_moon",
            EntityType.Builder.<MothMoonEntity>of(MothMoonEntity::new, MobCategory.MISC)
                    .sized(2.0F, 2.0F).clientTrackingRange(10).noSave().noSummon().fireImmune());

    public static final RegistryObject<EntityType<MothChainEntity>> CHAIN = register("moth_chain",
            EntityType.Builder.<MothChainEntity>of(MothChainEntity::new, MobCategory.MISC)
                    .sized(0.8F, 1.8F).clientTrackingRange(8).updateInterval(1).noSave().noSummon().fireImmune());

    /** 잠가루가 퍼지는 모습과, 잠든 적 위의 초승달 */
    public static final RegistryObject<EntityType<MothPowderEntity>> POWDER = register("moth_powder",
            EntityType.Builder.<MothPowderEntity>of(MothPowderEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F).clientTrackingRange(8).noSave().noSummon().fireImmune());

    public static final RegistryObject<EntityType<MothDreamEntity>> DREAM = register("moth_dream",
            EntityType.Builder.<MothDreamEntity>of(MothDreamEntity::new, MobCategory.MISC)
                    .sized(0.6F, 0.6F).clientTrackingRange(8).updateInterval(1).noSave().noSummon().fireImmune());

    private MothEntities() {}

    private static <T extends Entity> RegistryObject<EntityType<T>> register(String name, EntityType.Builder<T> builder) {
        return MothModule.ENTITY_TYPES.register(name, () -> builder.build(name));
    }

    static void init() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(MOTH_WITCH.get(), MothWitchEntity.createAttributes().build());
    }
}
