package changmin.changmin_villager_turret.screens.client.window;

import changmin.changmin_villager_turret.dare.client.Pen;
import changmin.changmin_villager_turret.dare.net.DareAsk;
import changmin.changmin_villager_turret.dare.net.DareNetwork;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.api.ShotUpgrades;
import changmin.changmin_villager_turret.registry.ModItems;
import changmin.changmin_villager_turret.screens.menu.Payment;
import changmin.changmin_villager_turret.screens.menu.ShopMenu;
import changmin.changmin_villager_turret.screens.net.ScreensNetwork;
import changmin.changmin_villager_turret.screens.net.ShopAction;
import changmin.changmin_villager_turret.screens.net.ShopAction.Kind;
import changmin.changmin_villager_turret.screens.net.ShopState;
import changmin.changmin_villager_turret.screens.shop.ShopCatalog;
import changmin.changmin_villager_turret.screens.shop.ShopDeal;
import changmin.changmin_villager_turret.screens.shop.ShopSale;
import changmin.changmin_villager_turret.screens.shop.ShopStock;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 상점 창. 터렛, 투사체, 특가, 토큰, 물물교환, 희귀 장터 도구 일곱 쪽과 단골 카드입니다. */
public class ShopScreen extends TurretWindow<ShopMenu> {

    private enum Tab {
        TURRETS(32), SHOTS(38), DEALS(32), TOKENS(32), BARTER(46), RARE(32), TOOLS(32), LOYAL(0);

        private final int width;

        Tab(int width) {
            this.width = width;
        }

        private String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    /** 한 번 눌러 몇 번을 살지 */
    private enum Bundle {
        ONE(1, 12), TEN(10, 16), ALL(ShopMenu.MAX_AMOUNT, 22);

        private final int times;
        private final int width;

        Bundle(int times, int width) {
            this.times = times;
            this.width = width;
        }
    }

    private static final int BUNDLE_X = 208;
    private static final int BUNDLE_Y = 5;
    // 터렛
    private static final int CARD_COLUMNS = 3;
    private static final int INFO_X = 205;
    private static final int INFO_Y = 132;
    private static final int COST_Y = 175;
    private static final int QUANTITY_Y = 199;
    // 토큰
    private static final int[] TOKEN_COLUMNS = {76, 172, 268};
    private static final int[] TOKEN_BUTTONS = {98, 194};
    // 물물교환
    private static final int[][] BARTER_ROWS = {{9, 61}, {9, 87}, {9, 113}, {9, 139}, {9, 165}, {9, 191}, {158, 61}, {158, 87}, {158, 144}, {158, 170}};
    private static final int[][] BARTER_HEADS = {{12, 49}, {161, 49}, {161, 132}};
    // 특가와 희귀
    private static final int[][] DEAL_CARDS = {{9, 64}, {157, 64}, {9, 143}, {157, 143}};
    private static final int RARE_X = 12;
    private static final int RARE_STEP = 98;
    private static final int RARE_Y = 73;
    private static final int RARE_WIDTH = 92;
    // 투사체
    private static final int NODE_X = 113;
    private static final int NODE_Y = 124;
    private static final int NODE_STEP = 50;
    private static final int SCENE_X = 100;
    private static final int SCENE_Y = 46;
    private static final int SCENE_WIDTH = 204;
    private static final int SCENE_HEIGHT = 63;
    private static final int GROUND_X = 146;
    private static final int GROUND_Y = 90;
    private static final int GROUND_TILES = 7;
    private static final String[] PERMANENT_ICONS = {"permafrost", "mushroom_ground"};
    /** 보기 화면이 한 바퀴 도는 시간과, 흔적이 남아 있는 시간(초), 화면에 적을 실제 시간 */
    private static final float[] SCENE_LOOP = {2.4F, 5.4F, 8.6F, Float.MAX_VALUE};
    private static final float[] SCENE_KEEP = {0.0F, 3.4F, 6.2F, Float.MAX_VALUE};
    private static final int[] TRACE_SECONDS = {0, 4, 10, 0};
    private static final float FLY_SECONDS = 0.7F;

    // 새로 뽑기
    private static final int ROLL_Y = 47;
    /** 덧문이 다 내려와 물건이 바뀌는 때와, 다시 다 올라간 때(초) */
    private static final float SHUTTER_SHUT = 0.45F;
    private static final float SHUTTER_SECONDS = 1.3F;
    // 한번에 팔기
    private static final int SELL_X = 160;
    private static final int SELL_Y = 112;
    private static final int SELL_WIDTH = 141;
    private static final float COIN_SECONDS = 0.7F;

    /** 날아가는 에메랄드 하나. 물물교환 칸에서 오른쪽 위의 가진 돈으로 갑니다. */
    private record Coin(int x, int y, float start, int index) {}

    private final LoyalPage loyal = new LoyalPage(this);
    private final ToolPage tools = new ToolPage(this);
    private float rolledAt = -SHUTTER_SECONDS;
    /** 덧문이 내려오는 동안 받아 둔 새 물건 */
    @Nullable
    private ShopStock arriving;
    private List<Coin> coins = new ArrayList<>();
    private int earned;
    private float earnedAt = -10.0F;

    @Nullable
    private ShopState state;
    private ShopStock stock = new ShopStock();
    /** 할인 배너 */
    private ShopSale sale = ShopSale.NONE;
    /** 악마의 외상 장부로 공짜로 가져갈 수 있는 수 */
    private int free;
    private Tab tab = Tab.TURRETS;
    private Bundle bundle = Bundle.ONE;

    private int egg;
    private int price;
    private int amount = 1;
    private final Map<Integer, LivingEntity> models = new HashMap<>();

    private int shot;
    private int stage;
    private boolean sure;
    private float shownAt;

