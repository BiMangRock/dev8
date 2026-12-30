package changmin.changmin_villager_turret.screens.client.window;

import net.minecraftforge.registries.ForgeRegistries;
import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.screens.menu.ShopMenu;
import changmin.changmin_villager_turret.screens.net.ShopAction.Kind;
import changmin.changmin_villager_turret.screens.shop.ShopCatalog;
import changmin.changmin_villager_turret.traps.TrapKind;
import changmin.changmin_villager_turret.traps.client.Shown;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 상점 창의 도구 쪽: 함정, 신호탄, 수리 키트, 수수께끼 알 */
final class ToolPage {

    private static final int COLUMNS = 3;
    private static final int INFO_X = 205;
    private static final int COST_Y = 175;
    private static final int QUANTITY_Y = 199;
    private static final int TIER_Y = 108;
    private static final float TIER_STEP = 24.75F;
    /** 산 뒤에 도안이 움직이는 모습을 보여 주는 시간(초) */
    private static final float SHOW_SECONDS = 2.4F;
    /** 보기 화면에 맞출 도안의 크기(너비, 높이 블록) */
    private static final Map<String, float[]> SIZES = Map.of("spike_trap", new float[]{1.3F, 0.75F}, "sticky_trap", new float[]{1.3F, 0.9F},
            "bomb_barrel", new float[]{1.1F, 1.4F}, "spring_pad", new float[]{1.3F, 0.9F}, "boulder_ramp", new float[]{2.2F, 1.2F},
            "snap_plant", new float[]{1.7F, 1.8F}, "decoy_dummy", new float[]{1.4F, 2.0F}, "repair_kit", new float[]{1.2F, 1.0F}, "mystery_egg", new float[]{0.8F, 0.9F});
    private static final float[] SIGNAL_SIZE = {0.95F, 0.7F};

    /** 산 뒤에 가시가 솟아 있는 시간(초) */
    private static final float SPIKE_SECONDS = 1.3F;
    /** 신호탄은 총구가 옆을 보게 돌려 놓습니다. */
    private static final float SIDE_TURN = 115.0F;
    private static final float FRONT_TURN = 25.0F;

    private final ShopScreen screen;
    private final Map<String, Piece> pieces = new HashMap<>();
    private int tool;
    private int tier;
    private int amount = 1;
    private float boughtAt = -SHOW_SECONDS;

    ToolPage(ShopScreen screen) {
        this.screen = screen;
    }

    void setAmount(int amount) {
        this.amount = amount;
    }

    private int tier(ShopCatalog.Tool tool) {
        return tool.tiers().size() > 1 ? this.tier : 0;
    }

    private static String id(ShopCatalog.Tool tool, int tier) {
        return ForgeRegistries.ITEMS.getKey(tool.result(tier).getItem()).getPath();
    }

    void draw() {
        for (int i = 0; i < ShopCatalog.TOOLS.size(); i++) drawCard(i, 9 + i % COLUMNS * 63, 46 + i / COLUMNS * 44);
        ShopScreen s = this.screen;
        ShopCatalog.Tool tool = ShopCatalog.TOOLS.get(this.tool);
        int tier = tier(tool);
        ItemStack result = tool.result(tier);
        drawModel(tool, tier);
        if (tool.count() > 1) s.tag(WindowArt.TAG_NEW, TurretWindow.tr("shop.tool.count", tool.count()), 302, 49);
        if (tool.tiers().size() > 1) s.tag(WindowArt.TAG_NEW, TurretWindow.tr("shop.tool.tier", tier + 1), 302, 49);
        s.text(s.fit(TurretWindow.name(result), 97), INFO_X, 132, TurretWindow.INK);
        String about = "changmin_villager_turret.shop.tool." + tool.id() + (tool.tiers().size() > 1 ? "_" + (tier + 1) : "") + ".desc";
        s.paragraph(TurretWindow.plain(about), INFO_X, 144, 95, TurretWindow.SOFT, 3);
        drawBuy(tool, tier, result);
    }

    private void pick(int tool, int tier) {
        this.tool = tool;
        this.tier = tier;
        this.amount = this.screen.bundle();
        this.boughtAt = -SHOW_SECONDS;
        this.screen.resetSpin();
    }

