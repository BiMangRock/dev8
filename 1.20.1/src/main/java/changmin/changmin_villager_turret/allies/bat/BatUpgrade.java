package changmin.changmin_villager_turret.allies.bat;

import changmin.changmin_villager_turret.allies.AlliesConfig;
import changmin.changmin_villager_turret.allies.AlliesItems;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** 황금 박쥐의 업그레이드. 이름과 설명은 changmin_villager_turret.upgrade.golden_bat.(id) 입니다. */
public enum BatUpgrade {
    RELOAD("reload", 10, false, AlliesItems.BAT_TOKEN_LOW, Items.IRON_INGOT),
    DAMAGE("damage", 0, false, AlliesItems.BAT_TOKEN_LOW, Items.IRON_INGOT),
    HEALTH("health", 0, false, AlliesItems.BAT_TOKEN_LOW, Items.IRON_INGOT),
    RANGE("range", 5, false, AlliesItems.BAT_TOKEN_MID, Items.GOLD_INGOT),
    GOLD("gold", 4, false, AlliesItems.BAT_TOKEN_MID, Items.GOLD_INGOT),
    BREATH_RELOAD("breath_reload", 5, true, AlliesItems.BAT_TOKEN_HIGH, Items.EMERALD),
    BREATH_SIZE("breath_size", 3, true, AlliesItems.BAT_TOKEN_HIGH, Items.EMERALD);

    private static final String KEY = "changmin_villager_turret.upgrade.golden_bat.";
    private static final int TITLE_COLOR = 0xFFD75E;

    public final String id;
    /** 0이면 한도 없음 */
    public final int max;
    /** 브레스를 배운 뒤에만 살 수 있음 */
    private final boolean needsBreath;
    private final Supplier<Item> token;
    private final Item material;

    BatUpgrade(String id, int max, boolean needsBreath, Supplier<Item> token, Item material) {
        this.id = id;
        this.max = max;
        this.needsBreath = needsBreath;
        this.token = token;
        this.material = material;
    }

    @Nullable
    static BatUpgrade byId(String id) {
        for (BatUpgrade upgrade : values()) if (upgrade.id.equals(id)) return upgrade;
        return null;
    }

    boolean isMax(GoldenBatEntity bat) {
        return this.max > 0 && bat.upgrade(this) >= this.max;
    }

    boolean canBuy(GoldenBatEntity bat) {
        return !isMax(bat) && (!this.needsBreath || bat.getTurretLevel() >= AlliesConfig.BAT_CROWN_LEVEL.get());
    }

    /** 토큰 거래를 먼저, 재료 거래를 뒤에 놓습니다. 살 수 없는 것은 품절로 보입니다. */
    static MerchantOffers offers(GoldenBatEntity bat) {
        MerchantOffers offers = new MerchantOffers();
        for (BatUpgrade upgrade : values()) offers.add(upgrade.offer(bat, upgrade.token.get()));
        for (BatUpgrade upgrade : values()) offers.add(upgrade.offer(bat, upgrade.material));
        return offers;
    }

    private MerchantOffer offer(GoldenBatEntity bat, Item cost) {
        ItemStack receipt = TurretTradeUtil.upgradeReceipt(Items.PAPER, bat, this.id, TurretTradeUtil.tr(KEY + this.id), TITLE_COLOR,
                TurretTradeUtil.line(TurretTradeUtil.applyNow(), TurretTradeUtil.GREEN),
                TurretTradeUtil.line(TurretTradeUtil.tr(KEY + this.id + ".desc"), TurretTradeUtil.YELLOW));
        MerchantOffer offer = new MerchantOffer(new ItemStack(cost), receipt, 15, 2, 0.05F);
        if (!canBuy(bat)) offer.setToOutOfStock();
        return offer;
    }
}
