package changmin.changmin_villager_turret.dare.devil.client;

import changmin.changmin_villager_turret.dare.client.Pen;
import changmin.changmin_villager_turret.dare.devil.Attack;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.nbt.CompoundTag;

/** 악마 본체와 싸우는 동안 화면 위의 체력 막대와 다음 공격 알림 */
public final class DuelHud {

    /** 이 아래부터 다른 표시를 그릴 수 있습니다. */
    public static final int BOTTOM = 62;
    private static final long STALE_MS = 2000L;
    private static final int WIDE = 192;
    private static final int CREAM = 0xFDF3D4;
    private static final int GOLD = 0xFFE08A;
    private static final int DARK = 0x1A060A;
    private static final int[] COLORS = {0, 0xFFE05A3A, 0xFFC0283A, 0xFF9A1C66};

    private static CompoundTag data = new CompoundTag();
    private static long receivedAt;
    private static float trail = 1.0F;
    private static long drawnAt;

    private DuelHud() {}

    public static void receive(CompoundTag news) {
        if (!isOn()) trail = 1.0F;
        data = news;
        receivedAt = Util.getMillis();
    }

    public static boolean isOn() {
        return data.contains("Devil") && Util.getMillis() - receivedAt < STALE_MS;
    }

    private static String tr(String key, Object... args) {
        return I18n.get("changmin_villager_turret.dare.duel." + key, args);
    }

    public static void render(Pen pen, int width) {
        Minecraft mc = Minecraft.getInstance();
        if (!isOn() || mc.player == null || mc.options.renderDebug) return;
        long now = Util.getMillis();
        float share = data.getFloat("Health");
        float step = Math.min(200L, now - drawnAt) / 1000.0F * 0.25F;
        drawnAt = now;
        trail = trail <= share ? share : Math.max(share, trail - step);
        float gone = mc.isPaused() ? 0.0F : Math.min(10.0F, (now - receivedAt) / 50.0F);
        int phase = Math.max(1, Math.min(3, data.getInt("Phase"))), last = data.getInt("Last"), stun = data.getInt("Stun");
        int c = width / 2, x = c - WIDE / 2, y = 14;

        pen.center(tr("name", phase), c, 4, GOLD, DARK);
        pen.rect(x - 2, y - 1, WIDE + 4, 12, 0xFF1A060A);
        pen.rect(x - 1, y, WIDE + 2, 10, 0xFFE9B94A);
        pen.rect(x, y + 1, WIDE, 8, 0xFF2B0C12);
        pen.rect(x, y + 1, Math.round(WIDE * trail), 8, 0xFFFFE3A6);
        if (last >= 0) {
            // 버텨야 하는 시간이 줄어드는 막대
            float left = Math.max(0.0F, last - gone) / 400.0F;
            pen.rect(x, y + 1, WIDE, 8, 0xFF2B0C12);
            pen.rect(x, y + 1, Math.round(WIDE * left), 8, now / 150L % 2L == 0L ? 0xFFFFDC62 : 0xFFFF8A3A);
        } else {
            int filled = Math.round(WIDE * share);
            pen.rect(x, y + 1, filled, 8, COLORS[phase]);
            pen.rect(x, y + 2, filled, 2, 0x55FFFFFF);
            for (float mark : new float[]{0.3F, 0.6F}) pen.rect(x + Math.round(WIDE * mark), y - 2, 1, 14, 0xFFFFF0A8);
        }

        int[] next = data.getIntArray("Next");
        if (last >= 0) {
            plate(pen, c, tr("jackpot", (int) Math.ceil(Math.max(0.0F, last - gone) / 20.0F)), 0xFFDC62, 0xFFE9B94A);
        } else if (stun > 0) {
            plate(pen, c, tr("stunned", (int) Math.ceil(Math.max(0.0F, stun - gone) / 20.0F)), 0xB8F5A0, 0xFF5AA84A);
        } else if (next.length > 0) {
            next(pen, c, next, gone);
        }
        if (data.contains("Contract")) pen.center(tr("contract_hud", data.getInt("Contract")), c, BOTTOM - 8, 0xFFB7A6, DARK);
    }

    private static void plate(Pen pen, int c, String text, int color, int border) {
        int w = pen.width(text) + 14;
        pen.frame(c - w / 2, 28, w, 15, border, 0xE81A0A12);
        pen.center(text, c, 32, color, DARK);
    }

    /** 바퀴가 멈춘 칸. 공격이 나가기까지 줄이 줄어듭니다. */
    private static void next(Pen pen, int c, int[] next, float gone) {
        StringBuilder names = new StringBuilder();
        for (int id : next) names.append(names.length() > 0 ? " + " : "").append(I18n.get("changmin_villager_turret.dare." + Attack.values()[id].key()));
        String text = tr(data.getBoolean("Doubled") ? "next_twice" : "next", names);
        int icons = next.length * 18;
        int w = icons + pen.width(text) + 16, x = c - w / 2;
        pen.frame(x, 28, w, 24, 0xFFE05A3A, 0xE81A0A12);
        for (int i = 0; i < next.length; i++) pen.icon(Attack.values()[next[i]].icon, x + 5 + i * 18, 31, 16);
        pen.text(text, x + icons + 9, 35, CREAM, DARK);
        float left = Math.max(0.0F, data.getInt("NextIn") - gone) / 60.0F;
        pen.rect(x + 1, 49, Math.round((w - 2) * Math.min(1.0F, left)), 2, 0xFFFF8A3A);
    }
}