    public ShopScreen(ShopMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static void receive(ShopState state) {
        if (!(Minecraft.getInstance().screen instanceof ShopScreen screen) || screen.menu.containerId != state.containerId()) return;
        boolean first = screen.state == null;
        screen.state = state;
        if (screen.rolling() < SHUTTER_SHUT) screen.arriving = state.stock();
        else screen.stock = state.stock();
        screen.loyal.receive(state.spent(), first);
        screen.sale = state.sale();
        screen.free = state.free();
        if (first) screen.pickShot(0, screen.nextStage(0));
    }

    @Override
    protected void containerTick() {
        this.models.values().forEach(entity -> entity.tickCount++);
    }

    /** 물건을 새로 뽑고 지난 시간(초) */
    private float rolling() {
        return seconds() - this.rolledAt;
    }

    ShopSale sale() {
        return this.sale;
    }

    /** 한 번에 살 개수로 고른 묶음 */
    int bundle() {
        return this.bundle.times;
    }

    void send(Kind kind, int index, int option, int amount, String key) {
        ScreensNetwork.sendToServer(new ShopAction(this.menu.containerId, kind, index, option, amount));
        flash(key);
    }

    @Override
    protected void refuse() {
        super.refuse();
        ScreensNetwork.sendToServer(new ShopAction(this.menu.containerId, Kind.REFUSED, 0, 0, 1));
    }

    // ── 창 전체 ──

    @Override
    protected void draw() {
        if (this.arriving != null && rolling() >= SHUTTER_SHUT) {
            this.stock = this.arriving;
            this.arriving = null;
        }
        background(this.tab == Tab.TOOLS ? "shop_turrets" : this.tab == Tab.RARE && !this.stock.isRareOpen() ? "shop_rare_closed" : "shop_" + this.tab.key());
        center(tr("shop.title"), 106, 100, 9, WHITE, BROWN_SHADOW);
        int x = 8;
        for (Tab each : Tab.values()) if (each != Tab.LOYAL) x = tab(x, 28, each.width, tr("shop.tab." + each.key()), each == this.tab, () -> show(each));
        drawPurse();
        drawBackroom();
        if (this.tab != Tab.SHOTS && this.tab != Tab.RARE && this.tab != Tab.LOYAL) drawBundles();
        if (this.state == null) return;
        this.loyal.drawChip(this.tab == Tab.LOYAL, () -> show(this.tab == Tab.LOYAL ? Tab.TURRETS : Tab.LOYAL));
        if (this.free > 0) tag(WindowArt.TAG, tr("shop.free", this.free), 100, 7);
        else if (this.sale.share() > 0.0D) tag(WindowArt.TAG, tr("shop.sale", (int) (this.sale.share() * 100.0D)), 100, 7);
        switch (this.tab) {
            case TURRETS -> drawTurrets();
            case SHOTS -> drawShots();
            case DEALS -> drawDeals();
            case TOKENS -> drawTokens();
            case BARTER -> drawBarter();
            case RARE -> drawRare();
            case TOOLS -> this.tools.draw();
            case LOYAL -> this.loyal.draw();
        }
        drawCoins();
        this.loyal.drawCheer();
    }

    private void show(Tab next) {
        this.tab = next;
        this.sure = false;
        this.shownAt = seconds();
    }

    /** 창 왼쪽에 붙은 뒷방 문. 내기와 슬롯과 뽑기가 있습니다. */
    private void drawBackroom() {
        boolean over = area(-30, 46, 32, 40, click(() -> DareNetwork.ask(DareAsk.Kind.BACKROOM, 0, 0)), plain("changmin_villager_turret.dare.room.title"), plain("changmin_villager_turret.dare.room.about"));
        (over ? WindowArt.TAB_HOVER : WindowArt.TAB).stretch(this.pose, -30, 46, 32, 40, 3);
        Pen pen = new Pen(this.pose);
        pen.icon(Fx.DEVIL_PICKS, -24, 50, 20);
        center(plain("changmin_villager_turret.dare.room.short"), -30, 32, 74, CREAM, PLAIN_SHADOW);
    }

    private void drawPurse() {
        ItemStack money = new ItemStack(this.tab == Tab.SHOTS ? ModItems.CONDENSED_EMERALD.get() : Items.EMERALD);
        item(money, 268, 28);
        text(String.valueOf(have(money.getItem())), 286, 33, WHITE, BROWN_SHADOW);
        area(268, 28, 36, 16, null, name(money));
    }

    /** 한 번에 1개, 10개, 살 수 있는 만큼 */
    private void drawBundles() {
        int x = BUNDLE_X;
        for (Bundle each : Bundle.values()) {
            boolean on = each == this.bundle;
            boolean all = each == Bundle.ALL;
            boolean over = area(x, BUNDLE_Y, each.width, 15, on ? null : click(() -> {
                this.bundle = each;
                this.amount = each.times;
                this.tools.setAmount(each.times);
            }), all ? new String[] {tr("shop.bundle.all"), tr("shop.bundle.limit", each.times)} : new String[] {tr("shop.bundle", each.times)});
            (on ? WindowArt.TAB_ON : over ? WindowArt.TAB_HOVER : WindowArt.TAB).stretch(this.pose, x, BUNDLE_Y, each.width, 15, 3);
            center(all ? tr("shop.all") : String.valueOf(each.times), x, each.width, BUNDLE_Y + 4, on ? INK : CREAM, on ? NONE : PLAIN_SHADOW);
            x += each.width;
        }
    }

    private static String shopName(String key) {
        return plain("changmin_villager_turret.shop." + key);
    }

    /** 외상 장부가 있으면 하나는 값을 치르지 않아도 됩니다. */
    @Override
    protected boolean enough(List<ItemStack> cost, int times) {
        return this.free > 0 && times == 1 || super.enough(cost, times);
    }

    /** 지금 재료로 몇 번 바꿀 수 있는지 */
    private int times(List<ItemStack> cost) {
        if (this.minecraft.player.getAbilities().instabuild) return ShopMenu.MAX_AMOUNT;
        return Math.max(this.free > 0 ? 1 : 0, cost.stream().mapToInt(stack -> have(stack.getItem()) / stack.getCount()).min().orElse(0));
    }

    /** 한 번 눌러 살 수 있는 가장 많은 횟수. 재료, 남은 수량, 가방 자리를 봅니다. 가방이 가득 차도 하나는 살 수 있습니다. */
    int limit(List<ItemStack> cost, ItemStack result, int left) {
        int times = Math.min(Math.min(ShopMenu.MAX_AMOUNT, left), times(cost));
        return times < 1 ? 0 : Math.max(1, Payment.fitting(this.minecraft.player, cost, result, times));
    }

    String haveText(Item item) {
        return tr("shop.have", have(item));
    }

    // ── 터렛 ──

    @Nullable
    private ShopDeal eggDeal(int index) {
        return this.stock.deals().stream().filter(deal -> deal.is(ShopDeal.Kind.EGG, index)).findFirst().orElse(null);
    }

    private List<ItemStack> eggCost(int index, int option) {
        ShopDeal deal = eggDeal(index);
        return deal != null && deal.price() == option ? List.of(deal.cost()) : this.sale.of(ShopCatalog.EGGS.get(index).prices().get().get(option));
    }

    private void drawTurrets() {
        for (int i = 0; i < ShopCatalog.EGGS.size(); i++) drawCard(i, 9 + i % CARD_COLUMNS * 63, 46 + i / CARD_COLUMNS * 44);

        ShopCatalog.Egg egg = ShopCatalog.EGGS.get(this.egg);
        LivingEntity model = this.models.computeIfAbsent(this.egg, i -> egg.entity().get().create(this.minecraft.level));
        model(model, 201, 46, 103, 82);
        ShopDeal deal = eggDeal(this.egg);
        if (deal != null && deal.price() != this.price) deal = null;
        if (deal != null) {
            tag(WindowArt.TAG, dealTag(deal), 302, 49);
            text(tr("shop.left", deal.left()), 205, 52, CREAM, 0x11302E);
        }
        text(shopName("egg." + egg.id()), INFO_X, INFO_Y, INK);
        paragraph(shopName("egg." + egg.id() + ".desc"), INFO_X, INFO_Y + 12, 95, SOFT, 3);
        drawPrices(egg);

        List<ItemStack> cost = eggCost(this.egg, this.price);
        int limit = limit(cost, deal == null ? new ItemStack(egg.egg().get()) : deal.result(), deal == null ? ShopMenu.MAX_AMOUNT : deal.left());
        this.amount = Math.max(1, Math.min(this.amount, Math.max(1, limit)));
        center("-", INFO_X, 13, QUANTITY_Y + 5, plainButton(INFO_X, QUANTITY_Y, 13, 18, this.amount > 1 ? () -> this.amount -= hasShiftDown() ? 10 : 1 : null));
        center(String.valueOf(this.amount), INFO_X + 13, 13, QUANTITY_Y + 5, INK);
        center("+", INFO_X + 26, 13, QUANTITY_Y + 5, plainButton(INFO_X + 26, QUANTITY_Y, 13, 18, this.amount < limit ? () -> this.amount += hasShiftDown() ? 10 : 1 : null));
        boolean enough = limit > 0;
        String key = "egg" + this.egg;
        int color = buyButton(246, QUANTITY_Y, 55, 18, enough ? () -> {
            send(Kind.EGG, this.egg, this.price, this.amount, key);
            this.amount = this.bundle.times;
            cheer(model);
        } : null);
        center(tr(flashing(key) ? "shop.bought" : enough ? "shop.buy" : "shop.short"), 246, 55, QUANTITY_Y + 5, color, BUY_SHADOW);
    }

    private void drawCard(int index, int x, int y) {
        ShopCatalog.Egg egg = ShopCatalog.EGGS.get(index);
        boolean on = index == this.egg;
        boolean over = area(x, y, 61, 42, click(() -> {
            this.egg = index;
            this.price = 0;
            this.amount = this.bundle.times;
            resetSpin();
        }));
        (on ? WindowArt.CARD_ON : over ? WindowArt.CARD_HOVER : WindowArt.CARD).draw(this.pose, x, y);
        center(shopName("egg." + egg.id() + ".short"), x, 61, y + 3, INK);
        item(new ItemStack(egg.egg().get()), x + 5, y + 13, 26);
        ShopDeal deal = eggDeal(index);
        List<ItemStack> cost = eggCost(index, 0);
        for (int i = 0; i < cost.size(); i++) {
            ItemStack stack = cost.get(i);
            int top = cost.size() > 1 ? 10 + i * 15 : deal != null ? 24 : 19;
            stack(stack, stack.getCount(), x + 40, y + top, !enough(List.of(stack), 1), false);
        }
        if (deal != null) tag(WindowArt.TAG, dealTag(deal), x + 60, y + 11);
    }

    private void drawPrices(ShopCatalog.Egg egg) {
        int count = egg.prices().get().size();
        int x = INFO_X;
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                text(tr("shop.or"), x, COST_Y + 5, SOFT);
                x += width(tr("shop.or")) + 4;
            }
            int left = x;
            List<ItemStack> cost = eggCost(this.egg, i);
            for (ItemStack stack : cost) {
                WindowArt.SLOT.draw(this.pose, x, COST_Y);
                int total = stack.getCount() * (i == this.price ? this.amount : 1);
                stack(stack, total, x + 1, COST_Y + 1, !enough(List.of(new ItemStack(stack.getItem(), 1)), total), true);
                x += 19;
            }
            if (count == 1) {
                Item item = cost.get(0).getItem();
                text(fit(name(cost.get(0)), 76), x + 2, COST_Y + 1, INK);
                text(haveText(item), x + 2, COST_Y + 11, enough(cost, this.amount) ? GREEN : RED);
                return;
            }
            if (this.price == i) rect(left, COST_Y + 19, x - left - 1, 2, 0xB98322);
            int option = i;
            area(left, COST_Y, x - left, 20, click(() -> {
                this.price = option;
                this.amount = this.bundle.times;
            }), cost.stream().map(TurretWindow::name).toArray(String[]::new));
        }
    }

