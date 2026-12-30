package changmin.changmin_villager_turret.screens.client;

import changmin.changmin_villager_turret.roulette.client.PropRenderer;
import changmin.changmin_villager_turret.roulette.client.RouletteHud;
import changmin.changmin_villager_turret.signs.SignsClientConfig;
import changmin.changmin_villager_turret.signs.client.UnitColors;
import changmin.changmin_villager_turret.signs.net.HeroList;
import changmin.changmin_villager_turret.signs.net.HeroList.Row;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Registry;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.common.ForgeSpawnEggItem;

import java.util.ArrayList;
import java.util.List;

/** 화면 왼쪽의 영웅 목록. 궁극기가 차는 모습을 보여 주고, 쓰는 순간에는 이름을 크게 띄웁니다. */
public final class HeroHud {

    private static final int WHITE = 0xFFFFFF;
    private static final int CREAM = 0xFDF3D4;
    private static final int DARK = 0x2B1A12;
    private static final int GOLD = 0xFFE08A;
    private static final int DIM = 0xC9AE8A;

    private static final int X = 5;
    private static final int TOP = 38;
    private static final int HEIGHT = 26;
    private static final int STEP = 29;
    private static final int MOST = 6;
    /** 아래쪽 채팅 자리로 비워 두는 높이 */
    private static final int BELOW = 84;

    private static final long CAST_MS = 2400L;
    private static final float CAST_SCALE = 2.0F;
    /** 남은 시간이 한 번에 이만큼 늘면 방금 쓴 것입니다(틱). */
    private static final int CAST_JUMP = 60;

    private static List<Row> rows = List.of();
    private static long receivedAt;
    private static String cast = "";
    private static int castColor;
    private static long castAt;

    private HeroHud() {}

    public static void receive(HeroList message) {
        for (Row row : message.rows()) {
            for (Row old : rows) {
                if (old.entity() != row.entity() || !old.learned() || row.ultimate().left() - old.ultimate().left() < CAST_JUMP) continue;
                cast = I18n.get("changmin_villager_turret.signs.hero.cast", type(row).getDescription().getString(), ultimateName(row));
                castColor = UnitColors.of(type(row));
                castAt = Util.getMillis();
            }
        }
        rows = message.rows();
        receivedAt = Util.getMillis();
    }

    public static void clear() {
        rows = List.of();
        castAt = 0L;
    }

    /** 궁극기가 준비된 영웅들의 엔티티 번호 */
    public static List<Integer> ready() {
        if (rows.isEmpty() || !SignsClientConfig.HERO_LIST.get()) return List.of();
        List<Integer> ready = new ArrayList<>();
        for (Row row : rows) if (row.learned() && left(row) <= 0.0F) ready.add(row.entity());
        return ready;
    }

    private static EntityType<?> type(Row row) {
        return Registry.ENTITY_TYPE.byId(row.type());
    }

    private static String ultimateName(Row row) {
        return I18n.get("changmin_villager_turret.ultimate." + row.ultimate().name());
    }

    /** 다음 소식이 올 때까지도 막대가 이어서 찹니다. */
    private static float left(Row row) {
        float passed = Minecraft.getInstance().isPaused() ? 0.0F : Math.min(20.0F, (Util.getMillis() - receivedAt) / 50.0F);
        return Math.max(0.0F, row.ultimate().left() - passed);
    }

    // ── 그리기 ──

    static void render(PoseStack pose, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (!SignsClientConfig.HERO_LIST.get() || mc.options.renderDebug || PropRenderer.isSceneSeen()) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        cast(pose, mc.font, width);
        if (rows.isEmpty()) return;
        int top = Math.max(TOP, RouletteHud.bottom() + 4);
        int room = Mth.clamp((height - BELOW - top) / STEP, 1, MOST);
        int shown = rows.size() <= room ? rows.size() : room;
        int w = 84;
        for (Row row : rows) w = Math.max(w, 26 + mc.font.width(type(row).getDescription()) + 8 + mc.font.width(widest(row)) + 6);
        w = Math.min(w, width / 3);
        for (int i = 0; i < shown; i++) row(pose, mc.font, rows.get(i), top + i * STEP, w);
        if (shown < rows.size()) text(pose, mc.font, "+" + (rows.size() - shown), X + 4, top + shown * STEP, CREAM);
    }

