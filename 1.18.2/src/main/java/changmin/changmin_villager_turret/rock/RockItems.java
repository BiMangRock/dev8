package changmin.changmin_villager_turret.rock;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.RegistryObject;

public final class RockItems {

    public static final RegistryObject<Item> EGG = RockModule.ITEMS.register("rock_kid_egg",
            () -> new ForgeSpawnEggItem(RockEntities.ROCK_KID, 0xFFFFFF, 0xFFFFFF, new Item.Properties().rarity(Rarity.EPIC).tab(CreativeModeTab.TAB_MISC)));

    public static final RegistryObject<Item> TOKEN_LOW = token("low");
    public static final RegistryObject<Item> TOKEN_MID = token("mid");
    public static final RegistryObject<Item> TOKEN_HIGH = token("high");

    private RockItems() {}

    private static RegistryObject<Item> token(String grade) {
        return RockModule.ITEMS.register("rock_kid_point_token_" + grade, () -> new Item(new Item.Properties().tab(CreativeModeTab.TAB_MISC)));
    }

    static void init() {}
}
