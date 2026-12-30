package changmin.changmin_villager_turret.crane;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** 구름학의 업그레이드. 이름과 설명은 changmin_villager_turret.upgrade.cloud_crane.(id) 입니다. */
public enum CraneUpgrade {
    THRUST("thrust", 0, CraneItems.TOKEN_LOW, Items.IRON_INGOT),
    FEATHER("feather", 0, CraneItems.TOKEN_LOW, Items.IRON_INGOT),
    HEALTH("health", 0, CraneItems.TOKEN_LOW, Items.IRON_INGOT),
    DASH("dash", 0, CraneItems.TOKEN_MID, Items.GOLD_INGOT),
    RIPOSTE("riposte", 0, CraneItems.TOKEN_MID, Items.GOLD_INGOT),
    FALL("fall", 0, CraneItems.TOKEN_MID, Items.GOLD_INGOT),
    EVADE("evade", 5, CraneItems.TOKEN_MID, Items.GOLD_INGOT),
    VITAL("vital", 0, CraneItems.TOKEN_HIGH, Items.EMERALD);

    private static final String KEY = "changmin_villager_turret.upgrade.cloud_crane.";
    static final int TITLE_COLOR = 0x5FE0C8;

    public final String id;
    /** 0이면 한도 없음 */
    public final int max;
    private final Supplier<Item> token;
    private final Item material;

    CraneUpgrade(String id, int max, Supplier<Item> token, Item material) {
        this.id = id;
        this.max = max;
        this.token = token;
        this.material = material;
    }

    @Nullable
    static CraneUpgrade byId(String id) {
        for (CraneUpgrade upgrade : values()) if (upgrade.id.equals(id)) return upgrade;
        return null;
    }

    /** 그 기술을 배워야 살 수 있습니다. */
    public int needLevel() {
        return switch (this) {
            case RIPOSTE -> CraneConfig.RIPOSTE_LEVEL.get();
            case FALL -> CraneConfig.FALL_LEVEL.get();
            case EVADE -> CraneConfig.EVADE_LEVEL.get();
            case VITAL -> CraneConfig.VITAL_LEVEL.get();
            default -> 0;
        };
    }

    boolean canBuy(CloudCraneEntity hero) {
        return (this.max == 0 || hero.upgrade(this) < this.max) && hero.getTurretLevel() >= needLevel();
    }

    /** 토큰 거래를 먼저, 재료 거래를 뒤에 놓습니다. 살 수 없는 것은 품절로 보입니다. */
    static MerchantOffers offers(CloudCraneEntity hero) {
        MerchantOffers offers = new MerchantOffers();
        for (CraneUpgrade upgrade : values()) offers.add(upgrade.offer(hero, upgrade.token.get()));
        for (CraneUpgrade upgrade : values()) offers.add(upgrade.offer(hero, upgrade.material));
        return offers;
    }

    private MerchantOffer offer(CloudCraneEntity hero, Item cost) {
        ItemStack receipt = TurretTradeUtil.upgradeReceipt(Items.PAPER, hero, this.id, TurretTradeUtil.tr(KEY + this.id), TITLE_COLOR,
                TurretTradeUtil.line(TurretTradeUtil.applyNow(), TurretTradeUtil.GREEN),
                TurretTradeUtil.line(TurretTradeUtil.tr(KEY + this.id + ".desc"), TurretTradeUtil.YELLOW));
        MerchantOffer offer = new MerchantOffer(new ItemStack(cost), receipt, 15, 2, 0.05F);
        if (!canBuy(hero)) offer.setToOutOfStock();
        return offer;
    }
}
