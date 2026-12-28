package changmin.changmin_villager_turret.screens.client.window;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.resources.ResourceLocation;

/** shop_parts.png 안의 부품: 등급 머리, 새로 뽑기, 자물쇠와 사슬, 하트, 단골 카드 꼬리표 */
enum ShopParts {
    HEAD_1(24, 48, 12, 12), HEAD_2(38, 48, 12, 12), HEAD_3(52, 48, 12, 12), HEAD_4(66, 48, 12, 12),
    ROLL(0, 0, 10, 10), LOCK_ON(14, 0, 10, 12), LOCK_OFF(28, 0, 11, 12), CHAIN(44, 0, 8, 5),
    HEART(84, 0, 10, 9), HEART_OFF(96, 0, 10, 9),
    CHIP(0, 20, 40, 17), CHIP_HOVER(42, 20, 40, 17), GLOW(86, 20, 24, 24);

    private static final ResourceLocation TEXTURE = WindowArt.gui("shop_parts");
    private static final int TEXTURE_WIDTH = 128;
    private static final int TEXTURE_HEIGHT = 64;
    private static final int EDGE = 4;

    final int u;
    final int v;
    final int width;
    final int height;

    ShopParts(int u, int v, int width, int height) {
        this.u = u;
        this.v = v;
        this.width = width;
        this.height = height;
    }

    static ShopParts head(int tier) {
        return values()[HEAD_1.ordinal() + tier];
    }

    void draw(PoseStack pose, int x, int y) {
        draw(pose, x, y, 1);
    }

    void draw(PoseStack pose, int x, int y, int times) {
        WindowArt.bind(TEXTURE);
        blit(pose, x, y, this.width * times, this.height * times, 0, 0, this.width, this.height);
    }

    /** 양 끝은 그대로 두고 가운데만 옆으로 늘립니다. */
    void widen(PoseStack pose, int x, int y, int width) {
        WindowArt.bind(TEXTURE);
        blit(pose, x, y, EDGE, this.height, 0, 0, EDGE, this.height);
        blit(pose, x + EDGE, y, width - EDGE * 2, this.height, EDGE, 0, this.width - EDGE * 2, this.height);
        blit(pose, x + width - EDGE, y, EDGE, this.height, this.width - EDGE, 0, EDGE, this.height);
    }

    /** 가운데를 비운 테두리 */
    void frame(PoseStack pose, int x, int y, int width, int height) {
        WindowArt.bind(TEXTURE);
        int[] fromX = {0, EDGE, this.width - EDGE, this.width}, fromY = {0, EDGE, this.height - EDGE, this.height};
        int[] toX = {0, EDGE, width - EDGE, width}, toY = {0, EDGE, height - EDGE, height};
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                if (i != 1 || j != 1) blit(pose, x + toX[i], y + toY[j], toX[i + 1] - toX[i], toY[j + 1] - toY[j], fromX[i], fromY[j], fromX[i + 1] - fromX[i], fromY[j + 1] - fromY[j]);
            }
        }
    }

    private void blit(PoseStack pose, int x, int y, int width, int height, int fromX, int fromY, int fromWidth, int fromHeight) {
        GuiComponent.blit(pose, x, y, width, height, this.u + fromX, this.v + fromY, fromWidth, fromHeight, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }
}
