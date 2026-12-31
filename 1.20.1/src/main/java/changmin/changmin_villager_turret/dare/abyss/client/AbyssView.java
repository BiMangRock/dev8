package changmin.changmin_villager_turret.dare.abyss.client;

import changmin.changmin_villager_turret.dare.abyss.AbyssRun;
import changmin.changmin_villager_turret.dare.abyss.Curse;
import changmin.changmin_villager_turret.dare.client.Pen;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** 가까운 심연의 지금 모습(서버가 0.5초마다 알려 줌)과, 싸우는 동안의 화면 표시 */
public final class AbyssView {

    private static final long STALE_MS = 3000L;
    private static final int LILAC = 0xE9C8FF;
    private static final int CREAM = 0xFDF3D4;
    private static final int DARK = 0x140A1E;
    private static final int WIDE = 150;
    private static final int ICONS = 4;
    private static final int MOST_ICONS = 16;
    /** 보스 체력 막대가 끝나는 높이. 넓은 판은 그 아래에 둡니다. */
    private static final int BELOW_BOSS = 80;

    private static CompoundTag data = new CompoundTag();
    private static long receivedAt;
    /** 창을 스스로 연 것은 한 번뿐. 닫으면 문을 눌러 다시 엽니다. */
    private static String shown = "";

    private AbyssView() {}

    public static void receive(CompoundTag news) {
        data = news;
        receivedAt = Util.getMillis();
        if (!isOn()) {
            shown = "";
            return;
        }
        String now = data.getInt("Villager") + "/" + floor() + "/" + step();
        if (!needsMe() || now.equals(shown) || Minecraft.getInstance().screen != null) return;
        shown = now;
        AbyssScreen.open();
    }

    static boolean isOn() {
        return data.contains("Villager") && Util.getMillis() - receivedAt < STALE_MS;
    }

    /** 내가 골라야 하는 것이 있는지 */
    static boolean needsMe() {
        Minecraft mc = Minecraft.getInstance();
        if (!isOn() || mc.player == null || !data.hasUUID("Runner")) return false;
        UUID runner = data.getUUID("Runner");
        return runner.equals(mc.player.getUUID()) && (step() == AbyssRun.Step.FORK || step() == AbyssRun.Step.REST && data.contains("Offer"));
    }

    /** 룰렛 창을 여는 키를 눌렀을 때. 심연이면 true */
    public static boolean openByKey() {
        if (!isOn()) return false;
        AbyssScreen.open();
        return true;
    }

    static AbyssRun.Step step() { return AbyssRun.Step.values()[data.getInt("Step")]; }
    static int floor() { return data.getInt("Floor"); }
    static int villager() { return data.getInt("Villager"); }
    static int times() { return Math.max(1, data.getInt("Times")); }
    static int amount(String prize) { return data.getInt(prize); }

    static float left() {
        float gone = Minecraft.getInstance().isPaused() ? 0.0F : (Util.getMillis() - receivedAt) / 50.0F;
        return Math.max(0.0F, data.getInt("Left") - Math.min(20.0F, gone));
    }

    static List<Curse> curses() {
        List<Curse> curses = new ArrayList<>(Arrays.stream(data.getIntArray("Curses")).mapToObj(Curse::byId).toList());
        Arrays.stream(data.getIntArray("Extra")).mapToObj(Curse::byId).forEach(curses::add);
        return curses;
    }

    static List<Curse> offer() {
        return data.contains("Offer") ? Arrays.stream(data.getIntArray("Offer")).mapToObj(Curse::byId).toList() : List.of();
    }

    static List<ItemStack> prizes() {
        List<ItemStack> prizes = new ArrayList<>();
        prizes.add(new ItemStack(changmin.changmin_villager_turret.rewards.RewardsModule.UNIVERSAL_TOKEN_HIGH.get(), Math.max(1, amount("TOKENS"))));
        prizes.add(new ItemStack(changmin.changmin_villager_turret.registry.ModItems.CONDENSED_EMERALD.get(), Math.max(1, amount("EMERALDS"))));
        prizes.add(new ItemStack(changmin.changmin_villager_turret.rewards.RewardsModule.COURAGE_MEDAL.get(), Math.max(1, amount("MEDALS"))));
        return prizes;
    }

    static final String[] PRIZES = {"TOKENS", "EMERALDS", "MEDALS"};

