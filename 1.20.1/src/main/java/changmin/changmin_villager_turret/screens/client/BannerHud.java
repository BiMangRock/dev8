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

/** 웨이브가 시작되거나, 막아 냈거나, 실패했을 때 화면 가운데에 3초쯤 뜨는 큰 배너. 테두리는 변이마다 다릅니다. */
public final class BannerHud {

    private static final int WHITE = 0xFFFFFF;
    private static final int CREAM = 0xF3E6C8;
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
    /** 막아 낸 단계를 보여 주는 큰 불 다섯 개 */
    private static final int STAGES = 5;
    private static final int PIP_STEP = 15;
    private static final int[] CONFETTI = {0xFFD24A, 0x7EE05A, 0x5FC6FF, 0xFF7A63, 0xFFFFFF};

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
        int icons = (hasFace() ? 1 : mutations.size()) * (ICON + 2);
        int titleWidth = Mth.ceil((font.width(title) - 1) * TITLE_SCALE);
        int text = Math.max(titleWidth, isClear() ? STAGES * PIP_STEP : lines.stream().mapToInt(font::width).max().orElse(0));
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
        if (hasFace()) face(gui, x, y + 17, age);
        if (banner.kind() == WaveBanner.Kind.RETRY) padSign(gui, font, width / 2, y + HEIGHT - 2, show);
        HudParts.alpha = 1.0F;

