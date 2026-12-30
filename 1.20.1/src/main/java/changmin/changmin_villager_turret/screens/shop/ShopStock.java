package changmin.changmin_villager_turret.screens.shop;

import changmin.changmin_villager_turret.util.Shuffle;
import net.minecraft.util.RandomSource;
import changmin.changmin_villager_turret.allies.AlliesItems;
import changmin.changmin_villager_turret.registry.ModItems;
import changmin.changmin_villager_turret.registry.ModPotions;
import changmin.changmin_villager_turret.potions.PotionKind;
import changmin.changmin_villager_turret.potions.PotionsConfig;
import changmin.changmin_villager_turret.potions.PotionsModule;
import changmin.changmin_villager_turret.rewards.RewardsModule;
import changmin.changmin_villager_turret.rewards.StatueKind;
import changmin.changmin_villager_turret.screens.ScreensConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;

/** 상점 주민 한 명이 들고 있는 특가와 희귀 장터 물건. 정해진 시간마다 새로 뽑습니다. */
public final class ShopStock {

    private static final int EGG_DEALS = 2;
    private static final int MAX_ROLL_COST = 64;
    /** 물물교환 특가: 거래 번호, 내는 개수, 받는 개수 */
    private static final int[][] BARTER_DEALS = {{0, 1, 8}, {1, 1, 2}, {2, 3, 1}, {2, 2, 1}, {4, 1, 32}, {6, 2, 1}, {7, 16, 1}};

    private List<ShopDeal> deals = List.of();
    private List<ShopDeal> rare = List.of();
    private boolean rareOpen;
    /** 이번 물건을 새로 뽑은 횟수. 새 물건이 들어오면 0 */
    private int rolls;
    /** 찜한 희귀 장터 칸. 없으면 -1 */
    private int wish = -1;
    /** 새 물건이 들어오는 게임 시각 */
    private long until;

    public List<ShopDeal> deals() {
        return this.deals;
    }

    public List<ShopDeal> rare() {
        return this.rare;
    }

    public boolean isRareOpen() {
        return this.rareOpen;
    }

    /** 초대장을 가진 사람이 왔습니다. 새 물건이 들어올 때까지 열려 있습니다. */
    public void openRare() {
        this.rareOpen = true;
    }

    public long until() {
        return this.until;
    }

    /** 찜한 희귀 장터 칸. 없으면 -1 */
    public int wish() {
        return this.wish;
    }

    /** 찜합니다. 이미 찜한 칸이면 풉니다. 찜한 물건은 물건이 바뀌어도 팔릴 때까지 그 자리에 남습니다. */
    public boolean toggleWish(int index) {
        if (index < 0 || index >= this.rare.size() || this.rare.get(index).left() < 1) return false;
        this.wish = this.wish == index ? -1 : index;
        return true;
    }

    /** 기다리지 않고 새로 뽑는 값(에메랄드). 뽑을 때마다 두 배가 되고, 새 물건이 들어오면 처음 값으로 돌아갑니다. */
    public ItemStack rollCost() {
        return rollCost(this.rolls);
    }

    public ItemStack nextRollCost() {
        return rollCost(this.rolls + 1);
    }

    private static ItemStack rollCost(int rolls) {
        int first = ScreensConfig.SHOP_ROLL_PRICE.get();
        return new ItemStack(Items.EMERALD, Math.min(MAX_ROLL_COST, first << Math.min(rolls, 6)));
    }

    /** 바로 새로 뽑습니다. 새 물건이 들어올 때는 바뀌지 않고, 열린 희귀 장터는 닫히지 않습니다. */
    public void roll(double rareChance, RandomSource random) {
        this.rolls++;
        restock(random);
        this.rareOpen |= random.nextDouble() < rareChance;
    }

    private void restock(RandomSource random) {
        List<ShopDeal> fresh = new ArrayList<>(rollRare(random));
        if (this.wish >= 0) fresh.set(this.wish, this.rare.get(this.wish));
        this.deals = rollDeals(random);
        this.rare = List.copyOf(fresh);
    }

