package changmin.changmin_villager_turret.prism;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** 프리즘 마법사의 업그레이드. 이름과 설명은 changmin_villager_turret.upgrade.prism_mage.(id) 입니다. */
public enum PrismUpgrade {
    BEAM("beam", 0, PrismItems.TOKEN_LOW, Items.IRON_INGOT),
    RAYS("rays", 0, PrismItems.TOKEN_LOW, Items.IRON_INGOT),
    HEALTH("health", 0, PrismItems.TOKEN_LOW, Items.IRON_INGOT),
    SPLIT("split", 0, PrismItems.TOKEN_MID, Items.GOLD_INGOT),
    PRISMS("prisms", 5, PrismItems.TOKEN_MID, Items.GOLD_INGOT),
    FLASH("flash", 5, PrismItems.TOKEN_MID, Items.GOLD_INGOT),
    ULTIMATE("ultimate", 0, PrismItems.TOKEN_HIGH, Items.EMERALD);

    private static final String KEY = "changmin_villager_turret.upgrade.prism_mage.";
    static final int TITLE_COLOR = 0x9FC8FF;

    public final String id;
    /** 0이면 한도 없음 */
    public final int max;
    private final Supplier<Item> token;
    private final Item material;

    PrismUpgrade(String id, int max, Supplier<Item> token, Item material) {
        this.id = id;
        this.max = max;
        this.token = token;
        this.material = material;
    }

    @Nullable
    static PrismUpgrade byId(String id) {
        for (PrismUpgrade upgrade : values()) if (upgrade.id.equals(id)) return upgrade;
        return null;
    }

    /** 그 기술을 배워야 살 수 있습니다. */
    public int needLevel() {
        return switch (this) {
            case SPLIT -> PrismConfig.SPLIT_LEVEL.get();
            case PRISMS -> PrismConfig.PRISMS_LEVEL.get();
            case FLASH -> PrismConfig.FLASH_LEVEL.get();
            case ULTIMATE -> PrismConfig.ULTIMATE_LEVEL.get();
            default -> 0;
        };
    }

    boolean canBuy(PrismMageEntity hero) {
        return (this.max == 0 || hero.upgrade(this) < this.max) && hero.getTurretLevel() >= needLevel();
    }

    /** 토큰 거래를 먼저, 재료 거래를 뒤에 놓습니다. 살 수 없는 것은 품절로 보입니다. */
    static MerchantOffers offers(PrismMageEntity hero) {
        MerchantOffers offers = new MerchantOffers();
        for (PrismUpgrade upgrade : values()) offers.add(upgrade.offer(hero, upgrade.token.get()));
        for (PrismUpgrade upgrade : values()) offers.add(upgrade.offer(hero, upgrade.material));
        return offers;
    }

    private MerchantOffer offer(PrismMageEntity hero, Item cost) {
        ItemStack receipt = TurretTradeUtil.upgradeReceipt(Items.PAPER, hero, this.id, TurretTradeUtil.tr(KEY + this.id), TITLE_COLOR,
                TurretTradeUtil.line(TurretTradeUtil.applyNow(), TurretTradeUtil.GREEN),
                TurretTradeUtil.line(TurretTradeUtil.tr(KEY + this.id + ".desc"), TurretTradeUtil.YELLOW));
        MerchantOffer offer = new MerchantOffer(new ItemStack(cost), receipt, 15, 2, 0.05F);
        if (!canBuy(hero)) offer.setToOutOfStock();
        return offer;
    }
}
