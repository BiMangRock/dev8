package changmin.changmin_villager_turret.screens.client;

import changmin.changmin_villager_turret.api.WaveMutation;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End.ApostleOfTheEndEntity;
import changmin.changmin_villager_turret.roulette.client.PropRenderer;
import changmin.changmin_villager_turret.signs.SignsClientConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** 현황판 아래에 뜨는 큰 보스 체력바. 깎인 만큼은 잠시 밝게 남았다가 줄어듭니다. */
public final class BossBar {

    private static final int WHITE = 0xFFFFFF;
    private static final int CREAM = 0xFDF3D4;
    private static final int ICE = 0xA9EFFF;
    private static final int DARK = 0x2B1A12;
    private static final int GOLD = 0xFFE08A;

    private static final double SEE = 64.0D;
    private static final int WIDTH = 206;
    private static final int FACE = 24;
    private static final long FADE_MS = 400L;
    /** 맞은 뒤 이만큼 기다렸다가 밝은 부분이 줄어듭니다. */
    private static final long TRAIL_WAIT_MS = 350L;
    private static final float TRAIL_SPEED = 0.6F;
    private static final int SUMMON_SOON_TICKS = 200;

    @Nullable
    private static LivingEntity boss;
    private static int others;
    private static long since;
    private static long hitAt;
    private static long drawnAt;
    private static float health;
    /** 밝게 남은 부분의 끝(비율) */
    private static float trail;

    private BossBar() {}

    /** 체력바에 나온 보스는 머리 위 글자를 쓰지 않습니다. */
    public static boolean shows(Entity entity) {
        return entity == boss && SignsClientConfig.BOSS_BAR.get() && !Minecraft.getInstance().options.hideGui;
    }