    /** 때가 되었으면 새로 뽑습니다. */
    public void refresh(long gameTime, double rareChance, RandomSource random) {
        long period = ScreensConfig.SHOP_REFRESH_MINUTES.get() * 1200L;
        if (!this.deals.isEmpty() && gameTime < this.until && this.until - gameTime <= period) return;
        this.until = gameTime + period;
        this.rolls = 0;
        restock(random);
        this.rareOpen = random.nextDouble() < rareChance;
    }

    /** 할인 배너와 단골 카드로 값을 깎은 재고 */
    public ShopStock on(ShopSale sale) {
        ShopStock stock = new ShopStock();
        stock.deals = this.deals.stream().map(sale::of).toList();
        stock.rare = this.rare.stream().map(sale::of).toList();
        stock.rareOpen = this.rareOpen;
        stock.until = this.until;
        stock.rolls = this.rolls;
        stock.wish = this.wish;
        return stock;
    }

    /** 수량을 줄입니다. */
    public void sold(ShopDeal deal, int amount) {
        this.deals = replace(this.deals, deal, amount);
        this.rare = replace(this.rare, deal, amount);
        if (this.wish >= 0 && this.rare.get(this.wish).left() < 1) this.wish = -1;
    }

    private static List<ShopDeal> replace(List<ShopDeal> list, ShopDeal deal, int amount) {
        return list.stream().map(d -> d == deal ? d.sold(amount) : d).toList();
    }

    // ── 뽑기 ──

    private static List<ShopDeal> rollDeals(RandomSource random) {
        List<ShopDeal> deals = new ArrayList<>();
        List<Integer> eggs = new ArrayList<>();
        for (int i = 0; i < ShopCatalog.EGGS.size(); i++) eggs.add(i);
        for (int i = 0; i < EGG_DEALS; i++) deals.add(eggDeal(eggs.remove(random.nextInt(eggs.size())), random));
        deals.add(tokenDeal(random));
        deals.add(barterDeal(random));
        return List.copyOf(deals);
    }

    /** 재료 하나로 사는 값을 깎습니다. 이미 1개뿐이면 하나를 더 줍니다. */
    private static ShopDeal eggDeal(int index, RandomSource random) {
        ShopCatalog.Egg egg = ShopCatalog.EGGS.get(index);
        List<List<ItemStack>> prices = egg.prices().get();
        int price = prices.size() - 1;
        ItemStack cost = prices.get(price).get(0).copy();
        int normal = cost.getCount();
        ItemStack result = new ItemStack(egg.egg().get(), normal == 1 ? 2 : 1);
        if (normal > 1) cost.setCount(Mth.nextInt(random, normal / 2, Math.min(normal - 1, Mth.ceil(normal * 0.75F))));
        return new ShopDeal(ShopDeal.Kind.EGG, index, price, "", result, 1, cost, normal, 1 + random.nextInt(3));
    }

    private static ShopDeal tokenDeal(RandomSource random) {
        int row = random.nextInt(ShopCatalog.TOKENS.size());
        int step = random.nextFloat() < 0.6F ? 0 : 1;
        ShopCatalog.Tokens tokens = ShopCatalog.TOKENS.get(row);
        int normal = step == 0 ? ShopCatalog.LOW_FOR_MID : ShopCatalog.MID_FOR_HIGH;
        int cut = step == 0 ? 6 + random.nextInt(2) : 2;
        return new ShopDeal(ShopDeal.Kind.TOKEN, row * 2 + step, 0, "", new ItemStack(tokens.grade(step + 1)), 1,
                new ItemStack(tokens.grade(step), cut), normal, 2 + random.nextInt(2));
    }

    private static ShopDeal barterDeal(RandomSource random) {
        int[] pick = BARTER_DEALS[random.nextInt(BARTER_DEALS.length)];
        ShopCatalog.Trade trade = ShopCatalog.BARTER.get(pick[0]);
        ItemStack cost = trade.cost().get();
        ItemStack result = trade.result().get();
        int normalCost = cost.getCount();
        int normalCount = result.getCount();
        cost.setCount(pick[1]);
        result.setCount(pick[2]);
        return new ShopDeal(ShopDeal.Kind.BARTER, pick[0], 0, "", result, normalCount, cost, normalCost, 3 + random.nextInt(3));
    }

