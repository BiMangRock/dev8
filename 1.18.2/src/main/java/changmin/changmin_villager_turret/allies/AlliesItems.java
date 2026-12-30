package changmin.changmin_villager_turret.allies;

import changmin.changmin_villager_turret.allies.staff.GoldenStaffItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.RegistryObject;

public final class AlliesItems {

    public static final RegistryObject<GoldenStaffItem> GOLDEN_STAFF = AlliesModule.ITEMS.register("golden_staff",
            () -> new GoldenStaffItem(new Item.Properties().durability(128).rarity(Rarity.RARE).tab(CreativeModeTab.TAB_MISC)));

    /** 황금 박쥐 알. 놓으면 횃대와 함께 박쥐가 나오고, 거두면 다시 이 알이 됩니다. */
    public static final RegistryObject<Item> GOLDEN_BAT_EGG = AlliesModule.ITEMS.register("golden_bat_egg",
            () -> new ForgeSpawnEggItem(AlliesEntities.GOLDEN_BAT, 0xFFFFFF, 0xFFFFFF, new Item.Properties().rarity(Rarity.EPIC).tab(CreativeModeTab.TAB_MISC)));

    public static final RegistryObject<Item> BAT_TOKEN_LOW = token("low");
    public static final RegistryObject<Item> BAT_TOKEN_MID = token("mid");
    public static final RegistryObject<Item> BAT_TOKEN_HIGH = token("high");

    private static RegistryObject<Item> token(String tier) {
        return AlliesModule.ITEMS.register("golden_bat_point_token_" + tier, () -> new Item(new Item.Properties().tab(CreativeModeTab.TAB_MISC)));
    }

    private AlliesItems() {}

    static void init() {}
}