    // ── 화면 표시 ──

    /** 전투 현황판과 룰렛 표시를 대신합니다. 심연이면 true */
    public static boolean covers() {
        return isOn();
    }

    /** @return 그린 것의 맨 아래 */
    public static int render(Pen pen, int width, int top) {
        boolean fight = step() == AbyssRun.Step.FIGHT;
        boolean dream = fight && Live.has(Minecraft.getInstance().player, Fx.ALL_A_DREAM);
        int c = width / 2;
        int x = c - WIDE / 2;
        pen.rect(x - 1, top - 1, WIDE + 2, 27, 0xFF0A0512);
        pen.frame(x, top, WIDE, 25, 0xFF8A4FD0, 0xF21A0F28);
        for (int i = 0; i < 4; i++) pen.rect(i % 2 == 0 ? x : x + WIDE - 2, top + (i < 2 ? 0 : 23), 2, 2, 0xFFE9C8FF);
        String title = tr(fight ? "hud_floor" : step() == AbyssRun.Step.FORK ? "hud_fork" : "hud_rest", floor());
        pen.text(title, x + 7, top + 5, LILAC, DARK);
        String time = dream ? "?:??" : clock();
        pen.right(time, x + WIDE - 7, top + 5, left() < 200 && !dream && fight ? 0xFFB7A6 : CREAM, DARK);
        pen.rect(x + 6, top + 16, WIDE - 12, 5, 0xFF0A0512);
        float share = dream ? 1.0F : Math.min(1.0F, left() / Math.max(1, data.getInt("Total")));
        pen.rect(x + 7, top + 17, Math.round((WIDE - 14) * share), 3, dream ? 0xFF5B4A70 : 0xFFB06CFF);
        int bottom = top + 27;
        if (fight) {
            String foes = dream ? "?" : String.valueOf(data.getInt("Foes"));
            String text = tr("hud_foes", foes);
            int w = pen.width(text) + 10;
            pen.frame(c - w / 2, bottom, w, 13, 0xFF5A3A80, 0xE01A0F28);
            pen.center(text, c, bottom + 3, CREAM, DARK);
            bottom += 14;
        } else if (needsMe() && Minecraft.getInstance().screen == null) {
            pen.center(tr("hud_open"), c, bottom + 3, 0xFFE08A, DARK);
            bottom += 13;
        }
        corner(pen);
        return bottom;
    }

    /** 왼쪽 위: 쌓인 저주와 쌓인 보상 */
    private static void corner(Pen pen) {
        List<Curse> curses = curses();
        int y = 6;
        if (!curses.isEmpty()) {
            int columns = Math.min(ICONS, curses.size());
            int shown = Math.min(MOST_ICONS, curses.size());
            int rows = (shown + ICONS - 1) / ICONS;
            int w = Math.max(pen.width(tr("hud_curses")) + 10, columns * 17 + 7);
            pen.frame(4, y, w, 15 + rows * 17, 0xFF8A4FD0, 0xD81A0F28);
            pen.text(tr("hud_curses"), 9, y + 4, 0xB69CCB, 0);
            if (curses.size() > shown) pen.right("+" + (curses.size() - shown), 4 + w - 5, y + 4, 0xFFE08A, 0);
            for (int i = 0; i < shown; i++) pen.icon(curses.get(i).fx, 8 + i % ICONS * 17, y + 14 + i / ICONS * 17, 16);
            y += 18 + rows * 17;
        }
        y = Math.max(y, BELOW_BOSS);
        List<ItemStack> prizes = prizes();
        pen.frame(4, y, 118, 34, 0xFF8A4FD0, 0xD81A0F28);
        pen.text(tr("hud_prizes"), 9, y + 4, 0xB69CCB, 0);
        if (times() > 1) pen.right(tr("times", times()), 117, y + 4, 0xFFE08A, 0);
        for (int i = 0; i < prizes.size(); i++) {
            pen.item(prizes.get(i), 8 + i * 38, y + 14, 16);
            pen.text("x" + amount(PRIZES[i]), 25 + i * 38, y + 19, CREAM, DARK);
        }
    }

    static String clock() {
        int left = (int) Math.ceil(left() / 20.0F);
        return String.format("%d:%02d", left / 60, left % 60);
    }

    static String tr(String key, Object... args) {
        return I18n.get("changmin_villager_turret.dare.abyss." + key, args);
    }
}
