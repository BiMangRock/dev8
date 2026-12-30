package changmin.changmin_villager_turret.screens.menu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.ArrayList;
import java.util.List;

/** 가방에서 재료를 세고 냅니다. 화면은 세기만 하고, 내는 것은 서버에서만 합니다. */
public final class Payment {

    private Payment() {}

    public static int count(Player player, Item item) {
        Inventory inventory = player.getInventory();
        int total = 0;
        for (ItemStack stack : inventory.items) if (stack.is(item)) total += stack.getCount();
        for (ItemStack stack : inventory.offhand) if (stack.is(item)) total += stack.getCount();
        return total;
    }

    public static boolean canPay(Player player, List<ItemStack> cost, int times) {
        if (player.getAbilities().instabuild) return true;
        return cost.stream().allMatch(stack -> count(player, stack.getItem()) >= stack.getCount() * times);
    }

    /** @return 모두 냈으면 true. 하나라도 모자라면 아무것도 빼지 않습니다. */
    public static boolean pay(Player player, List<ItemStack> cost, int times) {
        if (!canPay(player, cost, times)) return false;
        if (player.getAbilities().instabuild) return true;
        for (ItemStack stack : cost) {
            Item item = stack.getItem();
            player.getInventory().clearOrCountMatchingItems(s -> s.is(item), stack.getCount() * times, player.inventoryMenu.getCraftSlots());
        }
        return true;
    }

    /**
     * 재료를 내고 받은 물건이 모두 가방에 들어가는 가장 많은 횟수 (limit까지). 재료를 다 내서 비는 칸도 셉니다.
     * 가진 재료가 limit번만큼 있다고 보고 셉니다.
     */
    public static int fitting(Player player, List<ItemStack> cost, ItemStack result, int limit) {
        for (int times = limit; times > 0; times--) if (fits(player, cost, result, times)) return times;
        return 0;
    }

    private static boolean fits(Player player, List<ItemStack> cost, ItemStack result, int times) {
        boolean free = player.getAbilities().instabuild;
        int[] owed = cost.stream().mapToInt(stack -> free ? 0 : stack.getCount() * times).toArray();
        long left = (long) result.getCount() * times;
        for (ItemStack stack : player.getInventory().items) {
            int count = stack.getCount();
            for (int i = 0; i < owed.length; i++) {
                if (!stack.is(cost.get(i).getItem())) continue;
                int paid = Math.min(count, owed[i]);
                owed[i] -= paid;
                count -= paid;
            }
            if (count == 0) left -= result.getMaxStackSize();
            else if (ItemStack.isSameItemSameTags(stack, result)) left -= Math.max(0, stack.getMaxStackSize() - count);
            if (left <= 0) return true;
        }
        return false;
    }

    /** 거래에 드는 재료 (한 가지 또는 두 가지) */
    public static List<ItemStack> costOf(MerchantOffer offer) {
        List<ItemStack> cost = new ArrayList<>();
        cost.add(offer.getCostA());
        if (!offer.getCostB().isEmpty()) cost.add(offer.getCostB());
        return cost;
    }
}
