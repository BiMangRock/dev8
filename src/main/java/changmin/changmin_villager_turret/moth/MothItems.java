package changmin.changmin_villager_turret.moth;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.RegistryObject;

public final class MothItems {

    public static final RegistryObject<Item> EGG = MothModule.ITEMS.register("moth_witch_egg",
            () -> new ForgeSpawnEggItem(MothEntities.MOTH_WITCH, 0xFFFFFF, 0xFFFFFF, new Item.Properties().rarity(Rarity.EPIC).tab(CreativeModeTab.TAB_MISC)));

    public static final RegistryObject<Item> TOKEN_LOW = token("low");
    public static final RegistryObject<Item> TOKEN_MID = token("mid");
    public static final RegistryObject<Item> TOKEN_HIGH = token("high");

    private MothItems() {}

    private static RegistryObject<Item> token(String grade) {
        return MothModule.ITEMS.register("moth_witch_point_token_" + grade, () -> new Item(new Item.Properties().tab(CreativeModeTab.TAB_MISC)));
    }

    static void init() {}
}
