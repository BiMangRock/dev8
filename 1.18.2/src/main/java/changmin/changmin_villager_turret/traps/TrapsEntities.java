package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class TrapsEntities {

    /** 돌골렘의 몸집. 모델도 이 배율로 그립니다. */
    public static final float[] GOLEM_SIZE = {0.62F, 0.76F, 0.9F, 1.06F};

    public static final Map<TrapKind, RegistryObject<? extends EntityType<?>>> TRAPS = new EnumMap<>(TrapKind.class);
    public static final RegistryObject<EntityType<DecoyDummyEntity>> DUMMY = register(TrapKind.DUMMY.id,
            EntityType.Builder.<DecoyDummyEntity>of(DecoyDummyEntity::new, MobCategory.MISC).sized(0.6F, 1.65F).clientTrackingRange(8));

    static {
        trap(TrapKind.SPIKE, SpikeTrap::new, 0.95F, 0.3F);
        trap(TrapKind.STICKY, StickyTrap::new, 1.0F, 0.3F);
        trap(TrapKind.BARREL, BombBarrel::new, 0.8F, 1.1F);
        trap(TrapKind.SPRING, SpringPad::new, 0.9F, 0.4F);
        trap(TrapKind.BOULDER, BoulderRamp::new, 1.2F, 1.0F);
        trap(TrapKind.PLANT, SnapPlant::new, 0.9F, 1.5F);
        TRAPS.put(TrapKind.DUMMY, DUMMY);
    }

    public static final RegistryObject<EntityType<TrapBoulderEntity>> BOULDER = register("trap_boulder", prop(TrapBoulderEntity::new, 1.3F, 1.3F));
    public static final RegistryObject<EntityType<ThrownTrapEntity>> THROWN = register("thrown_trap", prop(ThrownTrapEntity::new, 0.6F, 0.6F));
    public static final RegistryObject<EntityType<FlareEntity>> FLARE = register("signal_flare", prop(FlareEntity::new, 0.4F, 0.4F));
    public static final RegistryObject<EntityType<ArrowRainEntity>> ARROW_RAIN = register("signal_arrow_rain", prop(ArrowRainEntity::new, 1.0F, 1.0F));
    public static final RegistryObject<EntityType<RepairKitEntity>> REPAIR_KIT = register("repair_kit", prop(RepairKitEntity::new, 0.8F, 0.6F));
    public static final RegistryObject<EntityType<MysteryEggEntity>> MYSTERY_EGG = register("mystery_egg", prop(MysteryEggEntity::new, 0.8F, 1.0F));

    public static final RegistryObject<EntityType<TrapTurretEntity>> TRAP_TURRET = register("trap_turret",
            EntityType.Builder.of(TrapTurretEntity::new, MobCategory.MISC).sized(0.6F, 1.95F).clientTrackingRange(8));

    /** 돌골렘 1~4등급 */
    public static final List<RegistryObject<EntityType<StoneGolemEntity>>> GOLEMS;

    static {
        List<RegistryObject<EntityType<StoneGolemEntity>>> golems = new ArrayList<>();
        for (int i = 0; i < StoneGolemEntity.TIERS; i++) {
            int tier = i + 1;
            golems.add(register("stone_golem_" + tier, EntityType.Builder.<StoneGolemEntity>of((type, level) -> new StoneGolemEntity(type, level, tier), MobCategory.MISC)
                    .sized(1.4F * GOLEM_SIZE[i], 2.7F * GOLEM_SIZE[i]).clientTrackingRange(10).fireImmune()));
        }
        GOLEMS = List.copyOf(golems);
    }

    private TrapsEntities() {}

    private static <T extends Trap> void trap(TrapKind kind, EntityType.EntityFactory<T> factory, float width, float height) {
        TRAPS.put(kind, register(kind.id, EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height).clientTrackingRange(8).updateInterval(2).fireImmune()));
    }

    /** 잠깐 나타났다 사라지는 것 */
    private static <T extends Entity> EntityType.Builder<T> prop(EntityType.EntityFactory<T> factory, float width, float height) {
        return EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height).clientTrackingRange(8).updateInterval(1).noSave().noSummon().fireImmune();
    }

    private static <T extends Entity> RegistryObject<EntityType<T>> register(String name, EntityType.Builder<T> builder) {
        return TrapsModule.ENTITY_TYPES.register(name, () -> builder.build(name));
    }

    static void init() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(DUMMY.get(), DecoyDummyEntity.createAttributes().build());
        event.put(TRAP_TURRET.get(), TrapTurretEntity.createAttributes().build());
        GOLEMS.forEach(golem -> event.put(golem.get(), IronGolem.createAttributes().build()));
    }
}