    private void drawCard(int index, int x, int y) {
        ShopScreen s = this.screen;
        ShopCatalog.Tool tool = ShopCatalog.TOOLS.get(index);
        boolean on = index == this.tool;
        boolean over = s.area(x, y, 61, 42, s.click(() -> pick(index, this.tier)));
        (on ? WindowArt.CARD_ON : over ? WindowArt.CARD_HOVER : WindowArt.CARD).draw(s.gui, x, y);
        s.center(TurretWindow.plain("changmin_villager_turret.shop.tool." + tool.id() + ".short"), x, 61, y + 3, TurretWindow.INK);
        s.item(tool.result(tier(tool)), x + 5, y + 13, 26);
        ItemStack cost = s.sale().of(tool.cost(tier(tool)));
        s.stack(cost, cost.getCount(), x + 40, y + 19, !s.enough(List.of(cost), 1), false);
    }

    private void drawModel(ShopCatalog.Tool tool, int tier) {
        ShopScreen s = this.screen;
        String id = id(tool, tier);
        float[] size = SIZES.getOrDefault(id, SIGNAL_SIZE);
        float since = TurretWindow.seconds() - this.boughtAt;
        boolean showing = since < SHOW_SECONDS, sideways = !SIZES.containsKey(id);
        Piece piece = this.pieces.computeIfAbsent(id + showing, key -> new Piece(id, showing ? "use" : "idle", !showing));
        int height = tool.tiers().size() > 1 ? TIER_Y - 46 : 82;
        Piece extra = id.equals(TrapKind.BOULDER.id) ? this.pieces.computeIfAbsent("boulder", key -> new Piece("boulder", "idle", true)) : null;
        s.piece(piece, extra, (showing ? since : TurretWindow.seconds()) * 20.0F, bone -> since < SPIKE_SECONDS || Shown.aboveGround(bone), sideways ? SIDE_TURN : FRONT_TURN,
                size[0], size[1], 201, 46, 103, height);
        for (int i = 0; tool.tiers().size() > 1 && i < tool.tiers().size(); i++) drawTier(tool, i);
    }

    private void drawTier(ShopCatalog.Tool tool, int tier) {
        ShopScreen s = this.screen;
        int x = 204 + (int) (tier * TIER_STEP);
        boolean on = tier == this.tier;
        boolean over = s.area(x, TIER_Y, 23, 18, on ? null : s.click(() -> pick(this.tool, tier)), TurretWindow.name(tool.result(tier)));
        (on || over ? WindowArt.CARD_HOVER : WindowArt.CARD).stretch(s.gui, x, TIER_Y, 23, 18, 4);
        if (on) ShopParts.GLOW.frame(s.gui, x, TIER_Y, 23, 18);
        ShopParts.head(tier).draw(s.gui, x + 5, TIER_Y + 3);
    }

    private void drawBuy(ShopCatalog.Tool tool, int tier, ItemStack result) {
        ShopScreen s = this.screen;
        ItemStack cost = s.sale().of(tool.cost(tier));
        int limit = s.limit(List.of(cost), result, ShopMenu.MAX_AMOUNT);
        this.amount = Math.max(1, Math.min(this.amount, Math.max(1, limit)));
        boolean enough = limit > 0;
        WindowArt.SLOT.draw(s.gui, INFO_X, COST_Y);
        s.stack(cost, cost.getCount() * this.amount, INFO_X + 1, COST_Y + 1, !enough, true);
        s.text(s.fit(TurretWindow.name(cost), 76), INFO_X + 21, COST_Y + 1, TurretWindow.INK);
        s.text(s.haveText(cost.getItem()), INFO_X + 21, COST_Y + 11, enough ? TurretWindow.GREEN : TurretWindow.RED);

        int step = Screen.hasShiftDown() ? 10 : 1;
        s.center("-", INFO_X, 13, QUANTITY_Y + 5, s.plainButton(INFO_X, QUANTITY_Y, 13, 18, this.amount > 1 ? () -> this.amount -= step : null));
        s.center(String.valueOf(this.amount), INFO_X + 13, 13, QUANTITY_Y + 5, TurretWindow.INK);
        s.center("+", INFO_X + 26, 13, QUANTITY_Y + 5, s.plainButton(INFO_X + 26, QUANTITY_Y, 13, 18, this.amount < limit ? () -> this.amount += step : null));
        String key = "tool" + this.tool;
        int color = s.buyButton(246, QUANTITY_Y, 55, 18, enough ? () -> {
            s.send(Kind.TOOL, this.tool, tier, this.amount, key);
            this.amount = s.bundle();
            this.pieces.remove(id(tool, tier) + true);
            this.boughtAt = TurretWindow.seconds();
        } : null);
        s.center(TurretWindow.tr(s.flashing(key) ? "shop.bought" : enough ? "shop.buy" : "shop.short"), 246, 55, QUANTITY_Y + 5, color, TurretWindow.BUY_SHADOW);
    }
}