    // ── 토큰 ──

    private void drawTokens() {
        for (int row = 0; row < ShopCatalog.TOKENS.size(); row++) {
            ShopCatalog.Tokens tokens = ShopCatalog.TOKENS.get(row);
            int y = 46 + row * 19;
            text(shopName("egg." + tokens.turret() + ".short"), 13, y + 5, INK);
            for (int grade = 0; grade < 3; grade++) {
                ItemStack token = new ItemStack(tokens.grade(grade));
                int have = have(token.getItem());
                stack(token, have, TOKEN_COLUMNS[grade] + 1, y + 2, false, true);
                if (have == 0) veil(TOKEN_COLUMNS[grade] + 1, y + 2, 16, 16, 0x9ECDB483);
            }
            for (int step = 0; step < 2; step++) drawTokenButton(tokens, row * 2 + step, step, TOKEN_BUTTONS[step], y);
        }
    }

    private void drawTokenButton(ShopCatalog.Tokens tokens, int index, int step, int x, int y) {
        String key = "token" + index;
        if (this.stock.deals().stream().anyMatch(deal -> deal.is(ShopDeal.Kind.TOKEN, index))) {
            center(tr("shop.see_deal"), x, 70, y + 6, warnButton(x, y + 1, 70, 17, click(() -> show(Tab.DEALS))), 0x5E1A17);
            return;
        }
        ItemStack cost = this.sale.of(new ItemStack(tokens.grade(step), step == 0 ? ShopCatalog.LOW_FOR_MID : ShopCatalog.MID_FOR_HIGH));
        int possible = limit(List.of(cost), new ItemStack(tokens.grade(step + 1)), ShopMenu.MAX_AMOUNT);
        int times = Math.max(1, Math.min(this.bundle.times, possible));
        int color = plainButton(x, y + 1, 70, 17, possible > 0 ? () -> send(Kind.TOKEN, index, 0, times, key) : null);
        if (flashing(key)) {
            center(tr("shop.traded"), x, 70, y + 6, color, PLAIN_SHADOW);
            return;
        }
        String from = tr("unit.count", cost.getCount() * times);
        String to = tr("unit.count", times);
        int left = Math.round(x + (70 - width(from) - 18 - width(to)) / 2.0F);
        text(from, left, y + 6, color, PLAIN_SHADOW);
        arrow(left + width(from) + 4, y + 6, color);
        text(to, left + width(from) + 18, y + 6, color, PLAIN_SHADOW);
    }

