package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** 함정 터렛의 업그레이드. 이름과 설명은 changmin_villager_turret.upgrade.trap_turret.(id) 입니다. */
public enum TrapUpgrade {
    SHARP("sharp", 0, TrapsItems.TOKEN_LOW, Items.IRON_INGOT),
    HEALTH("health", 0, TrapsItems.TOKEN_LOW, Items.IRON_INGOT),
    QUICK("quick", 6, TrapsItems.TOKEN_MID, Items.GOLD_INGOT),
    MORE("more", 6, TrapsItems.TOKEN_MID, Items.GOLD_INGOT),
    REACH("reach", 2, TrapsItems.TOKEN_MID, Items.GOLD_INGOT),
    FINE("fine", 5, TrapsItems.TOKEN_HIGH, Items.EMERALD);

    private static final String KEY = "changmin_villager_turret.upgrade.trap_turret.";
    static final int TITLE_COLOR = 0xE8A050;

    public final String id;
    /** 0이면 한도 없음 */
    public final int max;
    private final Supplier<Item> token;
    private final Item material;

    TrapUpgrade(String id, int max, Supplier<Item> token, Item material) {
        this.id = id;
        this.max = max;
        this.token = token;
        this.material = material;
    }

    @Nullable
    static TrapUpgrade byId(String id) {
        for (TrapUpgrade upgrade : values()) if (upgrade.id.equals(id)) return upgrade;
        return null;
    }

    boolean canBuy(TrapTurretEntity turret) {
        return this.max == 0 || turret.upgrade(this) < this.max;
    }

    /** 토큰 거래를 먼저, 재료 거래를 뒤에 놓습니다. 살 수 없는 것은 품절로 보입니다. */
    static MerchantOffers offers(TrapTurretEntity turret) {
        MerchantOffers offers = new MerchantOffers();
        for (TrapUpgrade upgrade : values()) offers.add(upgrade.offer(turret, upgrade.token.get()));
        for (TrapUpgrade upgrade : values()) offers.add(upgrade.offer(turret, upgrade.material));
        return offers;
    }

    private MerchantOffer offer(TrapTurretEntity turret, Item cost) {
        ItemStack receipt = TurretTradeUtil.upgradeReceipt(Items.PAPER, turret, this.id, TurretTradeUtil.tr(KEY + this.id), TITLE_COLOR,
                TurretTradeUtil.line(TurretTradeUtil.applyNow(), TurretTradeUtil.GREEN),
                TurretTradeUtil.line(TurretTradeUtil.tr(KEY + this.id + ".desc"), TurretTradeUtil.YELLOW));
        MerchantOffer offer = new MerchantOffer(new ItemStack(cost), receipt, 15, 2, 0.05F);
        if (!canBuy(turret)) offer.setToOutOfStock();
        return offer;
    }
}
