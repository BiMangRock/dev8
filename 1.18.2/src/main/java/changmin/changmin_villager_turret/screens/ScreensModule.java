package changmin.changmin_villager_turret.screens;

import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.api.UnitVoice;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.screens.flag.AttackMarkEntity;
import changmin.changmin_villager_turret.screens.flag.CommandFlagEntity;
import changmin.changmin_villager_turret.screens.flag.CommandFlagItem;
import changmin.changmin_villager_turret.screens.flag.RallyMarkerEntity;
import changmin.changmin_villager_turret.screens.menu.ShopMenu;
import changmin.changmin_villager_turret.screens.menu.UpgradeMenu;
import changmin.changmin_villager_turret.screens.net.ScreensNetwork;
import changmin.changmin_villager_turret.screens.pad.WavePadEntity;
import changmin.changmin_villager_turret.screens.pad.WavePadItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** 상점과 업그레이드 창, 전투 현황판, 시작 발판, 지휘 깃발, 소리. 이 묶음의 등록과 설정은 모두 이 패키지 안에서 합니다. */
public final class ScreensModule {

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, changmin_villager_turret.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, changmin_villager_turret.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITIES, changmin_villager_turret.MODID);

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.CONTAINERS, changmin_villager_turret.MODID);

    public static final RegistryObject<EntityType<WavePadEntity>> WAVE_PAD = prop("wave_pad", WavePadEntity::new, 2.6F, 0.28F);
    public static final RegistryObject<EntityType<CommandFlagEntity>> COMMAND_FLAG = prop("command_flag", CommandFlagEntity::new, 0.4F, 3.0F);
    public static final RegistryObject<EntityType<RallyMarkerEntity>> RALLY_MARKER = prop("rally_marker", RallyMarkerEntity::new, 2.0F, 0.2F);
    public static final RegistryObject<EntityType<AttackMarkEntity>> ATTACK_MARK = prop("attack_mark", AttackMarkEntity::new, 1.0F, 3.0F);

    public static final RegistryObject<Item> WAVE_START_PAD = ITEMS.register("wave_start_pad",
            () -> new WavePadItem(new Item.Properties().stacksTo(16).tab(CreativeModeTab.TAB_MISC)));
    public static final RegistryObject<Item> COMMAND_FLAG_ITEM = ITEMS.register("command_flag",
            () -> new CommandFlagItem(new Item.Properties().stacksTo(1).tab(CreativeModeTab.TAB_MISC)));

    public static final RegistryObject<MenuType<UpgradeMenu>> UPGRADE_MENU = MENUS.register("upgrade", () -> IForgeMenuType.create(UpgradeMenu::fromNetwork));

    public static final RegistryObject<MenuType<ShopMenu>> SHOP_MENU = MENUS.register("shop", () -> IForgeMenuType.create(ShopMenu::fromNetwork));

    private ScreensModule() {}

    private static <T extends Entity> RegistryObject<EntityType<T>> prop(String name, EntityType.EntityFactory<T> factory, float width, float height) {
        return ENTITY_TYPES.register(name, () -> EntityType.Builder.of(factory, MobCategory.MISC)
                .sized(width, height).fireImmune().clientTrackingRange(8).build(name));
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITY_TYPES.register(modBus);
        MENUS.register(modBus);
        HeroSounds.init();
        UnitVoice.init();
        ModSounds.SOUNDS.register(modBus);
        registerConfig(ScreensConfig.SPEC);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ModLoadingContext.get().registerConfig(
                ModConfig.Type.CLIENT, ScreensClientConfig.SPEC, changmin_villager_turret.MODID + "-screens-client.toml"));
        ScreensNetwork.register();
    }

    /** serverconfig/changmin_villager_turret-screens.toml 로 저장됩니다. */
    private static void registerConfig(ForgeConfigSpec spec) {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, spec, changmin_villager_turret.MODID + "-screens.toml");
    }
}
