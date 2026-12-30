package changmin.changmin_villager_turret.screens.client;

import changmin.changmin_villager_turret.api.WaveMutation;
import changmin.changmin_villager_turret.roulette.client.PropRenderer;
import changmin.changmin_villager_turret.screens.net.WaveBanner;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** 웨이브가 시작되거나 실패했을 때 화면 가운데에 3초쯤 뜨는 큰 배너. 테두리는 변이마다 다릅니다. */
public final class BannerHud {

    private static final int WHITE = 0xFFFFFF;
    private static final int DARK = 0x2B1A12;
    private static final int GOLD = 0xFFE08A;
    private static final int PINK = 0xFFE3DC;
    /** 악마의 룰렛이 펼쳐지는지 보고 나서 띄웁니다. */
    private static final long WAIT_MS = 400L;
    private static final long SHOW_MS = 3400L;
    private static final float FADE_MS = 200.0F;

    /** 판을 이만큼 크게 그립니다. 높이는 31 * 2.2 = 68칸 */
    private static final float FRAME_SCALE = 2.2F;
    private static final float TITLE_SCALE = 2.5F;
    private static final int HEIGHT = 68;
    private static final int ICON = 34;

    private static WaveBanner banner;
    private static long shownAt;

    private BannerHud() {}

    public static void receive(WaveBanner next) {
        banner = next;
        shownAt = Util.getMillis() + WAIT_MS;
    }

    static void clear() {
        banner = null;
    }

    /** 배너가 떠 있는 동안 다른 표시는 자리를 비킵니다. */
    static boolean isShown() {
        return banner != null && Util.getMillis() >= shownAt;
    }

    static void render(GuiGraphics gui, int width, int height) {
        if (banner == null) return;
        long now = Util.getMillis();
        // 악마의 룰렛이 펼쳐져 있으면 끝난 다음에 뜹니다. 그동안 웨이브도 멈춰 있습니다.
        if (PropRenderer.isSceneSeen()) shownAt = now;
        float age = now - shownAt;
        if (age >= SHOW_MS) {
            banner = null;
            return;
        }
        float show = Mth.clamp(Math.min(age, SHOW_MS - age) / FADE_MS, 0.0F, 1.0F);
        show = show * show * (3.0F - 2.0F * show);
        if (show < 0.05F) return;

        Font font = Minecraft.getInstance().font;
        String title = title(banner);
        List<String> lines = lines(banner);
        List<WaveMutation> mutations = banner.mutations();
        int icons = mutations.size() * (ICON + 2);
        int titleWidth = Mth.ceil((font.width(title) - 1) * TITLE_SCALE);
        int text = Math.max(titleWidth, lines.stream().mapToInt(font::width).max().orElse(0));
        int w = Math.min(width - 6, Math.max(170, text + icons + 52));
        int left = (width - w) / 2;
        int y = Math.max(BattleHud.bottom() + 12, height / 4 - 14);

        PoseStack pose = gui.pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        pose.pushPose();
        pose.translate(0.0D, y + HEIGHT / 2.0D, 0.0D);
        pose.scale(1.0F, 0.3F + 0.7F * show, 1.0F);
        pose.translate(0.0D, -y - HEIGHT / 2.0D, 0.0D);
        HudParts.alpha = show;
        gui.fill(0, y + 16, width, y + 56, (int) (115 * show) << 24 | 0x140C08);
        RenderSystem.enableBlend();
        frame(gui, left, y, w);

        int x = left + 20;
        for (WaveMutation mutation : mutations) {
            HudParts.MUTATION_FRAME.stretch(gui, x, y + 17, ICON, ICON, 3);
            pose.pushPose();
            pose.translate(x + 3.0D, y + 20.0D, 0.0D);
            pose.scale(1.75F, 1.75F, 1.0F);
            HudParts.mutationIcon(gui, 0, 0, mutation);
            pose.popPose();
            x += ICON + 2;
        }
        HudParts.alpha = 1.0F;

        int alpha = Math.max(8, (int) (255 * show)) << 24;
        int from = left + (icons == 0 ? 0 : 20 + icons);
        float center = (from + left + w - (icons == 0 ? 0 : 14)) / 2.0F;
        int titleY = y + (lines.size() > 1 ? 14 : 17);
        pose.pushPose();
        pose.translate(center - titleWidth / 2.0F, titleY, 0.0D);
        pose.scale(TITLE_SCALE, TITLE_SCALE, 1.0F);
        gui.drawString(font, title, 1, 1, alpha | DARK, false);
        gui.drawString(font, title, 0, 0, alpha | WHITE, false);
        pose.popPose();
        for (int i = 0; i < lines.size(); i++) {
            float lineX = center - font.width(lines.get(i)) / 2.0F;
            int lineY = titleY + (lines.size() == 1 ? 24 : isLost() ? 23 : 20) + i * 9;
            gui.drawString(font, lines.get(i), (int) lineX + 1, lineY + 1, alpha | DARK, false);
            gui.drawString(font, lines.get(i), (int) lineX, lineY, alpha | (isLost() ? PINK : GOLD), false);
        }
        pose.popPose();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();
    }

    private static boolean isLost() {
        return banner.kind() == WaveBanner.Kind.FAIL || banner.kind() == WaveBanner.Kind.RETRY;
    }

    private static void frame(GuiGraphics gui, int x, int y, int w) {
        if (isLost()) {
            HudParts.TAG_WARN.stretch(gui, x, y + 9, w, 50, 3);
            return;
        }
        List<WaveMutation> mutations = banner.mutations();
        WaveMutation left = mutations.isEmpty() ? null : mutations.get(0);
        PoseStack pose = gui.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0D);
        pose.scale(FRAME_SCALE, FRAME_SCALE, 1.0F);
        HudParts.frameWide(gui, 0, 0, Math.round(w / FRAME_SCALE), left, mutations.size() > 1 ? mutations.get(1) : left);
        pose.popPose();
    }

    private static String tr(String key, Object... args) {
        return I18n.get("changmin_villager_turret.banner." + key, args);
    }

    private static String title(WaveBanner banner) {
        return switch (banner.kind()) {
            case FAIL -> tr("fail");
            case RETRY -> tr("retry");
            case BOSS -> tr("boss");
            case START -> banner.repeat() > 1 ? tr("repeat", banner.stage(), banner.repeat()) : tr("stage", banner.stage());
        };
    }

    private static List<String> lines(WaveBanner banner) {
        if (banner.kind() == WaveBanner.Kind.FAIL) return List.of(tr("fail.desc", banner.stage()));
        if (banner.kind() == WaveBanner.Kind.RETRY) return List.of(tr("retry.desc", banner.stage()), tr("retry.how"));
        List<String> lines = new ArrayList<>();
        if (banner.kind() == WaveBanner.Kind.BOSS) {
            lines.add(tr("boss.desc"));
            String names = banner.mutations().stream().map(mutation -> I18n.get(mutation.langKey())).collect(Collectors.joining(", "));
            if (!names.isEmpty()) lines.add(names);
            return lines;
        }
        for (WaveMutation mutation : banner.mutations()) lines.add(tr("mutation", I18n.get(mutation.langKey()), tr("mut." + mutation.id)));
        if (lines.isEmpty()) lines.add(tr("plain"));
        return lines;
    }
}