    private static String widest(Row row) {
        String ready = tr("ready"), wait = tr("seconds", row.ultimate().total() / 20);
        return ready.length() > wait.length() ? ready : wait;
    }

    private static void row(PoseStack pose, Font font, Row row, int y, int w) {
        float left = left(row);
        boolean ready = row.learned() && left <= 0.0F;
        int color = UnitColors.of(type(row));
        if (ready) {
            GuiComponent.fill(pose, X - 1, y - 1, X + w + 1, y + HEIGHT + 1, 0xFF000000 | (Util.getMillis() % 600L < 300L ? WHITE : color));
            RenderSystem.enableBlend();
        }
        HudParts.PLATE.stretch(pose, X, y, w, HEIGHT, 4);
        HudParts.MUTATION_FRAME.draw(pose, X + 3, y + 3);
        SpawnEggItem egg = ForgeSpawnEggItem.fromEntityType(type(row));
        if (egg != null) item(pose, new ItemStack(egg), X + 5, y + 5);

        String state = !row.learned() ? tr("locked", row.ultimate().level()) : ready ? tr("ready") : tr("seconds", Mth.ceil(left / 20.0F));
        int stateX = X + w - 6 - (font.width(state) - 1);
        String name = type(row).getDescription().getString();
        int space = stateX - (X + 26) - 4;
        if (font.width(name) > space) name = font.plainSubstrByWidth(name, space - font.width("..")) + "..";
        text(pose, font, name, X + 26, y + 5, WHITE);
        text(pose, font, state, stateX, y + 5, !row.learned() ? DIM : ready ? GOLD : CREAM);

        int bar = w - 32;
        GuiComponent.fill(pose, X + 26, y + 15, X + 26 + bar, y + 21, 0xFF000000 | DARK);
        if (row.learned()) {
            int filled = Math.round((bar - 2) * (1.0F - left / row.ultimate().total()));
            GuiComponent.fill(pose, X + 27, y + 16, X + 27 + filled, y + 20, 0xFF000000 | color);
            GuiComponent.fill(pose, X + 27, y + 16, X + 27 + filled, y + 17, 0x80FFFFFF);
        }
        RenderSystem.enableBlend();
    }

    /** 방금 쓴 궁극기의 이름 */
    private static void cast(PoseStack pose, Font font, int width) {
        long age = Util.getMillis() - castAt;
        if (age >= CAST_MS || BannerHud.isShown()) return;
        float in = Mth.clamp(age / 250.0F, 0.0F, 1.0F) - 1.0F;
        float grow = 1.0F + 2.7F * in * in * in + 1.7F * in * in;
        float fade = Mth.clamp((CAST_MS - age) / 300.0F, 0.0F, 1.0F);
        int alpha = (int) (255.0F * fade) << 24;
        if (fade < 0.05F) return;
        int w = font.width(cast) + 18;
        pose.pushPose();
        pose.translate(BattleHud.middle(width), Minecraft.getInstance().getWindow().getGuiScaledHeight() * 0.3D, 0.0D);
        pose.scale(CAST_SCALE * grow, CAST_SCALE * grow, 1.0F);
        GuiComponent.fill(pose, -w / 2 - 1, -9, w / 2 + 1, 9, alpha | castColor);
        RenderSystem.enableBlend();
        HudParts.alpha = fade;
        HudParts.PLATE.stretch(pose, -w / 2, -8, w, 16, 4);
        HudParts.alpha = 1.0F;
        font.draw(pose, cast, -w / 2 + 10, -3, alpha | DARK);
        font.draw(pose, cast, -w / 2 + 9, -4, alpha | WHITE);
        pose.popPose();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();
    }

    private static void item(PoseStack pose, ItemStack stack, int x, int y) {
        PoseStack view = RenderSystem.getModelViewStack();
        view.pushPose();
        view.mulPoseMatrix(pose.last().pose());
        RenderSystem.applyModelViewMatrix();
        Minecraft.getInstance().getItemRenderer().renderAndDecorateItem(stack, x, y);
        view.popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
    }

    private static void text(PoseStack pose, Font font, String text, int x, int y, int color) {
        font.draw(pose, text, x + 1, y + 1, DARK);
        font.draw(pose, text, x, y, color);
        RenderSystem.enableBlend();
    }

    private static String tr(String key, Object... args) {
        return I18n.get("changmin_villager_turret.signs.hero." + key, args);
    }
}
