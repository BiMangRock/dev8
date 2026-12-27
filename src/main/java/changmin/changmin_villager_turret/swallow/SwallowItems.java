package changmin.changmin_villager_turret.swallow;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.RegistryObject;

public final class SwallowItems {

    public static final RegistryObject<Item> EGG = SwallowModule.ITEMS.register("night_swallow_egg",
            () -> new ForgeSpawnEggItem(SwallowEntities.NIGHT_SWALLOW, 0xFFFFFF, 0xFFFFFF, new Item.Properties().rarity(Rarity.EPIC).tab(CreativeModeTab.TAB_MISC)));

    public static final RegistryObject<Item> TOKEN_LOW = token("low");
    public static final RegistryObject<Item> TOKEN_MID = token("mid");
    public static final RegistryObject<Item> TOKEN_HIGH = token("high");

    private SwallowItems() {}

    private static RegistryObject<Item> token(String grade) {
        return SwallowModule.ITEMS.register("night_swallow_point_token_" + grade, () -> new Item(new Item.Properties().tab(CreativeModeTab.TAB_MISC)));
    }

    static void init() {}
}
