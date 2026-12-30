package changmin.changmin_villager_turret.queen;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** 황금 여왕의 업그레이드. 이름과 설명은 changmin_villager_turret.upgrade.golden_queen.(id) 입니다. */
public enum QueenUpgrade {
    DAMAGE("damage", 0, QueenItems.TOKEN_LOW, Items.IRON_INGOT),
    RELOAD("reload", 8, QueenItems.TOKEN_LOW, Items.IRON_INGOT),
    HEALTH("health", 0, QueenItems.TOKEN_LOW, Items.IRON_INGOT),
    GOLD("gold", 3, QueenItems.TOKEN_MID, Items.GOLD_INGOT),
    BRIBE("bribe", 6, QueenItems.TOKEN_MID, Items.GOLD_INGOT),
    VAULT("vault", 0, QueenItems.TOKEN_HIGH, Items.EMERALD),
    GUARD("guard", 0, QueenItems.TOKEN_HIGH, Items.EMERALD);

    private static final String KEY = "changmin_villager_turret.upgrade.golden_queen.";
    private static final int TITLE_COLOR = 0xFFD75E;

    public final String id;
    /** 0이면 한도 없음 */
    public final int max;
    private final Supplier<Item> token;
    private final Item material;

    QueenUpgrade(String id, int max, Supplier<Item> token, Item material) {
        this.id = id;
        this.max = max;
        this.token = token;
        this.material = material;
    }

    @Nullable
    static QueenUpgrade byId(String id) {
        for (QueenUpgrade upgrade : values()) if (upgrade.id.equals(id)) return upgrade;
        return null;
    }

    boolean canBuy(GoldenQueenEntity queen) {
        return (this.max == 0 || queen.upgrade(this) < this.max) && (this != GUARD || queen.getTurretLevel() >= QueenConfig.GUARD_LEVEL.get());
    }

    /** 토큰 거래를 먼저, 재료 거래를 뒤에 놓습니다. 살 수 없는 것은 품절로 보입니다. */
    static MerchantOffers offers(GoldenQueenEntity queen) {
        MerchantOffers offers = new MerchantOffers();
        for (QueenUpgrade upgrade : values()) offers.add(upgrade.offer(queen, upgrade.token.get()));
        for (QueenUpgrade upgrade : values()) offers.add(upgrade.offer(queen, upgrade.material));
        return offers;
    }

    private MerchantOffer offer(GoldenQueenEntity queen, Item cost) {
        ItemStack receipt = TurretTradeUtil.upgradeReceipt(Items.PAPER, queen, this.id, TurretTradeUtil.tr(KEY + this.id), TITLE_COLOR,
                TurretTradeUtil.line(TurretTradeUtil.applyNow(), TurretTradeUtil.GREEN),
                TurretTradeUtil.line(TurretTradeUtil.tr(KEY + this.id + ".desc"), TurretTradeUtil.YELLOW));
        MerchantOffer offer = new MerchantOffer(new ItemStack(cost), receipt, 15, 2, 0.05F);
        if (!canBuy(queen)) offer.setToOutOfStock();
        return offer;
    }
}