    // ── 물물교환 ──

    private void drawBarter() {
        for (int i = 0; i < BARTER_HEADS.length; i++) text(tr("shop.head" + i), BARTER_HEADS[i][0], BARTER_HEADS[i][1], SOFT);
        for (int i = 0; i < ShopCatalog.BARTER.size(); i++) drawTrade(i, BARTER_ROWS[i][0], BARTER_ROWS[i][1]);
        drawSellAll();
    }

    /** 경험치 병과 썩은 살점을 가진 만큼 모두 팝니다. */
    private void drawSellAll() {
        int total = 0;
        List<String> goods = new ArrayList<>();
        List<Coin> flying = new ArrayList<>();
        for (int i = 0; i < ShopCatalog.BARTER.size(); i++) {
            ShopCatalog.Trade trade = ShopCatalog.BARTER.get(i);
            if (!trade.sells()) continue;
            ItemStack cost = this.sale.of(trade);
            int times = have(cost.getItem()) / cost.getCount();
            if (times < 1) continue;
            total += times * trade.result().get().getCount();
            goods.add(tr("item_count", name(cost), times * cost.getCount()));
            for (int j = 0; j < Math.min(9, 2 + times * 2); j++) flying.add(new Coin(BARTER_ROWS[i][0] + 42, BARTER_ROWS[i][1] + 4, seconds() + j * 0.05F, j));
        }
        int sum = total;
        int color = buyButton(SELL_X, SELL_Y, SELL_WIDTH, 17, sum == 0 ? null : () -> {
            send(Kind.SELL_ALL, 0, 0, 1, "sell");
            this.coins = flying;
            this.earned = sum;
            this.earnedAt = seconds();
        });
        if (sum == 0) {
            center(tr(flashing("sell") ? "shop.sell.done" : "shop.sell.none"), SELL_X, SELL_WIDTH, SELL_Y + 5, color, BUY_SHADOW);
            return;
        }
        String label = tr("shop.sell"), price = String.valueOf(sum);
        int left = SELL_X + (SELL_WIDTH - width(label) - 24 - width(price)) / 2;
        text(label, left, SELL_Y + 5, color, BUY_SHADOW);
        item(new ItemStack(Items.EMERALD), left + width(label) + 6, SELL_Y + 1, 14);
        text(price, left + width(label) + 24, SELL_Y + 5, WHITE, BUY_SHADOW);
        area(SELL_X, SELL_Y, SELL_WIDTH, 17, null, goods.toArray(String[]::new));
    }

    /** 판 값이 오른쪽 위로 날아갑니다. */
    private void drawCoins() {
        this.coins.removeIf(coin -> seconds() > coin.start + COIN_SECONDS);
        for (Coin coin : this.coins) {
            float k = (seconds() - coin.start) / COIN_SECONDS;
            if (k < 0.0F) continue;
            float gone = k * k * (3.0F - 2.0F * k), arc = Mth.sin(k * Mth.PI);
            item(new ItemStack(Items.EMERALD), Math.round(Mth.lerp(gone, coin.x, 268) + arc * (coin.index % 2 == 0 ? -20 : 14)), Math.round(Mth.lerp(gone, coin.y, 28) - arc * (10 + coin.index * 3)), 12);
        }
        float time = seconds() - this.earnedAt;
        if (time < 0.5F || time > 1.8F) return;
        String text = "+" + this.earned;
        outlined(text, 302 - width(text), 50 - Math.round(time * 3.0F), 0xA8F5C0);
    }

    private void drawTrade(int index, int x, int y) {
        ItemStack cost = this.sale.of(ShopCatalog.BARTER.get(index));
        ItemStack result = ShopCatalog.BARTER.get(index).result().get();
        String key = "barter" + index;
        int possible = limit(List.of(cost), result, ShopMenu.MAX_AMOUNT);
        boolean enough = possible > 0;
        int times = Math.max(1, Math.min(this.bundle.times, possible));
        if (area(x, y, 145, 24, enough ? () -> send(Kind.BARTER, index, 0, times, key) : null) && enough) rect(x, y, 145, 24, 0xFFF6D8);
        WindowArt.SLOT.draw(this.pose, x + 3, y + 3);
        stack(cost, cost.getCount() * times, x + 4, y + 4, !enough, false);
        (enough ? WindowArt.ARROW_ON : WindowArt.ARROW).draw(this.pose, x + 25, y + 8);
        WindowArt.SLOT.draw(this.pose, x + 41, y + 3);
        stack(result, result.getCount() * times, x + 42, y + 4, false, false);
        boolean traded = flashing(key);
        text(traded ? tr("shop.traded") : fit(name(result), 80), x + 63, y + 3, traded ? GREEN : INK);
        text(enough ? haveText(result.getItem()) : tr("shop.short"), x + 63, y + 14, enough ? SOFT : RED);
        if (this.stock.deals().stream().anyMatch(deal -> deal.is(ShopDeal.Kind.BARTER, index))) tag(WindowArt.TAG, tr("shop.deal"), x + 145, y + 11);
    }

