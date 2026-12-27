package changmin.changmin_villager_turret.screens.shop;

import changmin.changmin_villager_turret.api.BannerPower;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 할인 배너가 깎아 주는 값. 화면과 서버가 같은 셈을 합니다.
 *
 * @param share 깎는 비율 (0 이상 1 미만). 개수는 1보다 적어지지 않습니다.
 */
public record ShopSale(double share) {

    public static final ShopSale NONE = new ShopSale(0.0D);

    public ItemStack of(ItemStack cost) {
        ItemStack stack = cost.copy();
        stack.setCount(BannerPower.price(cost.getCount(), this.share));
        return stack;
    }

    public List<ItemStack> of(List<ItemStack> cost) {
        return cost.stream().map(this::of).toList();
    }

    public ShopDeal of(ShopDeal deal) {
        return new ShopDeal(deal.kind(), deal.index(), deal.price(), deal.name(), deal.result(), deal.normalCount(), of(deal.cost()), deal.normalCost(), deal.left());
    }

    /** 물물교환 값. 도로 바꿀 수 있는 거래는 깎지 않습니다. 깎으면 되풀이해서 재료를 늘릴 수 있습니다. */
    public ItemStack of(ShopCatalog.Trade trade) {
        ItemStack cost = trade.cost().get();
        ItemStack result = trade.result().get();
        boolean returns = ShopCatalog.BARTER.stream().anyMatch(back -> back.cost().get().sameItem(result) && back.result().get().sameItem(cost));
        return returns ? cost : of(cost);
    }
}
