package changmin.changmin_villager_turret.banners;

import changmin.changmin_villager_turret.banners.area.AreaBlocks;
import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

/** 보상 배너 9종. 이 묶음의 등록과 설정은 모두 이 패키지 안에서 합니다. */
public final class BannersModule {

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, changmin_villager_turret.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, changmin_villager_turret.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITIES, changmin_villager_turret.MODID);

    public static final RegistryObject<EntityType<BannerEntity>> REWARD_BANNER = ENTITY_TYPES.register("reward_banner",
            () -> EntityType.Builder.<BannerEntity>of(BannerEntity::new, MobCategory.MISC)
                    .sized(0.9F, 2.6F).fireImmune().clientTrackingRange(8).updateInterval(20).build("reward_banner"));

    private static final Map<BannerKind, RegistryObject<Item>> BANNERS = new EnumMap<>(BannerKind.class);

    static {
        for (BannerKind kind : BannerKind.values()) {
            BANNERS.put(kind, ITEMS.register(kind.itemName(),
                    () -> new BannerItem(kind, new Item.Properties().fireResistant().tab(CreativeModeTab.TAB_MISC))));
        }
    }

    private BannersModule() {}

    public static Item item(BannerKind kind) {
        return BANNERS.get(kind).get();
    }

    public static void init(IEventBus modBus) {
        AreaBlocks.init();
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITY_TYPES.register(modBus);
        // serverconfig/changmin_villager_turret-banners.toml 로 저장됩니다.
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, BannersConfig.SPEC, changmin_villager_turret.MODID + "-banners.toml");
    }
}
