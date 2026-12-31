package changmin.changmin_villager_turret.screens.client;

import changmin.changmin_villager_turret.dare.abyss.client.AbyssView;
import changmin.changmin_villager_turret.dare.client.Pen;
import changmin.changmin_villager_turret.dare.devil.client.DuelHud;
import changmin.changmin_villager_turret.feature.zombie.RetiredMobs;
import changmin.changmin_villager_turret.api.WaveMutation;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.roulette.client.PropRenderer;
import changmin.changmin_villager_turret.screens.ScreensClientConfig;
import changmin.changmin_villager_turret.screens.net.HudState;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 전투 현황판. 자리와 규칙은 도안(battle-hud)과 같습니다.
 * 좌표 c는 화면 가운데, top은 판의 위쪽입니다.
 * 근처에 자원 수확 주민이 둘 이상이면 큰 판 대신 주민마다 한 줄씩 보여 줍니다.
 */
public final class BattleHud {

    /** 전체, 작게, 숨김 */
    public enum Mode {
        FULL, SMALL, HIDDEN;

        public Mode next() {
            return values()[(this.ordinal() + 1) % values().length];
        }
    }

    private static final int WHITE = 0xFFFFFF;
    private static final int INK = 0x3A2617;
    private static final int CREAM = 0xFDF3D4;
    private static final int DARK = 0x2B1A12;
    private static final int GOLD = 0xFFE08A;
    private static final int GREEN = 0xC9F0A8;
    private static final int RED = 0xFFB7A6;
    private static final int TEAL = 0x11302E;
    private static final int ICE = 0xBFE3EA;
    private static final int WARN_SHADOW = 0x5E1A17;

    private static final int TOP = 5;
    private static final int BOSS_BAR_STEP = 19;
    private static final int HALF_WIDTH = 91;
    private static final int LATE_TICKS = 200;
    private static final long NAME_MS = 6000L;
    private static final long RESULT_MS = 4000L;

    /** 주민마다 한 줄 */
    private static final int ROW_HEIGHT = 19;
    private static final int ROW_STEP = 21;

    private static final int[] FIGHT_TICKS = {2400, 4800, 7200, 9600, 12000};
    private static final int REST_TICKS = 4800;

    private static final List<List<String>> ENEMIES = List.of(
            List.of("zombie"), List.of("zombie_gold"), List.of("zombie_iron", "healer_zombie", "assassin2"),
            commander(List.of("zombie_diamond", "healer_zombie", "assassin2", "angel_zombie", "zombie_boss"), List.of("zombie_diamond", "zombie_commander", "angel_zombie", "zombie_boss")),
            commander(List.of("zombie_netherite", "healer_zombie", "assassin2", "angel_zombie", "raged_angel_zombie", "zombie_boss", "apostle"),
                    List.of("zombie_netherite", "healer_zombie", "assassin2", "zombie_commander", "angel_zombie", "raged_angel_zombie", "zombie_boss", "apostle")));
    /** 쉬움 주민은 바닐라 좀비만 부르고, 단계가 오르면 갑옷이 좋아집니다. */
    private static final List<List<String>> EASY_ENEMIES = List.of(
            List.of("zombie"), List.of("zombie", "zombie_gold"), List.of("zombie", "zombie_gold", "zombie_iron"),
            List.of("zombie", "zombie_iron", "zombie_diamond"), List.of("zombie_iron", "zombie_diamond", "zombie_netherite"));

    private static HudState state = HudState.NONE;
    private static long receivedAt;
    private static long namedAt;
    private static long resultAt = -RESULT_MS;
    private static int bossBars;
    private static int drawnBottom = TOP;
    /** 방금 웨이브가 끝난 주민과 그때 */
    private static final Map<Integer, Long> ENDED = new HashMap<>();

    private final GuiGraphics gui;
    private final Font font;
    private final long now = Util.getMillis();
    private final float ticksLeft;
    private final int c;
    private final int top;

    /** 커맨더가 나오지 않으면 without */
    private static List<String> commander(List<String> without, List<String> with) {
        return RetiredMobs.ZOMBIE_COMMANDER.retired ? without : with;
    }

    private BattleHud(GuiGraphics gui, int c, int top) {
        this.gui = gui;
        this.font = Minecraft.getInstance().font;
        this.ticksLeft = Math.max(0.0F, state.ticksLeft() - elapsedTicks());
        this.c = c;
        this.top = top;
    }

