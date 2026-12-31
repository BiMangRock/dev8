package changmin.changmin_villager_turret.dare.client;

import changmin.changmin_villager_turret.dare.abyss.client.AbyssView;
import changmin.changmin_villager_turret.dare.backroom.Bet;
import changmin.changmin_villager_turret.dare.vow.Vow;
import changmin.changmin_villager_turret.roulette.client.RouletteHud;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** 왼쪽 위의 작은 판: 지키고 있는 서약과 걸어 둔 내기 */
public final class PlateHud {

    private static final long STALE_MS = 3000L;
    private static final long RESULT_MS = 4000L;
    private static final int CREAM = 0xFDF3D4;
    private static final int GOLD = 0xFFE08A;
    private static final int DARK = 0x140A1E;
    private static final int X = 6;
    private static final int COLUMNS = 4;
    /** 보스 체력 막대가 끝나는 높이. 넓은 판은 그 아래에 둡니다. */
    private static final int BELOW_BOSS = 80;

    private static CompoundTag vows = new CompoundTag();
    private static long vowsAt;
    private static CompoundTag bet = new CompoundTag();
    private static long betAt;

    private PlateHud() {}

    static void vows(CompoundTag news) {
        vows = news;
        vowsAt = Util.getMillis();
    }

    static void bet(CompoundTag news) {
        bet = news;
        betAt = Util.getMillis();
    }

    static void render(Pen pen) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.renderDebug || AbyssView.covers()) return;
        int y = Math.max(6, RouletteHud.bottom() + 4);
        long now = Util.getMillis();
        int mask = vows.getInt("Mask");
        if (mask != 0 && now - vowsAt < STALE_MS) y = drawVows(pen, mask, y);
        if (!bet.contains("Stake")) return;
        long since = now - betAt;
        if (since < (bet.getInt("Result") == 0 ? STALE_MS : RESULT_MS)) drawBet(pen, Math.max(y, BELOW_BOSS));
    }

    private static int drawVows(Pen pen, int mask, int y) {
        List<Vow> kept = new ArrayList<>();
        for (Vow vow : Vow.values()) if (vow.in(mask)) kept.add(vow);
        String times = I18n.get("changmin_villager_turret.dare.vow.hud", Vow.times(mask));
        int width = Math.max(Math.min(COLUMNS, kept.size()) * 18 + 8, pen.width(times) + 12);
        int rows = (kept.size() + COLUMNS - 1) / COLUMNS * 18;
        pen.frame(X, y, width, 19 + rows, 0xFFA98BD6, 0xD822142E);
        for (int i = 0; i < kept.size(); i++) pen.icon(kept.get(i).icon, X + 5 + i % COLUMNS * 18, y + 5 + i / COLUMNS * 18, 16);
        pen.text(times, X + 6, y + 7 + rows, GOLD, DARK);
        y += 22 + rows;
        if (Vow.FIVE_TURRETS.in(mask)) {
            int turrets = vows.getInt("Turrets");
            boolean full = turrets >= Vow.MOST_TURRETS;
            String text = I18n.get("changmin_villager_turret.dare.vow." + (full ? "full" : "turrets"), turrets, Vow.MOST_TURRETS);
            pen.frame(X, y, pen.width(text) + 12, 14, full ? 0xFFE0705A : 0xFFA98BD6, 0xD822142E);
            pen.text(text, X + 6, y + 3, full ? 0xFFB7A6 : CREAM, DARK);
            y += 17;
        }
        return y;
    }

    private static void drawBet(Pen pen, int y) {
        Bet kind = Bet.byId(bet.getInt("Kind"));
        int result = bet.getInt("Result"), stake = bet.getInt("Stake");
        String name = I18n.get("changmin_villager_turret.dare." + kind.key());
        String state = I18n.get("changmin_villager_turret.dare.bet." + (result == 1 ? "won" : result == 2 ? "lost" : bet.getBoolean("Fighting") ? "keeping" : "waiting"));
        String win = String.valueOf(kind.prize(stake));
        int money = pen.width(String.valueOf(stake)) + pen.width(win) + 34;
        int width = 32 + Math.max(pen.width(name), pen.width(state) + 10 + money);
        pen.frame(X, y, width, 32, result == 2 ? 0xFFE0705A : 0xFFB07A2A, 0xE011302E);
        pen.icon(kind.icon, X + 5, y + 6, 20);
        pen.text(name, X + 29, y + 5, CREAM, DARK);
        pen.text(state, X + 29, y + 18, result == 2 ? 0xFFB7A6 : 0x8FE07A, DARK);
        int x = X + 29 + pen.width(state) + 8;
        pen.item(new ItemStack(Items.EMERALD), x, y + 15, 13);
        pen.text(String.valueOf(stake), x + 14, y + 18, result == 2 ? 0x9A9A9A : CREAM, DARK);
        int next = x + 14 + pen.width(String.valueOf(stake)) + 4;
        pen.rect(next, y + 21, 6, 1, 0xFFFFE08A);
        for (int i = 0; i < 3; i++) pen.rect(next + 5 + i, y + 19 + i, 1, 5 - i * 2, 0xFFFFE08A);
        pen.text(win, next + 12, y + 18, result == 2 ? 0x9A9A9A : GOLD, DARK);
    }
}