    /** 한 칸은 아군, 한 칸은 귀한 물건, 한 칸은 터렛 강화 물약 */
    private static List<ShopDeal> rollRare(RandomSource random) {
        List<ShopDeal> allies = List.of(
                rare("healer_hero", new ItemStack(ModItems.HEALER_HERO_SPAWN_EGG.get()), ModItems.CONDENSED_EMERALD.get(), ScreensConfig.RARE_HEALER_HERO_PRICE.get()),
                rare("goddess", new ItemStack(ModItems.GODDESS_OF_FLAME_SPAWN_EGG.get()), ModItems.CONDENSED_EMERALD.get(), ScreensConfig.RARE_GODDESS_PRICE.get()));
        List<ShopDeal> goods = new ArrayList<>(List.of(
                rare("guard_linker", new ItemStack(ModItems.GUARD_LINKER.get()), Items.EMERALD, ScreensConfig.RARE_GUARD_LINKER_PRICE.get()),
                rare("rage_potion", PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), ModPotions.RAGE_POTION.get()), Items.EMERALD, ScreensConfig.RARE_RAGE_POTION_PRICE.get()),
                rare("golden_staff", new ItemStack(AlliesItems.GOLDEN_STAFF.get()), ModItems.CONDENSED_EMERALD.get(), ScreensConfig.RARE_GOLDEN_STAFF_PRICE.get()),
                rare("tokens", new ItemStack(ShopCatalog.TOKENS.get(random.nextInt(ShopCatalog.TOKENS.size())).high().get(), 3),
                        ModItems.CONDENSED_EMERALD.get(), ScreensConfig.RARE_TOKENS_PRICE.get())));
        StatueKind[] statues = StatueKind.values();
        goods.add(rare("golden_key", new ItemStack(RewardsModule.GOLDEN_KEY.get()), Items.EMERALD, ScreensConfig.RARE_GOLDEN_KEY_PRICE.get()));
        goods.add(rare("statue", new ItemStack(statues[random.nextInt(statues.length)].item()), Items.EMERALD, ScreensConfig.RARE_STATUE_PRICE.get()));
        goods.add(rare("revival_bell", new ItemStack(RewardsModule.REVIVAL_BELL.get()), ModItems.CONDENSED_EMERALD.get(), ScreensConfig.RARE_REVIVAL_BELL_PRICE.get()));
        Shuffle.shuffle(goods, random);
        return List.of(allies.get(random.nextInt(allies.size())), goods.get(0), turretPotion(random));
    }

    private static ShopDeal turretPotion(RandomSource random) {
        PotionKind[] kinds = PotionKind.values();
        PotionKind kind = kinds[random.nextInt(kinds.length)];
        return rare(kind.itemName(), new ItemStack(PotionsModule.item(kind)), Items.EMERALD, PotionsConfig.PRICE.get());
    }

    private static ShopDeal rare(String name, ItemStack result, ItemLike pay, int price) {
        return new ShopDeal(ShopDeal.Kind.RARE, 0, 0, name, result, result.getCount(), new ItemStack(pay, price), price, 1);
    }

    // ── 저장 ──

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("Deals", list(this.deals));
        tag.put("Rare", list(this.rare));
        tag.putBoolean("RareOpen", this.rareOpen);
        tag.putLong("Until", this.until);
        tag.putInt("Rolls", this.rolls);
        tag.putInt("Wish", this.wish);
        return tag;
    }

    public static ShopStock load(CompoundTag tag) {
        ShopStock stock = new ShopStock();
        stock.deals = list(tag.getList("Deals", Tag.TAG_COMPOUND));
        stock.rare = list(tag.getList("Rare", Tag.TAG_COMPOUND));
        stock.rareOpen = tag.getBoolean("RareOpen");
        stock.until = tag.getLong("Until");
        stock.rolls = tag.getInt("Rolls");
        int wish = tag.contains("Wish") ? tag.getInt("Wish") : -1;
        stock.wish = wish < stock.rare.size() ? wish : -1;
        return stock;
    }

    private static ListTag list(List<ShopDeal> deals) {
        ListTag list = new ListTag();
        deals.forEach(deal -> list.add(deal.save()));
        return list;
    }

    private static List<ShopDeal> list(ListTag list) {
        return list.stream().map(tag -> ShopDeal.load((CompoundTag) tag)).toList();
    }
}
