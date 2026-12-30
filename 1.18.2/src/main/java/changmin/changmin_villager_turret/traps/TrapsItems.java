package changmin.changmin_villager_turret.traps;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class TrapsItems {

    public static final Map<TrapKind, RegistryObject<Item>> TRAPS = new EnumMap<>(TrapKind.class);
    /** 돌골렘 신호탄 1~4등급 */
    public static final List<RegistryObject<Item>> GOLEM_SIGNALS;

    public static final RegistryObject<Item> ARROW_SIGNAL = register("signal_arrow", 16, p -> new ToolItem.Signal(FlareEntity.ARROWS, p));
    public static final RegistryObject<Item> REPAIR_KIT = register("repair_kit", 16, ToolItem.RepairKit::new);
    public static final RegistryObject<Item> MYSTERY_EGG = register("mystery_egg", 64, ToolItem.MysteryEgg::new);

    public static final RegistryObject<Item> TURRET_EGG = register("trap_turret_egg", 64, p -> new ForgeSpawnEggItem(TrapsEntities.TRAP_TURRET, 0xFFFFFF, 0xFFFFFF, p));
    public static final RegistryObject<Item> TOKEN_LOW = register("trap_turret_point_token_low", 64, Item::new);
    public static final RegistryObject<Item> TOKEN_MID = register("trap_turret_point_token_mid", 64, Item::new);
    public static final RegistryObject<Item> TOKEN_HIGH = register("trap_turret_point_token_high", 64, Item::new);

    static {
        for (TrapKind kind : TrapKind.values()) TRAPS.put(kind, register(kind.id, 64, p -> new TrapItem(kind, p)));
        List<RegistryObject<Item>> signals = new ArrayList<>();
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int i = 0; i < StoneGolemEntity.TIERS; i++) {
            int tier = i + 1;
            signals.add(register("signal_golem_" + tier, 16, p -> new ToolItem.Signal(tier, p.rarity(rarity[tier - 1]))));
        }
        GOLEM_SIGNALS = List.copyOf(signals);
    }

    private TrapsItems() {}

    private static RegistryObject<Item> register(String name, int stack, Function<Item.Properties, Item> item) {
        return TrapsModule.ITEMS.register(name, () -> item.apply(new Item.Properties().stacksTo(stack).tab(CreativeModeTab.TAB_MISC)));
    }

    static void init() {}
}
