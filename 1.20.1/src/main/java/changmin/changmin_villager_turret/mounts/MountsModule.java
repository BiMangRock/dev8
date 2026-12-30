package changmin.changmin_villager_turret.mounts;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 힐러 영웅과 화염의 여신의 탈것(5레벨), 호위무사(10레벨). 이 묶음의 등록과 설정은 모두 이 패키지 안에서 합니다. */
public final class MountsModule {

    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, changmin_villager_turret.MODID);

    public static final RegistryObject<EntityType<HeroGuardEntity>> PETAL_FAIRY = guard(GuardKind.PETAL_FAIRY, 0.6F, 1.5F);
    public static final RegistryObject<EntityType<HeroGuardEntity>> LEAF_FAIRY = guard(GuardKind.LEAF_FAIRY, 0.6F, 1.5F);
    public static final RegistryObject<EntityType<HeroGuardEntity>> EMBER_BLADE = guard(GuardKind.EMBER_BLADE, 0.7F, 1.9F);
    public static final RegistryObject<EntityType<HeroGuardEntity>> EMBER_SHIELD = guard(GuardKind.EMBER_SHIELD, 0.7F, 1.9F);

    private MountsModule() {}

    public static void init(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
        modBus.addListener(MountsModule::registerAttributes);
        // serverconfig/changmin_villager_turret-mounts.toml 로 저장됩니다.
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, MountsConfig.SPEC, changmin_villager_turret.MODID + "-mounts.toml");
    }

    /** 호위무사는 저장하지 않습니다. 세계를 다시 열면 영웅이 새로 부르므로 둘로 늘어나지 않습니다. */
    private static RegistryObject<EntityType<HeroGuardEntity>> guard(GuardKind kind, float width, float height) {
        return ENTITY_TYPES.register(kind.id, () -> {
            EntityType.Builder<HeroGuardEntity> builder = EntityType.Builder.<HeroGuardEntity>of(
                    (type, level) -> new HeroGuardEntity(type, level, kind), MobCategory.MISC)
                    .sized(width, height).clientTrackingRange(8).updateInterval(2).noSave();
            return (kind.flies ? builder : builder.fireImmune()).build(kind.id);
        });
    }

    static EntityType<HeroGuardEntity> type(GuardKind kind) {
        return switch (kind) {
            case PETAL_FAIRY -> PETAL_FAIRY.get();
            case LEAF_FAIRY -> LEAF_FAIRY.get();
            case EMBER_BLADE -> EMBER_BLADE.get();
            case EMBER_SHIELD -> EMBER_SHIELD.get();
        };
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        for (GuardKind kind : GuardKind.values()) event.put(type(kind), HeroGuardEntity.createAttributes(kind).build());
    }
}
