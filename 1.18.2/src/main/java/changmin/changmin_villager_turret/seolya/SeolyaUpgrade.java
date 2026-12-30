package changmin.changmin_villager_turret.seolya;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** 설야의 업그레이드. 이름과 설명은 changmin_villager_turret.upgrade.seolya.(id) 입니다. */
public enum SeolyaUpgrade {
    ICICLE("icicle", 0, SeolyaItems.TOKEN_LOW, Items.IRON_INGOT),
    FROST("frost", 0, SeolyaItems.TOKEN_LOW, Items.IRON_INGOT),
    HEALTH("health", 0, SeolyaItems.TOKEN_LOW, Items.IRON_INGOT),
    HAND("hand", 0, SeolyaItems.TOKEN_MID, Items.GOLD_INGOT),
    SNOW("snow", 0, SeolyaItems.TOKEN_MID, Items.GOLD_INGOT),
    BUD("bud", 0, SeolyaItems.TOKEN_MID, Items.GOLD_INGOT),
    WINTER("winter", 0, SeolyaItems.TOKEN_HIGH, Items.EMERALD);

    private static final String KEY = "changmin_villager_turret.upgrade.seolya.";
    static final int TITLE_COLOR = 0x78C2EA;

    public final String id;
    /** 0이면 한도 없음 */
    public final int max;
    private final Supplier<Item> token;
    private final Item material;

    SeolyaUpgrade(String id, int max, Supplier<Item> token, Item material) {
        this.id = id;
        this.max = max;
        this.token = token;
        this.material = material;
    }

    @Nullable
    static SeolyaUpgrade byId(String id) {
        for (SeolyaUpgrade upgrade : values()) if (upgrade.id.equals(id)) return upgrade;
        return null;
    }

    /** 그 기술을 배워야 살 수 있습니다. */
    public int needLevel() {
        return switch (this) {
            case SNOW -> SeolyaConfig.SNOW_LEVEL.get();
            case BUD -> SeolyaConfig.BUD_LEVEL.get();
            case WINTER -> SeolyaConfig.WINTER_LEVEL.get();
            default -> 0;
        };
    }

    boolean canBuy(SeolyaEntity hero) {
        return (this.max == 0 || hero.upgrade(this) < this.max) && hero.getTurretLevel() >= needLevel();
    }

    /** 토큰 거래를 먼저, 재료 거래를 뒤에 놓습니다. 살 수 없는 것은 품절로 보입니다. */
    static MerchantOffers offers(SeolyaEntity hero) {
        MerchantOffers offers = new MerchantOffers();
        for (SeolyaUpgrade upgrade : values()) offers.add(upgrade.offer(hero, upgrade.token.get()));
        for (SeolyaUpgrade upgrade : values()) offers.add(upgrade.offer(hero, upgrade.material));
        return offers;
    }

    private MerchantOffer offer(SeolyaEntity hero, Item cost) {
        ItemStack receipt = TurretTradeUtil.upgradeReceipt(Items.PAPER, hero, this.id, TurretTradeUtil.tr(KEY + this.id), TITLE_COLOR,
                TurretTradeUtil.line(TurretTradeUtil.applyNow(), TurretTradeUtil.GREEN),
                TurretTradeUtil.line(TurretTradeUtil.tr(KEY + this.id + ".desc"), TurretTradeUtil.YELLOW));
        MerchantOffer offer = new MerchantOffer(new ItemStack(cost), receipt, 15, 2, 0.05F);
        if (!canBuy(hero)) offer.setToOutOfStock();
        return offer;
    }
}