    // ── 특가 ──

    private static String dealTag(ShopDeal deal) {
        int count = deal.result().getCount();
        if (count > deal.normalCount()) {
            return deal.normalCount() == 1 && count == 2 ? "1+1" : tr("shop.times", number((double) count / deal.normalCount()));
        }
        return "-" + Math.round((1.0F - (float) deal.cost().getCount() / deal.normalCost()) * 100.0F) + "%";
    }

    private static String dealName(ShopDeal deal) {
        return deal.kind() == ShopDeal.Kind.EGG ? shopName("egg." + ShopCatalog.EGGS.get(deal.index()).id()) : name(deal.result());
    }

    /** 새 물건이 들어올 때까지 남은 시간 */
    private void drawStrip(String label) {
        long left = Math.max(0L, this.stock.until() - this.minecraft.level.getGameTime()) / 20L;
        String clock = String.format(Locale.ROOT, "%d:%02d", left / 60, left % 60);
        text(label, 14, 51, CREAM, 0x2B1A12);
        text(clock, 298 - width(clock), 51, GOLD, 0x2B1A12);
        String refresh = tr("shop.refresh");
        int x = 292 - width(clock) - width(refresh);
        text(refresh, x, 51, CREAM, 0x2B1A12);
        drawRoll(x - 6);
    }

    /** 새로 뽑기 단추. 외상 장부로는 뽑을 수 없습니다. */
    private void drawRoll(int right) {
        ItemStack cost = this.sale.of(this.stock.rollCost());
        boolean enough = super.enough(List.of(cost), 1) && rolling() > SHUTTER_SECONDS;
        String label = tr("shop.roll"), price = String.valueOf(cost.getCount());
        int width = 34 + width(label) + width(price), x = right - width;
        int color = plainButton(x, ROLL_Y, width, 15, enough ? () -> {
            send(Kind.ROLL, 0, 0, 1, "roll");
            this.rolledAt = seconds();
        } : null);
        ShopParts.ROLL.draw(this.pose, x + 4, ROLL_Y + 3);
        text(label, x + 17, ROLL_Y + 4, color, enough ? PLAIN_SHADOW : NONE);
        item(cost, x + 18 + width(label), ROLL_Y + 1, 13);
        text(price, x + 31 + width(label), ROLL_Y + 4, enough ? WHITE : 0xFFD0C4, enough ? PLAIN_SHADOW : NONE);
        area(x, ROLL_Y, width, 15, null, tr("shop.roll.about"), tr("shop.roll.next", this.sale.of(this.stock.nextRollCost()).getCount()));
    }

    /** 물건을 새로 뽑을 때 칸마다 나무 덧문이 내려왔다 올라갑니다. */
    private void drawShutter(int x, int y, int width, int height, int index) {
        float time = rolling() - index % 4 * 0.06F;
        float shut = time < 0.25F ? time / 0.25F : time < 0.62F ? 1.0F : 1.0F - (time - 0.62F) / 0.3F;
        int down = Math.round(height * Mth.clamp(shut, 0.0F, 1.0F));
        if (down < 1) return;
        this.pose.pushPose();
        this.pose.translate(0.0D, 0.0D, 350.0D);
        clip(x, y, width, down);
        for (int top = y + down - height - 11 + height % 11; top < y + down; top += 11) {
            rect(x, top, width, 11, 0x92592C);
            rect(x, top, width, 1, 0xB3763D);
            rect(x, top + 10, width, 1, 0x6B3F20);
        }
        rect(x + 7, y, 4, down, 0x565D5B);
        rect(x + width - 11, y, 4, down, 0x565D5B);
        rect(x, y + down - 2, width, 2, 0x2B1A12);
        ShopParts.ROLL.draw(this.pose, x + width / 2 - 10, y + down - height / 2 - 10, 2);
        RenderSystem.disableScissor();
        this.pose.popPose();
    }

    private void drawDeals() {
        drawStrip(tr("shop.today"));
        for (int i = 0; i < this.stock.deals().size(); i++) {
            drawDeal(this.stock.deals().get(i), i, DEAL_CARDS[i][0], DEAL_CARDS[i][1]);
            drawShutter(DEAL_CARDS[i][0], DEAL_CARDS[i][1], 146, 76, i);
        }
    }

    private void drawDeal(ShopDeal deal, int index, int x, int y) {
        boolean gone = deal.left() < 1;
        int possible = limit(List.of(deal.cost()), deal.result(), Math.max(1, deal.left()));
        boolean enough = possible > 0;
        int times = Math.max(1, Math.min(this.bundle.times, possible));
        String key = "deal" + index;
        text(fit(dealName(deal), 104), x + 6, y + 5, INK);
        tag(WindowArt.TAG, gone ? tr("shop.sold_out") : dealTag(deal), x + 143, y + 1);

        item(deal.result(), x + 9, y + 23, 32);
        int count = deal.result().getCount() * times;
        if (count > 1) outlined(String.valueOf(count), x + 42 - width(String.valueOf(count)), y + 49, WHITE);
        if (gone) veil(x + 8, y + 22, 34, 34, 0x9ECDB483);
        area(x + 6, y + 20, 38, 38, null, name(deal.result()));

        if (times > 1) stack(deal.cost(), deal.cost().getCount() * times, x + 51, y + 20, false, false);
        else item(deal.cost(), x + 51, y + 20);
        area(x + 51, y + 20, 16, 16, null, name(deal.cost()));
        drawDealNumbers(deal, x + 74, y + 25, enough);

        text(tr("shop.left", deal.left()), x + 51, y + 42, gone ? RED : SOFT);
        text(haveText(deal.cost().getItem()), x + 7, y + 63, enough || gone ? SOFT : RED);
        int color = buyButton(x + 82, y + 55, 60, 18, enough && !gone ? () -> send(Kind.DEAL, index, 0, times, key) : null);
        String label = flashing(key) ? tr("shop.bought") : gone ? tr("shop.sold_out") : !enough ? tr("shop.short") : times > 1 ? tr("shop.buy_many", times) : tr("shop.buy");
        center(label, x + 82, 60, y + 60, color, BUY_SHADOW);
    }

