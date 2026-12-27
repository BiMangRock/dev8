package changmin.changmin_villager_turret.genie;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.genie.net.GenieNetwork;
import changmin.changmin_villager_turret.genie.wish.TreasureCloudEntity;
import changmin.changmin_villager_turret.genie.wish.TreasureEntity;
import changmin.changmin_villager_turret.genie.wish.WishChickenEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 지니 램프와 소원. 이 묶음의 등록과 설정은 모두 이 패키지 안에서 합니다. */
public final class GenieModule {

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, changmin_villager_turret.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITIES, changmin_villager_turret.MODID);

    public static final RegistryObject<EntityType<GenieLampEntity>> LAMP = ENTITY_TYPES.register("genie_lamp",
            () -> prop(GenieLampEntity::new, 0.75F, 0.7F).build("genie_lamp"));
    public static final RegistryObject<EntityType<GenieEntity>> GENIE = ENTITY_TYPES.register("genie",
            () -> prop(GenieEntity::new, 0.9F, 2.7F).noSave().build("genie"));
    public static final RegistryObject<EntityType<GeniePropEntity>> PROP = ENTITY_TYPES.register("genie_prop",
            () -> prop(GeniePropEntity::new, 0.5F, 0.5F).noSave().build("genie_prop"));
    public static final RegistryObject<EntityType<TreasureEntity>> TREASURE = ENTITY_TYPES.register("genie_treasure",
            () -> prop(TreasureEntity::new, 0.25F, 0.25F).updateInterval(20).build("genie_treasure"));
    public static final RegistryObject<EntityType<TreasureCloudEntity>> CLOUD = ENTITY_TYPES.register("genie_rain_cloud",
            () -> prop(TreasureCloudEntity::new, 4.0F, 1.0F).build("genie_rain_cloud"));
    public static final RegistryObject<EntityType<WishChickenEntity>> CHICKEN = ENTITY_TYPES.register("wish_chicken",
            () -> EntityType.Builder.of(WishChickenEntity::new, MobCategory.MONSTER).sized(0.5F, 0.9F).build("wish_chicken"));

    public static final RegistryObject<Item> LAMP_ITEM = ITEMS.register("genie_lamp",
            () -> new GenieLampItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).tab(CreativeModeTab.TAB_MISC)));

    private GenieModule() {}

    private static <T extends Entity> EntityType.Builder<T> prop(EntityType.EntityFactory<T> factory, float width, float height) {
        return EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height).fireImmune().clientTrackingRange(8);
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        ENTITY_TYPES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) ->
                event.put(CHICKEN.get(), WishChickenEntity.createAttributes().build()));
        // serverconfig/changmin_villager_turret-genie.toml 로 저장됩니다.
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, GenieConfig.SPEC, changmin_villager_turret.MODID + "-genie.toml");
        GenieNetwork.register();
    }
}
