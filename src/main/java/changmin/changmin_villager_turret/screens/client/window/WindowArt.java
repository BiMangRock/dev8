package changmin.changmin_villager_turret.screens.client.window;

import changmin.changmin_villager_turret.changmin_villager_turret;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;

/** widgets.png 안의 부품. 값은 도안의 layout.json과 같습니다. */
enum WindowArt {
    TAB(0, 0, 68, 17), TAB_HOVER(70, 0, 68, 17), TAB_ON(140, 0, 68, 17),
    CARD(0, 20, 61, 42), CARD_HOVER(63, 20, 61, 42), CARD_ON(126, 20, 61, 42),
    BUY(0, 66, 60, 20), BUY_HOVER(62, 66, 60, 20), PLAIN(124, 66, 60, 20), PLAIN_HOVER(186, 66, 60, 20),
    WARN(0, 88, 60, 20), WARN_HOVER(62, 88, 60, 20), BUTTON_OFF(124, 88, 60, 20),
    NODE_LOCK(0, 112, 22, 22), NODE_OPEN(24, 112, 22, 22), NODE_OPEN_HOVER(48, 112, 22, 22),
    NODE_OWN(72, 112, 22, 22), NODE_MAX(96, 112, 22, 22), NODE_SHUT(120, 112, 22, 22),
    SELECT(144, 110, 26, 26), LOCK(176, 112, 8, 9), CHECK(188, 112, 9, 8), UP(200, 112, 7, 7), CROSS(210, 112, 7, 7),
    ARROW(220, 112, 12, 7), ARROW_ON(234, 112, 12, 7),
    LINK_OFF(0, 140, 5, 5), LINK_ON(8, 140, 5, 5), LINK_SHUT(16, 140, 5, 5),
    BAR_XP(0, 150, 74, 5), BAR_HP(0, 157, 74, 5), BOX(80, 150, 11, 11), BOX_ON(94, 150, 11, 11),
    SLOT(110, 150, 18, 18), TIP(0, 170, 24, 24), TAG(30, 170, 14, 13), TAG_NEW(46, 170, 14, 13);

    private static final ResourceLocation TEXTURE = gui("widgets");
    private static final int SIZE = 256;

    final int u;
    final int v;
    final int width;
    final int height;

    WindowArt(int u, int v, int width, int height) {
        this.u = u;
        this.v = v;
        this.width = width;
        this.height = height;
    }

    static ResourceLocation gui(String name) {
        return new ResourceLocation(changmin_villager_turret.MODID, "textures/gui/" + name + ".png");
    }

    void draw(PoseStack pose, int x, int y) {
        draw(pose, x, y, this.width);
    }

    void draw(PoseStack pose, int x, int y, int width) {
        bind(TEXTURE);
        if (width > 0) GuiComponent.blit(pose, x, y, this.u, this.v, width, this.height, SIZE, SIZE);
    }

    /** 모서리는 그대로 두고 가운데만 늘립니다. */
    void stretch(PoseStack pose, int x, int y, int width, int height, int edge) {
        bind(TEXTURE);
        int[] fromX = {0, edge, this.width - edge, this.width};
        int[] fromY = {0, edge, this.height - edge, this.height};
        int[] toX = {0, edge, width - edge, width};
        int[] toY = {0, edge, height - edge, height};
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                GuiComponent.blit(pose, x + toX[i], y + toY[j], toX[i + 1] - toX[i], toY[j + 1] - toY[j],
                        this.u + fromX[i], this.v + fromY[j], fromX[i + 1] - fromX[i], fromY[j + 1] - fromY[j], SIZE, SIZE);
            }
        }
    }

    /** 잇는 줄. 가운데 한 칸의 색으로 채웁니다. */
    void link(PoseStack pose, int x, int y, int width, int height) {
        GuiComponent.fill(pose, x, y, x + width, y + height, this == LINK_ON ? 0xFFA9762A : 0xFF11302E);
        bind(TEXTURE);
        GuiComponent.blit(pose, x + 1, y + 1, width - 2, height - 2, this.u + 2, this.v + 2, 1, 1, SIZE, SIZE);
    }

    static void bind(ResourceLocation texture) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }
}
