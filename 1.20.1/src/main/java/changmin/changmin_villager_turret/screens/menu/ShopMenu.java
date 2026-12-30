package changmin.changmin_villager_turret.screens.menu;

import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.api.BannerPower;
import changmin.changmin_villager_turret.api.ShotUpgrades;
import changmin.changmin_villager_turret.feature.turret.store.TurretStoreEntity;
import changmin.changmin_villager_turret.roulette.Records;
import changmin.changmin_villager_turret.screens.ScreensModule;
import changmin.changmin_villager_turret.screens.net.ScreensNetwork;
import changmin.changmin_villager_turret.screens.net.ShopAction;
import changmin.changmin_villager_turret.screens.net.ShopState;
import changmin.changmin_villager_turret.screens.shop.Loyalty;
import changmin.changmin_villager_turret.screens.shop.ShopCatalog;
import changmin.changmin_villager_turret.screens.shop.ShopDeal;
import changmin.changmin_villager_turret.screens.shop.ShopSale;
import changmin.changmin_villager_turret.screens.shop.ShopStock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.List;

/** 상점 창. 화면은 무엇을 몇 번 살지만 보내고, 값과 수량은 서버가 목록과 재고를 보고 정합니다. */
public class ShopMenu extends WindowMenu {

    private static final double MAX_DISTANCE = 8.0D;
    /** 한 번에 되풀이할 수 있는 거래 수 */
    public static final int MAX_AMOUNT = 64;
    /** 단골 도장 하나가 깎아 주는 비율 */
    private static final double REGULAR_SALE = 0.2D;

    @Nullable
    private final TurretStoreEntity store;
    private CompoundTag sent = new CompoundTag();
    /** 이 창에서 마지막으로 판 물건과 받은 값. 창을 닫으면 상점 주민이 건네는 동작을 합니다. */
    private ItemStack sold = ItemStack.EMPTY, paid = ItemStack.EMPTY;
    private boolean refused;

    public ShopMenu(int id, Inventory inventory, @Nullable TurretStoreEntity store) {
        super(ScreensModule.SHOP_MENU.get(), id, inventory);
        this.store = store;
    }

    /** 화면 쪽 */
    public static ShopMenu fromNetwork(int id, Inventory inventory, FriendlyByteBuf data) {
        return new ShopMenu(id, inventory, null);
    }

    public static void open(ServerPlayer player, TurretStoreEntity store) {
        store.playSound(ModSounds.SHOP_GREET.get(), 1.0F, 1.0F);
        NetworkHooks.openScreen(player, new SimpleMenuProvider((id, inventory, p) -> new ShopMenu(id, inventory, store), store.getDisplayName()));
    }

    // ── 사기 ──

    public void handle(ShopAction action) {
        if (this.store == null || !this.stillValid(this.player)) return;
        int amount = Math.max(1, Math.min(MAX_AMOUNT, action.amount()));
        boolean bought = switch (action.kind()) {
            case EGG -> buyEgg(action.index(), action.option(), amount);
            case TOKEN -> inRange(action.index(), ShopCatalog.TOKENS.size() * 2) && buyToken(action.index(), amount);
            case BARTER -> inRange(action.index(), ShopCatalog.BARTER.size()) && buyTrade(ShopCatalog.BARTER.get(action.index()), amount);
            case DEAL -> buyDeal(stock().deals(), action.index(), amount);
            case RARE -> (stock().isRareOpen() || loyalty().grade(this.player.getUUID()).opensRare()) && buyDeal(stock().rare(), action.index(), 1);
            case SHOT -> inRange(action.index(), ShotUpgrades.ALL.size()) && buyShot(ShotUpgrades.ALL.get(action.index()));
            case TOOL -> inRange(action.index(), ShopCatalog.TOOLS.size()) && buyTool(ShopCatalog.TOOLS.get(action.index()), action.option(), amount);
            case ROLL -> roll();
            case WISH -> stock().toggleWish(action.index());
            case SELL_ALL -> sellAll();
            case SHOT_SWITCH -> inRange(action.index(), ShotUpgrades.ALL.size()) && switchShot(ShotUpgrades.ALL.get(action.index()));
            case REFUSED -> {
                this.refused = true;
                yield false;
            }
        };
        if (bought) this.broadcastChanges();
    }