        int alpha = Math.max(8, (int) (255 * show)) << 24;
        int from = left + (icons == 0 ? 0 : 20 + icons);
        float center = (from + left + w - (icons == 0 ? 0 : 14)) / 2.0F;
        int titleY = y + (lines.size() > 1 ? 14 : isClear() ? 15 : 17);
        pose.pushPose();
        pose.translate(center - titleWidth / 2.0F, titleY, 0.0D);
        pose.scale(TITLE_SCALE, TITLE_SCALE, 1.0F);
        gui.drawString(font, title, 1, 1, alpha | DARK, false);
        gui.drawString(font, title, 0, 0, alpha | (isClear() ? GOLD : WHITE), false);
        pose.popPose();
        if (isClear()) pips(gui, center, y + 43, age, show);
        for (int i = 0; i < lines.size(); i++) {
            float lineX = center - font.width(lines.get(i)) / 2.0F;
            int lineY = titleY + (lines.size() > 1 ? 20 : 24) + i * 9;
            gui.drawString(font, lines.get(i), (int) lineX + 1, lineY + 1, alpha | DARK, false);
            gui.drawString(font, lines.get(i), (int) lineX, lineY, alpha | (isLost() ? PINK : GOLD), false);
        }
        pose.popPose();
        if (isClear()) confetti(gui, width / 2.0F, y + HEIGHT / 2.0F, age / 1000.0F);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();
    }

    private static boolean isLost() {
        return banner.kind() == WaveBanner.Kind.FAIL || banner.kind() == WaveBanner.Kind.RETRY;
    }

    private static boolean isClear() {
        return banner.kind() == WaveBanner.Kind.CLEAR;
    }

    /** 변이 그림 대신 자원 주민의 얼굴을 거는 배너인지 */
    private static boolean hasFace() {
        return isClear() || isLost();
    }

    private static void face(GuiGraphics gui, int x, int y, float age) {
        PoseStack pose = gui.pose();
        HudParts.MUTATION_FRAME.stretch(gui, x, y, ICON, ICON, 3);
        pose.pushPose();
        pose.translate(x + 3.0D, y + 3.0D, 0.0D);
        pose.scale(28.0F / 18.0F, 28.0F / 18.0F, 1.0F);
        HudParts.turretFace(gui, 0, 0, "resource_villager", isLost());
        pose.popPose();
        float stamp = pop((age - 450.0F) / 200.0F);
        if (!isClear() || stamp <= 0.0F) return;
        pose.pushPose();
        pose.translate(x + ICON - 6.0D, y + ICON - 6.0D, 0.0D);
        pose.scale(stamp, stamp, 1.0F);
        HudParts.TAG_OK.stretch(gui, -8, -7, 17, 14, 3);
        HudParts.CHECK.draw(gui, -4, -4);
        pose.popPose();
    }

    /** 판 아래에 걸리는 작은 팻말: RE 발판에 서면 다시 할 수 있다고 알려 줍니다. */
    private static void padSign(GuiGraphics gui, Font font, int center, int y, float show) {
        String how = tr("retry.how");
        int w = font.width(how) + 29;
        int x = center - w / 2;
        HudParts.TAG_PAD.stretch(gui, x, y, w, 15, 3);
        HudParts.PAD.draw(gui, x + 5, y + 3);
        int alpha = Math.max(8, (int) (255 * show)) << 24;
        gui.drawString(font, how, x + 26, y + 5, alpha | DARK, false);
        gui.drawString(font, how, x + 25, y + 4, alpha | CREAM, false);
    }

    /** 지나온 단계만큼 불이 켜지고, 방금 막아 낸 단계는 톡 튀어나옵니다. */
    private static void pips(GuiGraphics gui, float center, int y, float age, float show) {
        PoseStack pose = gui.pose();
        HudParts.alpha = show;
        for (int i = 1; i <= STAGES; i++) {
            HudParts part = i <= banner.stage() ? HudParts.PIP_DONE : HudParts.PIP_NEXT;
            float size = 2.0F * (i == banner.stage() ? pop((age - 500.0F) / 250.0F) : 1.0F);
            if (size <= 0.0F) continue;
            pose.pushPose();
            pose.translate(center + (i - (STAGES + 1) / 2.0F) * PIP_STEP, y + 5.0D, 0.0D);
            pose.scale(size, size, 1.0F);
            pose.translate(-part.width / 2.0D, -part.height / 2.0D, 0.0D);
            part.draw(gui, 0, 0);
            pose.popPose();
        }
        HudParts.alpha = 1.0F;
    }

    /** 0에서 1로, 조금 넘쳤다가 돌아옵니다. */
    private static float pop(float k) {
        float left = Mth.clamp(k, 0.0F, 1.0F) - 1.0F;
        return 1.0F + 2.7F * left * left * left + 1.7F * left * left;
    }

    /** 배너 양옆에서 솟았다가 흩날리는 꽃가루 */
    private static void confetti(GuiGraphics gui, float centerX, float centerY, float seconds) {
        float out = Math.min(1.0F, seconds * 1.4F), rise = out * (2.0F - out), fall = Math.max(0.0F, seconds - 0.5F);
        int alpha = (int) (255.0F * Mth.clamp((SHOW_MS / 1000.0F - seconds) * 2.0F, 0.0F, 1.0F));
        if (alpha < 8) return;
        for (int i = 0; i < 110; i++) {
            float side = i % 2 == 0 ? -1.0F : 1.0F;
            float x = centerX + side * (150.0F - (40.0F + chance(i, 0) * 120.0F) * out - Mth.sin(seconds * 3.0F + i) * 5.0F);
            float y = centerY + 25.0F - (60.0F + chance(i, 2) * 70.0F) * rise + fall * (26.0F + chance(i, 3) * 34.0F);
            int tall = 1 + Math.round(Math.abs(Mth.sin(seconds * 5.0F + i)) * 3.0F);
            gui.fill((int) x, (int) y, (int) x + 4, (int) y + tall, alpha << 24 | CONFETTI[i % CONFETTI.length]);
        }
        RenderSystem.enableBlend();
    }

    /** i마다 늘 같은 0과 1 사이의 값 */
    private static float chance(int i, int salt) {
        return Mth.frac(Mth.abs((float) Math.sin(i * 127.1D + salt * 311.7D + 3.3D)) * 437.585F);
    }

    private static void frame(GuiGraphics gui, int x, int y, int w) {
        List<WaveMutation> mutations = banner.mutations();
        // 지면 핏빛 달의 붉은 판을 씁니다
        WaveMutation left = isLost() ? WaveMutation.BLOOD_MOON : mutations.isEmpty() ? null : mutations.get(0);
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
            case CLEAR -> tr("clear", banner.stage());
            case BOSS -> tr("boss");
            case START -> banner.repeat() > 1 ? tr("repeat", banner.stage(), banner.repeat()) : tr("stage", banner.stage());
        };
    }

    private static List<String> lines(WaveBanner banner) {
        if (banner.kind() == WaveBanner.Kind.FAIL) return List.of(tr("fail.desc", banner.stage()));
        if (banner.kind() == WaveBanner.Kind.RETRY) return List.of(tr("retry.desc", banner.stage()));
        List<String> lines = new ArrayList<>();
        if (isClear()) return lines;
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
