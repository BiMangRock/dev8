package changmin.changmin_villager_turret.screens.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.api.WaveMutation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** 현황판 텍스처 안의 자리. 값은 도안의 layout.json과 같습니다. */
enum HudParts {
    BAR_BG(100, 186, 82, 7), BAR_TIME(100, 194, 80, 5), BAR_LAST(100, 200, 80, 5), BAR_REST(100, 206, 80, 5),
    PIP_DONE(184, 186, 4, 5), PIP_NOW(190, 186, 4, 5), PIP_NEXT(196, 186, 4, 5),
    TAG(0, 214, 18, 13), TAG_OK(20, 214, 18, 13), TAG_PAD(40, 214, 18, 13), TAG_WARN(60, 214, 18, 13),
    CHAIN(80, 214, 2, 4), PLATE(0, 186, 44, 20), PANEL(46, 186, 24, 24), MUTATION_FRAME(0, 229, 20, 20),
    FACE_WARN(46, 229, 22, 26), FACE_WARN_2(70, 229, 22, 26), HEALTH(184, 194, 18, 3),
    FOE_FRAME(94, 229, 20, 20), FOE_ON(116, 229, 20, 20), ZOMBIE(140, 229, 9, 9), CHECK(152, 229, 9, 8), GEM(164, 229, 7, 8),
    BANG(182, 229, 4, 7), UNKNOWN(140, 240, 16, 16), PAD(160, 240, 16, 9), PAD_DOWN(178, 248, 16, 8),
    CELL(178, 240, 10, 7), CELL_ON(190, 240, 10, 7), MINI(184, 199, 16, 13),
    /** 단색 막대에 쓰는 흰 칸 */
    WHITE(250, 250, 4, 4);

    static final ResourceLocation TEXTURE = new ResourceLocation(changmin_villager_turret.MODID, "textures/gui/battle_hud.png");
    static final ResourceLocation FACES = new ResourceLocation(changmin_villager_turret.MODID, "textures/gui/battle_hud_faces.png");
    private static final int SIZE = 256;

    static final int FRAME_WIDTH = 96;
    static final int FRAME_HEIGHT = 31;

    private static final List<String> ENEMIES = List.of("zombie", "zombie_gold", "zombie_iron", "zombie_diamond", "zombie_netherite",
            "healer_zombie", "assassin2", "zombie_commander", "angel_zombie", "raged_angel_zombie", "zombie_boss", "apostle");
    private static final List<String> TURRETS = List.of("villager_turret", "trident_turret", "tanker_turret", "healer_turret",
            "lightning_wizard", "plasma_wizard", "bee_summoner_turret", "iron_golem_turret", "snow_golem_turret",
            "resource_villager", "resource_villager_easy");

    static final int ENEMY_FACE_V = 20;

    private final int u;
    private final int v;
    final int width;
    final int height;

    HudParts(int u, int v, int width, int height) {
        this.u = u;
        this.v = v;
        this.width = width;
        this.height = height;
    }

    int u() { return this.u; }
    int v() { return this.v; }

    void draw(PoseStack pose, int x, int y) {
        draw(pose, x, y, this.width);
    }

    /** 왼쪽부터 width칸만 그립니다. (막대) */
    void draw(PoseStack pose, int x, int y, int width) {
        if (width > 0) blit(TEXTURE, pose, x, y, this.u, this.v, width, this.height);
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

    /** 판의 왼쪽 반이나 오른쪽 반. 변이가 없으면 기본 판 */
    static void frameHalf(PoseStack pose, int x, int y, WaveMutation mutation, boolean right) {
        int index = mutation == null ? 0 : mutation.ordinal() + 1;
        int half = FRAME_WIDTH / 2;
        int offset = right ? half : 0;
        blit(TEXTURE, pose, x + offset, y, index % 2 * 98 + offset, index / 2 * FRAME_HEIGHT, half, FRAME_HEIGHT);
    }

    /** 배너로 크게 쓰는 판. 두 끝은 그대로 두고 가운데만 늘립니다. */
    static void frameWide(PoseStack pose, int x, int y, int width, WaveMutation left, WaveMutation right) {
        int cap = 24;
        int from = left == null ? 0 : left.ordinal() + 1;
        int to = right == null ? 0 : right.ordinal() + 1;
        int half = (width - 2 * cap) / 2;
        blit(TEXTURE, pose, x, y, from % 2 * 98, from / 2 * FRAME_HEIGHT, cap, FRAME_HEIGHT);
        GuiComponent.blit(pose, x + cap, y, half, FRAME_HEIGHT, from % 2 * 98 + 30, from / 2 * FRAME_HEIGHT, 14, FRAME_HEIGHT, SIZE, SIZE);
        GuiComponent.blit(pose, x + cap + half, y, width - 2 * cap - half, FRAME_HEIGHT, to % 2 * 98 + 52, to / 2 * FRAME_HEIGHT, 14, FRAME_HEIGHT, SIZE, SIZE);
        blit(TEXTURE, pose, x + width - cap, y, to % 2 * 98 + 72, to / 2 * FRAME_HEIGHT, cap, FRAME_HEIGHT);
    }

    static void mutationIcon(PoseStack pose, int x, int y, WaveMutation mutation) {
        blit(FACES, pose, x, y, mutation.ordinal() * 18, 0, 16, 16);
    }

    static int enemyFaceU(String enemy) {
        return ENEMIES.indexOf(enemy) * 20;
    }

    static void enemyFace(PoseStack pose, int x, int y, String enemy) {
        blit(FACES, pose, x, y, ENEMIES.indexOf(enemy) * 20, 20, 18, 18);
    }

    static void enemyFaceSmall(PoseStack pose, int x, int y, int size, String enemy) {
        bind(FACES);
        GuiComponent.blit(pose, x, y, size, size, ENEMIES.indexOf(enemy) * 20, 20, 18, 18, SIZE, SIZE);
    }

    static void turretFace(PoseStack pose, int x, int y, String turret, boolean hurt) {
        int index = TURRETS.indexOf(turret);
        if (index >= 0) blit(FACES, pose, x, y, index * 20, hurt ? 60 : 40, 18, 18);
    }

    static void turretFaceSmall(PoseStack pose, int x, int y, int size, String turret) {
        bind(FACES);
        GuiComponent.blit(pose, x, y, size, size, TURRETS.indexOf(turret) * 20, 40, 18, 18, SIZE, SIZE);
    }

    private static void blit(ResourceLocation texture, PoseStack pose, int x, int y, int u, int v, int width, int height) {
        bind(texture);
        GuiComponent.blit(pose, x, y, u, v, width, height, SIZE, SIZE);
    }

    /** 그리는 조각의 진하기. 배너가 나타나고 사라질 때만 바꿉니다. */
    static float alpha = 1.0F;

    private static void bind(ResourceLocation texture) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
        RenderSystem.setShaderTexture(0, texture);
    }
}