    private static boolean inRange(int index, int size) {
        return index >= 0 && index < size;
    }

    private ShopStock stock() {
        return this.store.stock();
    }

    private Loyalty loyalty() {
        return Loyalty.get((ServerLevel) this.player.level());
    }

    /** 할인 배너, 단골 도장, 단골 카드가 깎아 주는 값 */
    private ShopSale sale() {
        double paid = 1.0D - BannerPower.sale(this.store.level(), this.store.blockPosition());
        paid *= 1.0D - loyalty().grade(this.player.getUUID()).sale;
        return new ShopSale(1.0D - paid * (1.0D - REGULAR_SALE * this.perk(Records.Perk.SALE)));
    }

    /** 악마의 룰렛에서 받은 혜택이 남은 횟수 */
    private int perk(Records.Perk perk) {
        return Records.get((ServerLevel) this.player.level()).left(this.player.getUUID(), perk, this.player.level().getGameTime());
    }

    /** 외상 장부가 있으면 하나를 공짜로 가져갑니다. */
    private boolean pay(List<ItemStack> cost, int amount) {
        if (amount == 1 && this.perk(Records.Perk.FREE) > 0) return Records.get((ServerLevel) this.player.level()).use(this.player.getUUID(), Records.Perk.FREE, this.player.level().getGameTime());
        if (!Payment.pay(this.player, cost, amount)) return false;
        this.collect(cost, amount);
        return true;
    }

    /** 낸 값을 단골 카드에 쌓습니다. */
    private void collect(List<ItemStack> cost, int amount) {
        if (this.player.getAbilities().instabuild || !loyalty().add(this.player.getUUID(), cost, amount)) return;
        this.player.level().playSound(null, this.player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.3F);
    }

    private boolean buyEgg(int index, int option, int amount) {
        if (!inRange(index, ShopCatalog.EGGS.size())) return false;
        ShopCatalog.Egg egg = ShopCatalog.EGGS.get(index);
        List<List<ItemStack>> prices = egg.prices().get();
        if (!inRange(option, prices.size())) return false;
        ShopDeal deal = stock().deals().stream().filter(d -> d.is(ShopDeal.Kind.EGG, index) && d.price() == option).findFirst().orElse(null);
        if (deal != null) return buyDeal(deal, amount);
        return trade(sale().of(prices.get(option)), new ItemStack(egg.egg().get()), amount);
    }

    private boolean buyToken(int index, int amount) {
        ShopCatalog.Tokens tokens = ShopCatalog.TOKENS.get(index / 2);
        int step = index % 2;
        int count = step == 0 ? ShopCatalog.LOW_FOR_MID : ShopCatalog.MID_FOR_HIGH;
        return trade(List.of(sale().of(new ItemStack(tokens.grade(step), count))), new ItemStack(tokens.grade(step + 1)), amount);
    }

    private boolean buyTrade(ShopCatalog.Trade trade, int amount) {
        List<ItemStack> cost = List.of(sale().of(trade));
        // 에메랄드를 뭉쳤다 풀었다 하는 것은 산 것이 아니라서 단골 카드에 쌓이지 않습니다
        if (!trade.returns()) return trade(cost, trade.result().get(), amount);
        if (!Payment.pay(this.player, cost, amount)) return false;
        give(cost.get(0), trade.result().get(), amount);
        return true;
    }

    private boolean buyTool(ShopCatalog.Tool tool, int tier, int amount) {
        return inRange(tier, tool.tiers().size()) && trade(List.of(sale().of(tool.cost(tier))), tool.result(tier), amount);
    }

