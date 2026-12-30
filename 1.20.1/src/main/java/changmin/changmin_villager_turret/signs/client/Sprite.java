package changmin.changmin_villager_turret.signs.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.resources.ResourceLocation;

/** 표시에 쓰는 작은 그림이 textures/gui/signs.png 안에 있는 자리 */
enum Sprite {
    STAR(0, 0, 9, 9), ICE(12, 0, 7, 8), FROST(24, 0, 24, 24);

    static final ResourceLocation TEXTURE = new ResourceLocation(changmin_villager_turret.MODID, "textures/gui/signs.png");
    private static final float WIDTH = 64.0F, HEIGHT = 32.0F;

    final float u0, v0, u1, v1;
    /** 높이에 견준 너비 */
    final double wide;

    Sprite(int u, int v, int width, int height) {
        this.u0 = u / WIDTH;
        this.v0 = v / HEIGHT;
        this.u1 = (u + width) / WIDTH;
        this.v1 = (v + height) / HEIGHT;
        this.wide = width / (double) height;
    }
}
