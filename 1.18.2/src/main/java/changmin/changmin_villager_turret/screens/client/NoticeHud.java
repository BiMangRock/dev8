package changmin.changmin_villager_turret.screens.client;

import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import changmin.changmin_villager_turret.changmin_villager_turret;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;

/** 지금은 할 수 없는 까닭을 화면 아래쪽에 잠깐 거는 나무 팻말 */
public final class NoticeHud {

    private static final ResourceLocation WIDGETS = new ResourceLocation(changmin_villager_turret.MODID, "textures/gui/widgets.png");
    private static final long SHOW_MS = 2500L;
    private static final float FADE_MS = 200.0F;
    private static final int HEIGHT = 20;
    /** 화면 아래에서 떨어진 높이. 핫바와 아이템 이름을 가리지 않습니다. */
    private static final int LIFT = 88;

    @Nullable
    private static String key;
    private static long shownAt;

    private NoticeHud() {}

    public static void receive(String next) {
        key = next;
        shownAt = Util.getMillis();
    }

    static void clear() {
        key = null;
    }

    static void render(PoseStack pose, int width, int height) {
        if (key == null) return;
        long age = Util.getMillis() - shownAt;
        if (age >= SHOW_MS) {
            key = null;
            return;
        }
        float show = Mth.clamp((SHOW_MS - age) / FADE_MS, 0.0F, 1.0F);
        Font font = Minecraft.getInstance().font;
        String text = I18n.get("changmin_villager_turret.notice." + key);
        int w = font.width(text) + 29;
        // 처음에 좌우로 짧게 흔들립니다
        int shake = age < 300L ? Math.round(Mth.sin(age / 300.0F * Mth.TWO_PI * 2.0F) * 3.0F * (1.0F - age / 300.0F)) : 0;
        int x = (width - w) / 2 + shake;
        int y = height - LIFT;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        HudParts.alpha = show;
        HudParts.PLATE.stretch(pose, x, y, w, HEIGHT, 4);
        HudParts.alpha = 1.0F;
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, show);
        lock(pose, x + 8, y + 5);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        int alpha = Math.max(8, (int) (255.0F * show)) << 24;
        font.draw(pose, text, x + 22, y + 7, alpha | 0x3D2110);
        font.draw(pose, text, x + 21, y + 6, alpha | 0xFFF2CF);
        RenderSystem.enableBlend();
    }

    /** 창 부품 그림(widgets.png)의 자물쇠 */
    private static void lock(PoseStack pose, int x, int y) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, WIDGETS);
        GuiComponent.blit(pose, x, y, 176, 112, 8, 9, 256, 256);
    }
}