    /** 특가와 희귀 장터 물건을 바로 새로 뽑습니다. 외상 장부로는 뽑을 수 없습니다. */
    private boolean roll() {
        List<ItemStack> cost = List.of(sale().of(stock().rollCost()));
        if (!Payment.pay(this.player, cost, 1)) return false;
        this.collect(cost, 1);
        this.store.rollStock();
        this.store.playSound(SoundEvents.WOODEN_TRAPDOOR_CLOSE, 1.0F, 0.8F);
        return true;
    }

    /** 경험치 병과 썩은 살점을 가진 만큼 모두 에메랄드로 바꿉니다. */
    private boolean sellAll() {
        boolean sold = false;
        for (ShopCatalog.Trade trade : ShopCatalog.BARTER) {
            if (!trade.sells()) continue;
            ItemStack cost = sale().of(trade);
            int times = Payment.count(this.player, cost.getItem()) / cost.getCount();
            if (times < 1 || !Payment.pay(this.player, List.of(cost), times)) continue;
            give(cost, trade.result().get(), times);
            sold = true;
        }
        return sold;
    }

    private boolean buyDeal(List<ShopDeal> deals, int index, int amount) {
        return inRange(index, deals.size()) && deals.get(index).left() > 0 && buyDeal(deals.get(index), amount);
    }

    /** 남은 수량보다 많이 사려고 하면 남은 만큼만 팝니다. */
    private boolean buyDeal(ShopDeal deal, int wanted) {
        int amount = Math.min(wanted, deal.left());
        if (!trade(List.of(sale().of(deal.cost())), deal.result(), amount)) return false;
        stock().sold(deal, amount);
        return true;
    }

    private boolean trade(List<ItemStack> cost, ItemStack result, int amount) {
        if (!this.pay(cost, amount)) return false;
        give(cost.isEmpty() ? ItemStack.EMPTY : cost.get(0), result, amount);
        return true;
    }

    private void give(ItemStack cost, ItemStack result, int amount) {
        this.sold = result.copy();
        this.paid = cost.copy();
        int left = result.getCount() * amount;
        while (left > 0) {
            ItemStack part = result.copy();
            part.setCount(Math.min(left, part.getMaxStackSize()));
            left -= part.getCount();
            ItemHandlerHelper.giveItemToPlayer(this.player, part);
        }
        this.store.playSound(ModSounds.SHOP_TRADE.get(), 1.0F, 1.0F);
    }

    private boolean buyShot(String shot) {
        ServerLevel level = (ServerLevel) this.player.level();
        int next = ShotUpgrades.bought(level, this.player.getUUID(), shot) + 1;
        if (next > ShotUpgrades.maxLevel(shot) || !this.pay(sale().of(ShopCatalog.shotPrice(next)), 1)) return false;
        ShotUpgrades.setLevel(level, this.player.getUUID(), shot, next);
        this.store.playSound(ModSounds.SHOP_TRADE.get(), 1.0F, 1.0F);
        return true;
    }

    private boolean switchShot(String shot) {
        ServerLevel level = (ServerLevel) this.player.level();
        if (ShotUpgrades.bought(level, this.player.getUUID(), shot) < ShotUpgrades.PERMANENT) return false;
        ShotUpgrades.setPermanentOff(level, this.player.getUUID(), shot, !ShotUpgrades.isPermanentOff(level, this.player.getUUID(), shot));
        return true;
    }

    // ── 화면에 알리기 ──

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (this.store == null || this.player.level().isClientSide) return;
        this.store.refreshStock();
        if (this.perk(Records.Perk.RARE) > 0) stock().openRare();
        CompoundTag state = ShopState.of(stock(), sale(), this.perk(Records.Perk.FREE), loyalty().spent(this.player.getUUID()), (ServerLevel) this.player.level(), this.player.getUUID());
        if (state.equals(this.sent)) return;
        this.sent = state;
        ScreensNetwork.send((ServerPlayer) this.player, new ShopState(this.containerId, state));
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (this.store != null && !player.level().isClientSide) this.store.onShopClosed(this.sold, this.paid, this.refused);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.store != null && this.store.isAlive() && this.store.distanceToSqr(player) <= MAX_DISTANCE * MAX_DISTANCE;
    }
}
