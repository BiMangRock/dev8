package changmin.changmin_villager_turret.potions;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.potions.net.PotionsNetwork;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

/** 터렛 강화 물약 6종. 이 묶음의 등록과 설정은 모두 이 패키지 안에서 합니다. */
public final class PotionsModule {

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, changmin_villager_turret.MODID);

    private static final Map<PotionKind, RegistryObject<Item>> POTIONS = new EnumMap<>(PotionKind.class);

    static {
        for (PotionKind kind : PotionKind.values()) {
            POTIONS.put(kind, ITEMS.register(kind.itemName(),
                    () -> new TurretPotionItem(kind, new Item.Properties().stacksTo(16).rarity(Rarity.RARE).tab(CreativeModeTab.TAB_BREWING))));
        }
    }

    private PotionsModule() {}

    public static Item item(PotionKind kind) {
        return POTIONS.get(kind).get();
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        PotionsNetwork.register();
        // serverconfig/changmin_villager_turret-potions.toml 로 저장됩니다.
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, PotionsConfig.SPEC, changmin_villager_turret.MODID + "-potions.toml");
    }
}
