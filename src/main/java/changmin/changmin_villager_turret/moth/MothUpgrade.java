package changmin.changmin_villager_turret.moth;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** 나방 마녀의 업그레이드. 이름과 설명은 changmin_villager_turret.upgrade.moth_witch.(id) 입니다. */
public enum MothUpgrade {
    DAMAGE("damage", 0, MothItems.TOKEN_LOW, Items.IRON_INGOT),
    COUNT("count", 5, MothItems.TOKEN_LOW, Items.IRON_INGOT),
    HEALTH("health", 0, MothItems.TOKEN_LOW, Items.IRON_INGOT),
    LANTERN("lantern", 0, MothItems.TOKEN_MID, Items.GOLD_INGOT),
    POWDER("powder", 6, MothItems.TOKEN_MID, Items.GOLD_INGOT),
    COCOON("cocoon", 0, MothItems.TOKEN_MID, Items.GOLD_INGOT),
    CHAIN("chain", 0, MothItems.TOKEN_MID, Items.GOLD_INGOT),
    MOON("moon", 0, MothItems.TOKEN_HIGH, Items.EMERALD);

    private static final String KEY = "changmin_villager_turret.upgrade.moth_witch.";
    private static final int TITLE_COLOR = 0xC79CFF;

    public final String id;
    /** 0이면 한도 없음 */
    public final int max;
    private final Supplier<Item> token;
    private final Item material;

    MothUpgrade(String id, int max, Supplier<Item> token, Item material) {
        this.id = id;
        this.max = max;
        this.token = token;
        this.material = material;
    }

    @Nullable
    static MothUpgrade byId(String id) {
        for (MothUpgrade upgrade : values()) if (upgrade.id.equals(id)) return upgrade;
        return null;
    }

    /** 그 기술을 배워야 살 수 있습니다. */
    public int needLevel() {
        return switch (this) {
            case POWDER -> MothConfig.POWDER_LEVEL.get();
            case COCOON -> MothConfig.COCOON_LEVEL.get();
            case CHAIN -> MothConfig.CHAIN_LEVEL.get();
            case MOON -> MothConfig.MOON_LEVEL.get();
            default -> 0;
        };
    }

    boolean canBuy(MothWitchEntity witch) {
        return (this.max == 0 || witch.upgrade(this) < this.max) && witch.getTurretLevel() >= needLevel();
    }

    /** 토큰 거래를 먼저, 재료 거래를 뒤에 놓습니다. 살 수 없는 것은 품절로 보입니다. */
    static MerchantOffers offers(MothWitchEntity witch) {
        MerchantOffers offers = new MerchantOffers();
        for (MothUpgrade upgrade : values()) offers.add(upgrade.offer(witch, upgrade.token.get()));
        for (MothUpgrade upgrade : values()) offers.add(upgrade.offer(witch, upgrade.material));
        return offers;
    }

    private MerchantOffer offer(MothWitchEntity witch, Item cost) {
        ItemStack receipt = TurretTradeUtil.upgradeReceipt(Items.PAPER, witch, this.id, TurretTradeUtil.tr(KEY + this.id), TITLE_COLOR,
                TurretTradeUtil.line(TurretTradeUtil.applyNow(), TurretTradeUtil.GREEN),
                TurretTradeUtil.line(TurretTradeUtil.tr(KEY + this.id + ".desc"), TurretTradeUtil.YELLOW));
        MerchantOffer offer = new MerchantOffer(new ItemStack(cost), receipt, 15, 2, 0.05F);
        if (!canBuy(witch)) offer.setToOutOfStock();
        return offer;
    }
}