    // ── 상태 ──

    public static void receive(HudState next) {
        long now = Util.getMillis();
        // 가까운 주민이 바뀐 것은 웨이브가 끝난 것이 아닙니다
        boolean same = state.present() && next.present() && state.villager() == next.villager();
        if (next.present() && next.combat() && (!same || !state.combat() || state.number() != next.number())) namedAt = now;
        if (same && state.combat() && !next.combat()) resultAt = now;
        else if (!same) resultAt = -RESULT_MS;
        ENDED.values().removeIf(at -> now - at >= RESULT_MS);
        for (HudState.Row row : next.rows()) {
            if (!row.combat() && state.rows().stream().anyMatch(old -> old.villager() == row.villager() && old.combat())) ENDED.put(row.villager(), now);
        }
        state = next;
        receivedAt = now;
    }

    public static boolean hasMutation(WaveMutation mutation) {
        return state.present() && state.mutations().contains(mutation);
    }

    /** 가려진 현황판이 걸리면 남은 시간과 좀비 수를 알 수 없습니다. */
    private static boolean isBoardHidden() {
        return state.combat() && (Live.has(Minecraft.getInstance().player, Fx.HIDDEN_BOARD) || Live.has(Minecraft.getInstance().player, Fx.ALL_A_DREAM));
    }

    static void countBossBar() {
        bossBars++;
    }

    /** 받은 뒤로 지난 시간. 다음 소식이 올 때까지 막대가 멈추지 않게 합니다. */
    private static float elapsedTicks() {
        return Minecraft.getInstance().isPaused() ? 0.0F : Math.min(20.0F, (Util.getMillis() - receivedAt) / 50.0F);
    }

    private static boolean onPad() {
        return state.padTicks() >= 0;
    }

    // ── 그리기 ──

    static void render(GuiGraphics gui, int width, int height) {
        int bars = bossBars;
        bossBars = 0;
        int top = TOP + BOSS_BAR_STEP * bars;
        drawnBottom = top;
        if (DuelHud.isOn()) {
            drawnBottom = DuelHud.BOTTOM;
            return;
        }
        if (AbyssView.covers()) {
            drawnBottom = AbyssView.render(new Pen(gui), width, top);
            return;
        }
        if (!state.present()) return;
        BattleHud hud = new BattleHud(gui, center(width), top);
        Mode mode = fit(ScreensClientConfig.HUD_MODE.get(), top);
        drawnBottom = hud.bottomOf(mode);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (mode == Mode.FULL && !state.rows().isEmpty()) {
            // 룰렛이나 상자를 보는 동안에는 가리지 않게 한 줄로 줄입니다
            if (PropRenderer.isSceneSeen()) hud.small();
            else hud.rows();
            return;
        }
        switch (mode) {
            case FULL -> hud.full();
            case SMALL -> hud.small();
            case HIDDEN -> {
                if (!state.combat() && onPad()) hud.padCount(top);
            }
        }
    }

    /** 오른쪽 위 효과 그림과 닿으면 닿는 만큼 왼쪽으로 비킵니다. */
    private static int center(int width) {
        long effects = Minecraft.getInstance().player.getActiveEffects().stream().filter(MobEffectInstance::showIcon).count();
        int c = width / 2;
        int limit = width - 25 * (int) effects - 3;
        return effects > 0 && c + HALF_WIDTH > limit ? Math.max(HALF_WIDTH + 2, limit - HALF_WIDTH) : c;
    }