    /** 원래 값에 줄을 긋고 새 값을 옆에 씁니다. */
    private void drawDealNumbers(ShopDeal deal, int x, int y, boolean enough) {
        String cost = String.valueOf(deal.cost().getCount());
        if (deal.cost().getCount() != deal.normalCost()) {
            x = struck(String.valueOf(deal.normalCost()), x, y);
            text(cost, x, y, enough ? GREEN : RED);
            return;
        }
        text(cost, x, y, enough ? GREEN : RED);
        x = struck(tr("unit.count", deal.normalCount()), x + width(cost) + 8, y);
        text(tr("unit.count", deal.result().getCount()), x, y, GREEN);
    }

    /** @return 화살표 다음 자리 */
    private int struck(String text, int x, int y) {
        int width = width(text) + 4;
        text(text, x, y, INK);
        for (int i = 0; i < width; i++) rect(x - 2 + i, y + 6 - Math.round(i / (width - 1.0F) * 6.0F), 1, 1, 0xD8483A);
        arrow(x + width, y, SOFT);
        return x + width + 13;
    }

    // ── 희귀 장터 ──

    private void drawRare() {
        drawStrip(tr(this.stock.isRareOpen() ? "shop.rare_open" : "shop.rare"));
        if (!this.stock.isRareOpen()) {
            center(tr("shop.closed0"), 72, 168, 131, INK);
            center(tr("shop.closed1"), 72, 168, 146, SOFT);
            center(tr("shop.closed2"), 72, 168, 157, SOFT);
            if (this.stock.wish() >= 0) center(tr("shop.wish.kept"), 72, 168, 172, GREEN);
            return;
        }
        for (int i = 0; i < this.stock.rare().size(); i++) {
            drawRareCard(this.stock.rare().get(i), i, RARE_X + i * RARE_STEP);
            if (i != this.stock.wish()) drawShutter(RARE_X + i * RARE_STEP, RARE_Y, RARE_WIDTH, 143, i);
        }
    }

    private void drawRareCard(ShopDeal deal, int index, int x) {
        boolean gone = deal.left() < 1;
        boolean enough = enough(List.of(deal.cost()), 1);
        String key = "rare" + index;
        String name = tr("shop.rare." + deal.name());
        if (gone) {
            center(tr("shop.gone"), x, RARE_WIDTH, RARE_Y + 28, 0xC9A9BD);
        } else {
            int bob = Math.round(Mth.sin(seconds() * 2.0F + index) * 1.4F);
            int count = deal.result().getCount();
            rect(x + 34, RARE_Y + 47, 24, 1, 0x25141F);
            item(deal.result(), x + 30, RARE_Y + 12 + bob, 32);
            if (count > 1) outlined(String.valueOf(count), x + 62 - width(String.valueOf(count)), RARE_Y + 38 + bob, WHITE);
            area(x + 28, RARE_Y + 10, 36, 38, null, name(deal.result()));
            drawWish(index, x);
        }
        center(name, x, RARE_WIDTH, RARE_Y + 67, INK);
        String about = deal.name().equals("tokens") ? tokensAbout(deal)
                : deal.name().equals("statue") ? name(deal.result()) : tr("shop.rare." + deal.name() + ".desc");
        List<String> lines = wrap(about, 80);
        for (int i = 0; i < Math.min(3, lines.size()); i++) center(lines.get(i), x, RARE_WIDTH, RARE_Y + 79 + i * 10, SOFT);
        center(gone ? tr("shop.only_one") : haveText(deal.cost().getItem()), x, RARE_WIDTH, RARE_Y + 110, gone || enough ? SOFT : RED);

        Runnable buy = enough && !gone ? () -> send(Kind.RARE, index, 0, 1, key) : null;
        int color = buyButton(x + 7, RARE_Y + 119, 78, 19, buy);
        if (gone) {
            center(tr(flashing(key) ? "shop.bought" : "shop.sold_out"), x + 7, 78, RARE_Y + 124, color, BUY_SHADOW);
            return;
        }
        String price = String.valueOf(deal.cost().getCount());
        int left = Math.round(x + 46 - (20 + width(price)) / 2.0F);
        item(deal.cost(), left, RARE_Y + 120);
        text(price, left + 20, RARE_Y + 124, enough ? WHITE : 0xFFD0C4, BUY_SHADOW);
        area(x + 7, RARE_Y + 119, 78, 19, buy, tr("item_count", name(deal.cost()), price));
    }

