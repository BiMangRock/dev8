package changmin.changmin_villager_turret.dawn;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** 여명의 업그레이드. 이름과 설명은 changmin_villager_turret.upgrade.dawn_mage.(id) 입니다. */
public enum DawnUpgrade {
    THROW("throw", 0, DawnItems.TOKEN_LOW, Items.IRON_INGOT),
    BURST("burst", 0, DawnItems.TOKEN_LOW, Items.IRON_INGOT),
    HEALTH("health", 0, DawnItems.TOKEN_LOW, Items.IRON_INGOT),
    DIAL("dial", 0, DawnItems.TOKEN_MID, Items.GOLD_INGOT),
    VEIL("veil", 0, DawnItems.TOKEN_MID, Items.GOLD_INGOT),
    LEAP("leap", 0, DawnItems.TOKEN_MID, Items.GOLD_INGOT),
    DAY("day", 0, DawnItems.TOKEN_HIGH, Items.EMERALD);

    private static final String KEY = "changmin_villager_turret.upgrade.dawn_mage.";
    static final int TITLE_COLOR = 0xFFB03A;

    public final String id;
    /** 0이면 한도 없음 */
    public final int max;
    private final Supplier<Item> token;
    private final Item material;

    DawnUpgrade(String id, int max, Supplier<Item> token, Item material) {
        this.id = id;
        this.max = max;
        this.token = token;
        this.material = material;
    }

    @Nullable
    static DawnUpgrade byId(String id) {
        for (DawnUpgrade upgrade : values()) if (upgrade.id.equals(id)) return upgrade;
        return null;
    }

    /** 그 기술을 배워야 살 수 있습니다. */
    public int needLevel() {
        return switch (this) {
            case VEIL -> DawnConfig.VEIL_LEVEL.get();
            case LEAP -> DawnConfig.LEAP_LEVEL.get();
            case DAY -> DawnConfig.DAY_LEVEL.get();
            default -> 0;
        };
    }

    boolean canBuy(DawnMageEntity hero) {
        return (this.max == 0 || hero.upgrade(this) < this.max) && hero.getTurretLevel() >= needLevel();
    }

    /** 토큰 거래를 먼저, 재료 거래를 뒤에 놓습니다. 살 수 없는 것은 품절로 보입니다. */
    static MerchantOffers offers(DawnMageEntity hero) {
        MerchantOffers offers = new MerchantOffers();
        for (DawnUpgrade upgrade : values()) offers.add(upgrade.offer(hero, upgrade.token.get()));
        for (DawnUpgrade upgrade : values()) offers.add(upgrade.offer(hero, upgrade.material));
        return offers;
    }

    private MerchantOffer offer(DawnMageEntity hero, Item cost) {
        ItemStack receipt = TurretTradeUtil.upgradeReceipt(Items.PAPER, hero, this.id, TurretTradeUtil.tr(KEY + this.id), TITLE_COLOR,
                TurretTradeUtil.line(TurretTradeUtil.applyNow(), TurretTradeUtil.GREEN),
                TurretTradeUtil.line(TurretTradeUtil.tr(KEY + this.id + ".desc"), TurretTradeUtil.YELLOW));
        MerchantOffer offer = new MerchantOffer(new ItemStack(cost), receipt, 15, 2, 0.05F);
        if (!canBuy(hero)) offer.setToOutOfStock();
        return offer;
    }
}