    /** 펼친 채팅이 올라오면 작게, 그래도 닿으면 숨깁니다. */
    private static Mode fit(Mode mode, int top) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof ChatScreen)) return mode;
        Window window = mc.getWindow();
        int chatTop = window.getGuiScaledHeight() - 48 - mc.gui.getChat().getHeight();
        int need = top + (!state.rows().isEmpty() ? state.rows().size() * ROW_STEP : state.combat() ? 50 : 84);
        if (mode == Mode.FULL && chatTop < need) mode = Mode.SMALL;
        if (mode == Mode.SMALL && chatTop < top + 7) mode = Mode.HIDDEN;
        return mode;
    }

    private void full() {
        boolean combat = state.combat();
        boolean soon = combat && !isBoardHidden() && this.ticksLeft <= LATE_TICKS;
        boolean late = soon || combat && !isBoardHidden() && state.spawnOver();
        if (!PropRenderer.isSceneSeen()) {
            if (combat) zombieCount();
            else restPanel();
        }
        frame();

        if (combat) {
            text(tr("stage", state.stage()), this.c - 40, this.top + 3, WHITE, DARK);
            if (state.stage() >= 5 && state.number() > 5) {
                text(tr("repeat", state.number() - 4), this.c - 13, this.top + 3, GOLD, DARK);
            } else {
                for (int i = 1; i <= 5; i++) {
                    HudParts pip = i < state.stage() ? HudParts.PIP_DONE : i == state.stage() ? HudParts.PIP_NOW : HudParts.PIP_NEXT;
                    pip.draw(this.gui, this.c - 13 + (i - 1) * 5, this.top + 4);
                }
            }
        } else if (this.now - resultAt < RESULT_MS) {
            text(tr(state.cleared() ? "clear" : "failed"), this.c - 40, this.top + 3, state.cleared() ? GREEN : RED, DARK);
        } else {
            text(tr("rest"), this.c - 40, this.top + 3, WHITE, DARK);
        }

        String clock = clock();
        text(clock, this.c + 40 - width(clock), this.top + 3, late && !(soon && blink(600)) ? RED : WHITE, DARK);
        HudParts.BAR_BG.draw(this.gui, this.c - 41, this.top + 12);
        (combat ? late ? HudParts.BAR_LAST : HudParts.BAR_TIME : HudParts.BAR_REST)
                .draw(this.gui, this.c - 40, this.top + 13, Mth.ceil(80 * progress()));

        if (combat) {
            mutations();
            streak();
            danger(this.c + 47, this.top + 22);
        } else {
            HudParts.MUTATION_FRAME.draw(this.gui, this.c - 67, this.top);
            HudParts.UNKNOWN.draw(this.gui, this.c - 65, this.top + 2);
            streak();
        }
    }

    /** 변이가 둘이면 왼쪽 반은 첫째, 오른쪽 반은 둘째 판을 씁니다. */
    private void frame() {
        List<WaveMutation> mutations = state.mutations();
        WaveMutation left = mutations.isEmpty() ? null : mutations.get(0);
        WaveMutation right = mutations.size() > 1 ? mutations.get(1) : left;
        HudParts.frameHalf(this.gui, this.c - 48, this.top - 5, left, false);
        HudParts.frameHalf(this.gui, this.c - 48, this.top - 5, right, true);
    }

    private void mutations() {
        List<WaveMutation> mutations = state.mutations();
        for (int i = 0; i < mutations.size(); i++) {
            int x = this.c - 67 - (mutations.size() - 1 - i) * 22;
            HudParts.MUTATION_FRAME.draw(this.gui, x, this.top);
            HudParts.mutationIcon(this.gui, x + 2, this.top + 2, mutations.get(i));
            if (this.now - namedAt < NAME_MS) {
                String name = I18n.get(mutations.get(i).langKey());
                int w = width(name) + 8;
                int y = this.top + 22 + i * 12;
                HudParts.TAG.stretch(this.gui, this.c - 47 - w, y, w, 13, 3);
                text(name, this.c - 43 - w, y + 3, INK, -1);
            }
        }
    }

    private void streak() {
        if (state.streak() <= 0) return;
        double bonus = Math.min(2.0D, 1.0D + 0.1D * state.streak()) * (state.mutations().contains(WaveMutation.GOLDEN) ? 2 : 1);
        String count = tr("streak", state.streak());
        String times = String.format(Locale.ROOT, "x%.1f", bonus);
        int x = this.c + 47;
        HudParts.PLATE.draw(this.gui, x, this.top);
        text(count, x + 22 - width(count) / 2, this.top + 2, WHITE, DARK);
        int left = x + 22 - (width(times) + 9) / 2;
        HudParts.GEM.draw(this.gui, left, this.top + 10);
        text(times, left + 9, this.top + 10, GOLD, DARK);
    }

    private void zombieCount() {
        boolean ok = !isBoardHidden() && state.zombies() <= 3;
        String count = isBoardHidden() ? "?" : String.valueOf(state.zombies());
        int w = 22 + width(count) + (ok ? 11 : 0);
        String side = countTag();
        int sideWidth = side.isEmpty() ? 0 : width(side) + 9;
        int x = Math.max(this.c - 46, this.c - (w + (side.isEmpty() ? 0 : sideWidth + 2)) / 2); // 왼쪽의 변이 이름과 겹치지 않게
        int y = this.top + 23;
        chains(this.top + 20);
        if (!side.isEmpty()) {
            HudParts.TAG_WARN.stretch(this.gui, x, y, sideWidth, 13, 3);
            text(side, x + 5, y + 3, WHITE, WARN_SHADOW);
            x += sideWidth + 2;
        }
        (ok ? HudParts.TAG_OK : HudParts.TAG).stretch(this.gui, x, y, w, 13, 3);
        HudParts.ZOMBIE.draw(this.gui, x + 4, y + 2);
        text(count, x + 16, y + 3, ok ? WHITE : INK, ok ? 0x1C2A1A : -1);
        if (ok) HudParts.CHECK.draw(this.gui, x + w - 13, y + 3);
    }

    /** 좀비 수 옆의 빨간 이름표. 없으면 빈 글 */
    private static String countTag() {
        if (isBoardHidden()) return "";
        if (state.spawnOver()) return tr("spawn_over");
        return state.extraHealth() > 0 ? tr("extra_health", state.extraHealth()) : "";
    }

    /** 위험한 터렛. 얼굴이 아파하는 표정과 번갈아 깜빡입니다. */
    private void danger(int left, int y) {
        boolean on = blink(900);
        for (int i = 0; i < state.danger().size(); i++) {
            HudState.Danger turret = state.danger().get(i);
            int x = left + i * 22;
            (on ? HudParts.FACE_WARN_2 : HudParts.FACE_WARN).draw(this.gui, x, y);
            HudParts.turretFace(this.gui, x + 2, y + 2, BuiltInRegistries.ENTITY_TYPE.getKey(BuiltInRegistries.ENTITY_TYPE.byId(turret.type())).getPath(), on);
            HudParts.HEALTH.draw(this.gui, x + 2, y + 21, Mth.clamp(Mth.ceil(18 * turret.health()), 1, 18));
        }
        if (state.more() > 0) {
            String more = "+" + state.more();
            int w = width(more) + 7;
            HudParts.TAG_WARN.stretch(this.gui, left + 44 - w, y + 23, w, 13, 3);
            text(more, left + 48 - w, y + 26, WHITE, WARN_SHADOW);
        }
    }

    /** 쉬는 시간: 다음 단계의 적 미리보기 */
    private void restPanel() {
        int next = state.retry() ? state.stage() : Math.min(5, state.stage() + 1);
        List<String> enemies = (state.easy() ? EASY_ENEMIES : ENEMIES).get(next - 1);
        int shown = (int) (this.now / 1400L % enemies.size());
        String title = tr(state.retry() ? "again" : "next", next);
        String name = tr("enemy." + enemies.get(shown));
        int longest = enemies.stream().mapToInt(enemy -> width(tr("enemy." + enemy))).max().orElse(0);
        int w = Math.max(Math.max(118, enemies.size() * 20 + 12), width(title) + 24 + longest);
        int x = this.c - w / 2;
        int y = this.top + 25;
        chains(this.top + 21);
        padTag();
        HudParts.PANEL.stretch(this.gui, x, y, w, 41, 5);
        text(title, x + 7, y + 6, GOLD, TEAL);
        text(name, x + w - 7 - width(name), y + 6, CREAM, TEAL);
        for (int i = 0; i < enemies.size(); i++) {
            int left = this.c - enemies.size() * 10 + i * 20;
            (i == shown ? HudParts.FOE_ON : HudParts.FOE_FRAME).draw(this.gui, left, y + 16);
            HudParts.enemyFace(this.gui, left + 1, y + 17, enemies.get(i));
        }
    }

    private void padTag() {
        int y = this.top + 68;
        chains(y - 3);
        if (onPad()) {
            padCount(y);
            return;
        }
        String hint = tr(state.retry() ? "pad_retry" : "pad_hint");
        int w = width(hint) + 29;
        int x = this.c - w / 2;
        HudParts.TAG_PAD.stretch(this.gui, x, y, w, 15, 3);
        HudParts.PAD.draw(this.gui, x + 5, y + 3);
        text(hint, x + 25, y + 4, CREAM, TEAL);
    }

    private void padCount(int y) {
        float stood = Math.min(state.padTotal(), state.padTicks() + elapsedTicks());
        String left = tr("seconds", Mth.ceil((state.padTotal() - stood) / 20.0F));
        int w = 89 + width(left);
        int x = this.c - w / 2;
        HudParts.TAG_PAD.stretch(this.gui, x, y, w, 15, 3);
        HudParts.PAD_DOWN.draw(this.gui, x + 5, y + 4);
        for (int i = 0; i < 5; i++) {
            boolean on = stood >= state.padTotal() * (i + 0.15F) / 5.0F;
            (on ? HudParts.CELL_ON : HudParts.CELL).draw(this.gui, x + 25 + i * 11, y + 4);
        }
        text(left, x + 83, y + 4, GOLD, TEAL);
    }

    /** 주민마다 한 줄. 노란 테두리가 가장 가까운 주민입니다. */
    private void rows() {
        List<HudState.Row> rows = state.rows();
        int titles = rows.stream().mapToInt(row -> width(rowTitle(row))).max().orElse(0);
        int bar = 24 + Math.max(titles, 28);
        int w = bar + 140;
        int x = this.c - w / 2;
        for (int i = 0; i < rows.size(); i++) row(rows.get(i), x, this.top - 1 + i * ROW_STEP, w, bar);
        danger(x + w + 3, this.top - 1);
        if (!state.combat() && onPad()) padCount(this.top + 1 + rows.size() * ROW_STEP);
    }

    private static boolean justEnded(HudState.Row row) {
        return !row.combat() && ENDED.containsKey(row.villager());
    }

    private static String rowTitle(HudState.Row row) {
        if (justEnded(row)) return tr(row.cleared() ? "clear" : "failed");
        if (!row.combat()) return tr("resting");
        return row.stage() >= 5 && row.number() > 5 ? tr("repeat", row.number() - 4) : tr("stage", row.stage());
    }

    private void row(HudState.Row row, int x, int y, int w, int bar) {
        boolean near = row.villager() == state.villager();
        boolean hidden = row.combat() && isBoardHidden();
        HudParts.MINI.stretch(this.gui, x, y, w, ROW_HEIGHT, 3);
        if (near) {
            fill(x, y, w, 1, GOLD);
            fill(x, y + ROW_HEIGHT - 1, w, 1, GOLD);
            fill(x, y + 1, 1, ROW_HEIGHT - 2, GOLD);
            fill(x + w - 1, y + 1, 1, ROW_HEIGHT - 2, GOLD);
        }
        HudParts.turretFaceSmall(this.gui, x + 4, y + 3, 13, row.easy() ? "resource_villager_easy" : "resource_villager");
        int title = justEnded(row) ? row.cleared() ? GREEN : RED : near ? GOLD : WHITE;
        text(rowTitle(row), x + 21, y + 6, title, DARK);

        float left = Math.max(0.0F, row.ticksLeft() - elapsedTicks());
        boolean soon = row.combat() && !hidden && left <= LATE_TICKS;
        boolean late = soon || row.combat() && !hidden && row.spawnOver();
        float total = row.combat() ? FIGHT_TICKS[Mth.clamp(row.stage(), 1, 5) - 1] : REST_TICKS;
        fill(x + bar, y + 7, 40, 5, DARK);
        fill(x + bar + 1, y + 8, 38, 3, INK);
        fill(x + bar + 1, y + 8, Mth.ceil(38 * (hidden ? 1.0F : Mth.clamp(left / total, 0.0F, 1.0F))), 3, !row.combat() ? 0x4A93A3 : late ? 0xC9483D : 0xE9B949);
        text(hidden ? "?:??" : clock(left), x + bar + 45, y + 6, late && !(soon && blink(600)) ? RED : WHITE, DARK);
        int rest = x + bar + 72;
        if (row.combat()) {
            HudParts.ZOMBIE.draw(this.gui, rest, y + 5);
            text(hidden ? "?" : String.valueOf(row.zombies()), rest + 12, y + 6, !hidden && row.zombies() <= 3 ? GREEN : WHITE, DARK);
            for (int i = 0; i < row.mutations().size(); i++) {
                HudParts.mutationIcon(this.gui, x + w - 19 - i * 17, y + 2, row.mutations().get(i));
            }
        } else {
            String next = row.retry() ? tr("again", row.stage()) : tr("next", Math.min(5, row.stage() + 1));
            text(next, Math.min(rest, x + w - 6 - width(next)), y + 6, row.retry() ? RED : ICE, DARK);
        }
    }

    /** 현황판이 방금 차지한 자리의 맨 아래. 보스 체력바와 배너가 이 아래에 붙습니다. */
    static int bottom() {
        return drawnBottom;
    }

    /** 현황판의 가로 가운데 */
    static int middle(int width) {
        return center(width);
    }

    private int bottomOf(Mode mode) {
        boolean waiting = !state.combat() && onPad();
        if (mode == Mode.HIDDEN) return waiting ? this.top + 16 : this.top;
        if (mode == Mode.SMALL || !state.rows().isEmpty() && PropRenderer.isSceneSeen()) return this.top + (waiting ? 27 : 11);
        if (!state.rows().isEmpty()) return this.top - 1 + state.rows().size() * ROW_STEP + (waiting ? 17 : 0);
        if (!state.combat()) return this.top + 84;
        boolean named = !state.mutations().isEmpty() && this.now - namedAt < NAME_MS;
        return this.top + (!state.danger().isEmpty() ? 48 : named ? 23 + state.mutations().size() * 12 : 37);
    }

    /** 한 줄로 줄인 모습 */
    private void small() {
        boolean combat = state.combat();
        boolean ok = combat && !isBoardHidden() && state.zombies() <= 3;
        String title = combat ? tr("stage", state.stage()) : tr("rest");
        String value = combat ? isBoardHidden() ? "?" : String.valueOf(state.zombies()) : clock();
        int y = Math.max(1, this.top - 3);
        int w = width(title) + 56 + width(value) + (combat ? 11 : 0);
        int x = this.c - w / 2;
        int bar = x + 10 + width(title);
        HudParts.MINI.stretch(this.gui, x, y, w, 13, 3);
        text(title, x + 5, y + 3, WHITE, DARK);
        fill(bar, y + 4, 34, 5, DARK);
        fill(bar + 1, y + 5, 32, 3, INK);
        fill(bar + 1, y + 5, Mth.ceil(32 * progress()), 3, !combat ? 0x4A93A3 : this.ticksLeft <= LATE_TICKS || state.spawnOver() ? 0xC9483D : 0xE9B949);
        if (combat) HudParts.ZOMBIE.draw(this.gui, bar + 38, y + 2);
        text(value, bar + (combat ? 50 : 39), y + 3, ok ? GREEN : WHITE, DARK);

        int danger = state.danger().size() + state.more();
        if (combat && danger > 0) {
            boolean on = blink(900);
            (on ? HudParts.TAG : HudParts.TAG_WARN).stretch(this.gui, x + w + 2, y, width(String.valueOf(danger)) + 14, 13, 3);
            HudParts.BANG.draw(this.gui, x + w + 6, y + 3);
            text(String.valueOf(danger), x + w + 12, y + 3, on ? 0xA3302B : WHITE, -1);
        }
        if (!combat && onPad()) padCount(y + 14);
    }

    // ── 도우미 ──

    private void chains(int y) {
        HudParts.CHAIN.draw(this.gui, this.c - 14, y);
        HudParts.CHAIN.draw(this.gui, this.c + 12, y);
    }

    private void fill(int x, int y, int width, int height, int color) {
        this.gui.fill(x, y, x + width, y + height, 0xFF000000 | color);
        RenderSystem.enableBlend();
    }

    /** shadow가 음수면 그림자 없이 씁니다. */
    private void text(String text, int x, int y, int color, int shadow) {
        if (shadow >= 0) this.gui.drawString(this.font, text, x + 1, y + 1, shadow, false);
        this.gui.drawString(this.font, text, x, y, color, false);
        RenderSystem.enableBlend();
    }

    private int width(String text) {
        return this.font.width(text) - 1;
    }

    private static String tr(String key, Object... args) {
        return I18n.get("changmin_villager_turret.hud." + key, args);
    }

    private String clock() {
        return isBoardHidden() ? "?:??" : clock(this.ticksLeft);
    }

    private static String clock(float ticks) {
        int seconds = Mth.ceil(ticks / 20.0F);
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    private float progress() {
        if (isBoardHidden()) return 1.0F;
        float total = state.combat() ? FIGHT_TICKS[Mth.clamp(state.stage(), 1, 5) - 1] : REST_TICKS;
        return Mth.clamp(this.ticksLeft / total, 0.0F, 1.0F);
    }

    private boolean blink(int periodMs) {
        return this.now % periodMs < periodMs / 2;
    }
}