    /** 하트를 누르면 사슬이 감기고 자물쇠가 떨어져 잠깁니다. 잠긴 물건은 물건이 바뀌어도 남습니다. */
    private void drawWish(int index, int x) {
        boolean on = this.stock.wish() == index;
        String key = "wish" + index;
        if (on) {
            float time = flashing(key) ? (1.0F - flashLeft()) * 1.3F : 10.0F;
            float drop = Math.min(1.0F, time / 0.26F);
            float shake = drop < 1.0F ? 0.0F : Mth.sin(time * 36.0F) * Math.max(0.0F, 1.0F - (time - 0.26F) / 0.42F) * 3.0F;
            this.pose.pushPose();
            this.pose.translate(0.0D, 0.0D, 200.0D);
            for (int i = 0; i < Math.min(6, Math.round(8.4F * drop)); i++) {
                ShopParts.CHAIN.draw(this.pose, x + 4 + i * 7, RARE_Y + 51);
                ShopParts.CHAIN.draw(this.pose, x + 80 - i * 7, RARE_Y + 51);
            }
            ShopParts.GLOW.frame(this.pose, x + 1, RARE_Y + 1, 90, 141);
            (time < 0.33F ? ShopParts.LOCK_OFF : ShopParts.LOCK_ON).draw(this.pose, x + 36 + Math.round(shake), RARE_Y + 38 - Math.round((1.0F - drop * drop) * 44.0F), 2);
            this.pose.popPose();
        }
        boolean over = area(x + 4, RARE_Y + 31, 19, 18, click(() -> send(Kind.WISH, index, 0, 1, key)), on ? new String[]{tr("shop.wish.off")} : new String[]{tr("shop.wish.on"), tr("shop.wish.about")});
        rect(x + 5, RARE_Y + 32, 17, 16, 0x2B1A12);
        rect(x + 6, RARE_Y + 33, 15, 14, over ? 0x6E4160 : 0x4B2C45);
        (on ? ShopParts.HEART : ShopParts.HEART_OFF).draw(this.pose, x + 9, RARE_Y + 36);
    }

    private static String tokensAbout(ShopDeal deal) {
        String turret = ShopCatalog.TOKENS.stream().filter(tokens -> tokens.high().get() == deal.result().getItem())
                .map(tokens -> shopName("egg." + tokens.turret() + ".short")).findFirst().orElse("");
        return tr("shop.rare.tokens.desc", turret, deal.result().getCount());
    }

    // ── 투사체 ──

    private static String shotId(int index) {
        return ShotUpgrades.ALL.get(index);
    }

    private static String shotName(int index, int stage) {
        return shopName("shot." + shotId(index) + "." + stage);
    }

    private static String shotIcon(int index, int stage) {
        return stage == ShotUpgrades.PERMANENT ? PERMANENT_ICONS[index] : "shot_" + shotId(index) + "_" + stage;
    }

    private int nextStage(int index) {
        return Math.min(ShotUpgrades.maxLevel(shotId(index)), this.state.shotLevel(shotId(index)) + 1);
    }

    private void pickShot(int index, int stage) {
        this.shot = index;
        this.stage = stage;
        this.sure = false;
        this.shownAt = seconds();
    }

    private void drawShots() {
        for (int i = 0; i < ShotUpgrades.ALL.size(); i++) drawShotRow(i, 46 + i * 22);
        int max = ShotUpgrades.maxLevel(shotId(this.shot));
        int bought = this.state.shotLevel(shotId(this.shot));
        boolean off = this.state.isPermanentOff(shotId(this.shot));
        drawScene(this.stage == ShotUpgrades.PERMANENT && off ? ShotUpgrades.PLUS : this.stage);
        for (int i = 1; i <= ShotUpgrades.PERMANENT; i++) {
            (bought >= i ? WindowArt.LINK_ON : i <= max ? WindowArt.LINK_OFF : WindowArt.LINK_SHUT).link(this.pose, NODE_X + i * NODE_STEP - 30, NODE_Y + 9, 31, 4);
        }
        for (int i = 0; i <= ShotUpgrades.PERMANENT; i++) drawShotNode(i, NODE_X + i * NODE_STEP, max, bought, off);
        drawShotDetail(bought, off);
    }

    private void drawShotRow(int index, int y) {
        boolean on = index == this.shot;
        boolean over = area(8, y, 88, 21, on ? null : click(() -> pickShot(index, nextStage(index))));
        rect(8, y, 88, 21, on ? 0xF8EDCD : over ? 0xE6CF9D : 0xD3BD8B);
        if (on) rect(8, y, 3, 21, 0xB98322);
        icon(shotIcon(index, 0), 13, y + 2, 16, 1.0F);
        text(shotName(index, 0), 32, y + 3, INK);
        for (int i = 0; i < ShotUpgrades.maxLevel(shotId(index)); i++) {
            boolean got = this.state.shotLevel(shotId(index)) > i;
            rect(32 + i * 13, y + 14, 11, 4, 0x6B3F20);
            rect(33 + i * 13, y + 15, 9, 2, !got ? 0xB59B68 : i == 2 ? 0x8FDCEA : 0xE9B949);
        }
    }

    private void drawShotNode(int stage, int x, int max, int bought, boolean off) {
        int labelColor = stage > max ? SHUT : stage == this.stage ? GOLD : CREAM;
        center(tr("shop.stage" + stage), x - 14, 50, 113, labelColor);
        if (stage > max) {
            WindowArt.NODE_SHUT.draw(this.pose, x, NODE_Y);
            center("-", x, 23, NODE_Y + 8, SHUT);
            center(tr("shop.none"), x - 14, 50, NODE_Y + 26, SHUT);
            return;
        }
        NodeState node = bought >= stage ? stage == ShotUpgrades.PERMANENT ? NodeState.MAX : NodeState.OWN : bought == stage - 1 ? NodeState.OPEN : NodeState.LOCK;
        node(node, shotIcon(this.shot, stage), x, NODE_Y, stage == this.stage, "", shotName(this.shot, stage),
                node == NodeState.OPEN && enough(this.sale.of(ShopCatalog.shotPrice(stage)), 1), flashing("shot" + this.shot + stage), () -> pickShot(this.shot, stage));
        if (stage == ShotUpgrades.PERMANENT && bought >= stage && off) WindowArt.CROSS.draw(this.pose, x + 15, NODE_Y - 2);
        center(shotName(this.shot, stage), x - 14, 50, NODE_Y + 26, labelColor);
    }