    /** 보던 보스가 살아 있으면 그대로, 아니면 가장 가까운 보스 */
    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            boss = null;
            return;
        }
        if (mc.player.tickCount % 5 != 0 && (boss == null || boss.isAlive())) return;
        List<LivingEntity> bosses = new ArrayList<>();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (Foes.isBoss(entity) && !(entity instanceof changmin.changmin_villager_turret.dare.devil.TrueDevilEntity) && entity.isAlive() && entity.distanceToSqr(mc.player) < SEE * SEE) bosses.add((LivingEntity) entity);
        }
        others = Math.max(0, bosses.size() - 1);
        if (boss != null && bosses.contains(boss)) return;
        LivingEntity next = null;
        for (LivingEntity one : bosses) if (next == null || one.distanceToSqr(mc.player) < next.distanceToSqr(mc.player)) next = one;
        boss = next;
        if (next == null) return;
        since = Util.getMillis();
        health = next.getHealth();
        trail = Mth.clamp(health / next.getMaxHealth(), 0.0F, 1.0F);
    }

    static void render(GuiGraphics gui, int width) {
        Minecraft mc = Minecraft.getInstance();
        LivingEntity one = boss;
        if (one == null || !one.isAlive() || !SignsClientConfig.BOSS_BAR.get() || mc.options.renderDebug || PropRenderer.isSceneSeen() || BannerHud.isShown() || changmin.changmin_villager_turret.roulette.Live.has(net.minecraft.client.Minecraft.getInstance().player, changmin.changmin_villager_turret.roulette.Fx.ALL_A_DREAM)) return;
        long now = Util.getMillis();
        float max = Math.max(1.0F, one.getMaxHealth());
        float share = Mth.clamp(one.getHealth() / max, 0.0F, 1.0F);
        if (one.getHealth() < health) hitAt = now;
        health = one.getHealth();
        float step = Math.min(200L, now - drawnAt) / 1000.0F * TRAIL_SPEED;
        drawnAt = now;
        trail = trail <= share ? share : now - hitAt < TRAIL_WAIT_MS ? trail : Math.max(share, trail - step);

        ApostleOfTheEndEntity apostle = one instanceof ApostleOfTheEndEntity a ? a : null;
        int angels = apostle == null ? 0 : apostle.getSummonedAngelsCount();
        float in = Mth.clamp((now - since) / (float) FADE_MS, 0.0F, 1.0F);
        int x = BattleHud.middle(width) - WIDTH / 2;
        int y = BattleHud.bottom() + 6 - Math.round(8.0F * (1.0F - in) * (1.0F - in));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // 판과 얼굴
        WaveMutation frame = apostle == null ? WaveMutation.BLOOD_MOON : WaveMutation.OMEN;
        HudParts.frameWide(gui, x + FACE, y, WIDTH - FACE, frame, frame);
        PoseStack pose = gui.pose();
        pose.pushPose();
        pose.translate(x, y + 3.0D, 0.0D);
        pose.scale(1.3F, 1.3F, 1.0F);
        HudParts.MUTATION_FRAME.draw(gui, 0, 0);
        HudParts.enemyFace(gui, 1, 1, apostle == null ? "zombie_boss" : "apostle");
        pose.popPose();

        Font font = mc.font;
        String name = one.getType().getDescription().getString();
        if (others > 0) name = tr("more", name, others);
        text(gui, font, name, x + FACE + 10, y + 8, WHITE, DARK);
        String left = Mth.ceil(one.getHealth()) + " / " + Mth.ceil(max);
        text(gui, font, left, x + WIDTH - 9 - (font.width(left) - 1), y + 8, angels > 0 ? ICE : CREAM, DARK);
        bar(gui, x + FACE + 9, y + 18, WIDTH - FACE - 18, share, angels > 0, apostle != null, now);

        if (angels > 0) {
            String guard = tr("guarded", angels);
            int faces = Math.min(3, angels);
            int w = font.width(guard) + 9 + faces * 14;
            int at = x + (WIDTH + FACE - w) / 2;
            HudParts.TAG_PAD.stretch(gui, at, y + 31, w, 15, 3);
            for (int i = 0; i < faces; i++) HudParts.enemyFaceSmall(gui, at + 4 + i * 14, y + 32, 13, "angel_zombie");
            text(gui, font, guard, at + 5 + faces * 14, y + 35, CREAM, 0x11302E);
        } else if (apostle != null && apostle.getSummonTimer() < SUMMON_SOON_TICKS) {
            String soon = tr("summon", Mth.ceil(apostle.getSummonTimer() / 20.0F));
            int w = font.width(soon) + 9;
            int at = x + (WIDTH + FACE - w) / 2;
            HudParts.TAG_WARN.stretch(gui, at, y + 31, w, 13, 3);
            text(gui, font, soon, at + 5, y + 34, WHITE, 0x5E1A17);
        }
    }

    private static void bar(GuiGraphics gui, int x, int y, int width, float share, boolean guarded, boolean half, long now) {
        int filled = Math.max(1, Mth.ceil(width * share));
        fill(gui, x - 1, y - 1, width + 2, 8, 0xFF000000 | DARK);
        fill(gui, x, y, width, 6, 0xFF3A1518);
        fill(gui, x, y, Mth.ceil(width * trail), 6, 0xFFFFE9A8);
        fill(gui, x, y, filled, 6, guarded ? 0xFF4FB9D6 : 0xFFD8392F);
        fill(gui, x, y, filled, 2, guarded ? 0xFFA9EFFF : 0xFFFF7A63);
        for (int i = 1; i < 10; i++) fill(gui, x + width * i / 10, y, 1, 6, 0x8C140806);
        if (guarded) {
            for (int i = 0; i < 8; i++) fill(gui, x + (int) ((i * (width / 8.0F) + now * 0.014F) % (width - 3)), y, 3, 6, 0x59FFFFFF);
        }
        // 절반이 되면 분노합니다
        if (half) fill(gui, x + width / 2 - 1, y - 2, 3, 10, 0xFF000000 | GOLD);
        RenderSystem.enableBlend();
    }

    private static void fill(GuiGraphics gui, int x, int y, int width, int height, int argb) {
        gui.fill(x, y, x + width, y + height, argb);
    }

    private static void text(GuiGraphics gui, Font font, String text, int x, int y, int color, int shadow) {
        gui.drawString(font, text, x + 1, y + 1, shadow, false);
        gui.drawString(font, text, x, y, color, false);
        RenderSystem.enableBlend();
    }

    private static String tr(String key, Object... args) {
        return I18n.get("changmin_villager_turret.signs.boss." + key, args);
    }
}
