package changmin.changmin_villager_turret.registry;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.zombie.RetiredMobs;
import changmin.changmin_villager_turret.rewards.RewardsModule;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.stream.Collectors;

/** 크리에이티브 창의 탭 두 개. 새 아이템은 등록만 하면 저절로 들어갑니다. */
public final class ModTabs {

    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, changmin_villager_turret.MODID);

    /** 발전과제 창에 그림으로만 쓰는 아이템 */
    private static final String PICTURE_ONLY = "adv_";

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.changmin_villager_turret"))
            .icon(() -> new ItemStack(ModItems.VILLAGER_TURRET_SPAWN_EGG.get()))
            .displayItems((parameters, output) -> mainItems().forEach(output::accept))
            .build());

    public static final RegistryObject<CreativeModeTab> REWARDS = TABS.register("rewards", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.changmin_villager_turret.rewards"))
            .icon(() -> new ItemStack(RewardsModule.GOLDEN_KEY.get()))
            .withTabsBefore(MAIN.getId())
            .displayItems((parameters, output) -> RewardsModule.ITEMS.getEntries().forEach(item -> output.accept(item.get())))
            .build());

    private ModTabs() {}

    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }

    private static List<Item> mainItems() {
        var rewards = RewardsModule.ITEMS.getEntries().stream().map(RegistryObject::get).collect(Collectors.toSet());
        return ForgeRegistries.ITEMS.getEntries().stream()
                .filter(entry -> entry.getKey().location().getNamespace().equals(changmin_villager_turret.MODID)
                        && !entry.getKey().location().getPath().startsWith(PICTURE_ONLY))
                .map(java.util.Map.Entry::getValue)
                .filter(item -> !rewards.contains(item) && !(item instanceof SpawnEggItem egg && RetiredMobs.isRetired(egg.getType(null))))
                .toList();
    }
}