    private void drawShotDetail(int bought, boolean off) {
        int stage = this.stage;
        text(shotName(this.shot, stage), 105, 167, INK);
        paragraph(shopName("shot." + shotId(this.shot) + "." + stage + ".desc"), 105, 179, 194, SOFT, 2);
        String key = "shot" + this.shot + stage;
        if (bought >= stage) {
            WindowArt.CHECK.draw(this.pose, 105, 206);
            boolean permanent = stage == ShotUpgrades.PERMANENT;
            text(tr(stage == 0 ? "shop.have_already" : flashing(key) ? "shop.bought" : permanent ? off ? "off" : "on" : "shop.owned"), 119, 206, GREEN);
            if (!permanent) return;
            int index = this.shot;
            int color = plainButton(239, 200, 60, 18, () -> ScreensNetwork.sendToServer(new ShopAction(this.menu.containerId, Kind.SHOT_SWITCH, index, 0, 1)));
            center(tr(off ? "shop.turn_on" : "shop.turn_off"), 239, 60, 205, color, PLAIN_SHADOW);
            return;
        }
        if (bought < stage - 1) {
            WindowArt.LOCK.draw(this.pose, 105, 205);
            text(tr("shop.need_stage" + (stage - 1)), 118, 206, RED);
            return;
        }
        ItemStack price = this.sale.of(ShopCatalog.shotPrice(stage)).get(0);
        boolean enough = enough(List.of(price), 1);
        text(haveText(price.getItem()), 105, 206, enough ? SOFT : RED);
        Runnable buy = !enough ? null : () -> {
            if (stage == ShotUpgrades.PERMANENT && !this.sure) {
                this.sure = true;
                return;
            }
            send(Kind.SHOT, this.shot, 0, 1, key);
            this.sure = false;
        };
        if (this.sure) {
            center(tr("sure"), 225, 74, 205, warnButton(225, 200, 74, 18, buy), 0x4A1512);
            return;
        }
        int color = buyButton(225, 200, 74, 18, buy);
        item(price, 230, 201);
        text(String.valueOf(price.getCount()), 248, 205, enough ? WHITE : 0xFFD0C4, BUY_SHADOW);
        text(tr(enough ? "shop.buy" : "shop.few"), 270, 205, color, BUY_SHADOW);
    }

    /** 고른 단계가 땅에 얼마나 남는지 보여 주는 작은 장면 */
    private void drawScene(int stage) {
        float time = seconds() - this.shownAt;
        if (stage < ShotUpgrades.PERMANENT) time %= SCENE_LOOP[stage];
        float landed = time - FLY_SECONDS;
        float keep = SCENE_KEEP[stage];
        float grow = landed < 0.0F ? 0.0F : Math.min(1.0F, landed / 0.5F) * (landed > keep ? Math.max(0.0F, 1.0F - (landed - keep) / 0.8F) : 1.0F);
        int center = SCENE_X + SCENE_WIDTH / 2;

        clip(SCENE_X, SCENE_Y, SCENE_WIDTH, SCENE_HEIGHT);
        if (stage >= ShotUpgrades.PLUS) drawGround(grow);
        if (landed < 0.0F) {
            float fly = time / FLY_SECONDS;
            icon(shotIcon(this.shot, 0), Math.round(SCENE_X + 6 + (center - 20 - SCENE_X) * fly), Math.round(GROUND_Y - 34 + 18 * fly * fly), 16, 1.0F);
        } else if (stage > 0 && grow > 0.0F) {
            drawTrace(stage, grow, center);
        }
        if (stage == ShotUpgrades.PERMANENT && landed > 0.0F) drawNight(landed);
        RenderSystem.disableScissor();

        String left = stage == 0 ? tr("shop.trace_none") : landed < 0.0F ? tr("shop.trace_fly") : stage == ShotUpgrades.PERMANENT ? tr("shop.trace_forever")
                : landed > keep ? tr("shop.trace_gone") : tr("shop.trace_left", Math.max(1, Mth.ceil(TRACE_SECONDS[stage] * (1.0F - landed / keep))));
        WindowArt.TIP.stretch(this.pose, SCENE_X + 3, SCENE_Y + 3, width(left) + 10, 15, 3);
        text(left, SCENE_X + 8, SCENE_Y + 7, stage == ShotUpgrades.PERMANENT ? GOLD : CREAM);
    }

    private void drawGround(float grow) {
        WindowArt.bind(WindowArt.gui("ground"));
        for (int i = 0; i < GROUND_TILES; i++) {
            float far = Math.abs(i - (GROUND_TILES - 1) / 2.0F) / (GROUND_TILES / 2.0F);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, Mth.clamp((grow - far * 0.6F) * 4.0F, 0.0F, 1.0F));
            GuiComponent.blit(this.pose, GROUND_X + i * 16, GROUND_Y, this.shot * 16, 0, 16, 16, 144, 16);
        }
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void drawTrace(int stage, float grow, int center) {
        String icon = shotIcon(this.shot, Math.min(stage, ShotUpgrades.PLUS));
        boolean floating = shotId(this.shot).equals(ShotUpgrades.BOLT) && stage >= ShotUpgrades.PLUS;
        float alpha = Math.min(1.0F, grow * 1.5F);
        int size = Math.max(1, Math.round(32.0F * grow));
        clip(SCENE_X, SCENE_Y, SCENE_WIDTH, GROUND_Y + 1 - SCENE_Y);
        icon(icon, Math.round(center - size / 2.0F), GROUND_Y + 1 - size - (floating ? 9 : 0), size, alpha);
        if (stage >= ShotUpgrades.PLUS && !floating) {
            int top = Math.round(GROUND_Y + 1 - 16.0F * grow);
            icon(icon, center - 42, top, 16, alpha);
            icon(icon, center + 26, top, 16, alpha);
        }
        clip(SCENE_X, SCENE_Y, SCENE_WIDTH, SCENE_HEIGHT);
    }

    /** 영구 옵션: 밤이 여러 번 지나도 흔적이 그대로입니다. */
    private void drawNight(float landed) {
        float day = landed % 9.0F / 9.0F;
        float night = Math.max(0.0F, Mth.sin((day - 0.3F) * Mth.TWO_PI / 1.1F));
        if (night > 0.02F) rect(SCENE_X, SCENE_Y, SCENE_WIDTH, SCENE_HEIGHT, Math.round(night * 140.0F) << 24 | 0x161E42);
        if (night <= 0.35F) return;
        rect(276, 54, 9, 9, 0xF6F1E4);
        rect(276, 54, 5, 5, 0xFFFFFF);
        rect(281, 59, 2, 2, 0xCFC9BD);
        for (int[] star : new int[][]{{118, 62}, {150, 52}, {206, 56}, {226, 66}, {262, 70}}) rect(star[0], star[1], 1, 1, CREAM);
    }
}
