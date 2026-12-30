package changmin.changmin_villager_turret.screens.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Consumer;

/**
 * 현황판의 나무 판 그림을 월드 안(머리 위)에 그립니다. 좌표는 이름표와 같아서 아래로 갈수록 y가 커집니다.
 * 겹친 조각이 깜빡이지 않도록 나중에 그리는 것을 조금씩 앞으로 당깁니다.
 */
public final class PlatePainter {

    private static final int SHADOW = 0x2B1A12;
    private static final float SIZE = 256.0F;
    private static final float STEP = -0.35F;

    private final Matrix4f at;
    private final MultiBufferSource buffers;
    private final Font font;
    private final PoseStack pose;

    public PlatePainter(PoseStack pose, MultiBufferSource buffers, Font font) {
        this.pose = pose;
        this.at = pose.last().pose();
        this.buffers = buffers;
        this.font = font;
    }

    /** 모서리를 살려 늘린 나무 판 */
    public void board(int x, int y, int width, int height) {
        HudParts part = HudParts.PLATE;
        int edge = 4;
        int[] fromX = {0, edge, part.width - edge, part.width};
        int[] fromY = {0, edge, part.height - edge, part.height};
        int[] toX = {0, edge, width - edge, width};
        int[] toY = {0, edge, height - edge, height};
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                quad(x + toX[i], y + toY[j], x + toX[i + 1], y + toY[j + 1], part.u() + fromX[i], part.v() + fromY[j], part.u() + fromX[i + 1], part.v() + fromY[j + 1], 0, 0xFFFFFF);
            }
        }
    }

    /** 단계 점 하나. order가 음수면 지난 단계, 0이면 지금 */
    public void pip(int x, int y, int order) {
        HudParts part = order < 0 ? HudParts.PIP_DONE : order == 0 ? HudParts.PIP_NOW : HudParts.PIP_NEXT;
        quad(x, y, x + part.width, y + part.height, part.u(), part.v(), part.u() + part.width, part.v() + part.height, 1, 0xFFFFFF);
    }

    public void bar(int x, int y, int width, float value, int color) {
        solid(x, y, x + width, y + 4, 1, SHADOW);
        solid(x + 1, y + 1, x + 1 + (width - 2) * value, y + 3, 2, color);
    }

    public void text(String text, float x, float y, int color) {
        layer(1, matrix -> this.font.drawInBatch(text, x + 1.0F, y + 1.0F, 0xFF000000 | SHADOW, false, matrix, this.buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT));
        layer(2, matrix -> this.font.drawInBatch(text, x, y, 0xFF000000 | color, false, matrix, this.buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT));
    }

    /** 바탕 없이 한 가지 색 네모. 뒤에 그리는 것일수록 layer를 크게 줍니다. */
    public void fill(float x, float y, float width, float height, int layer, int color) {
        solid(x, y, x + width, y + height, layer, color);
    }

    /** 그림자 없는 글자 */
    public void print(String text, float x, float y, int layer, int color) {
        layer(layer, matrix -> this.font.drawInBatch(text, x, y, 0xFF000000 | color, false, matrix, this.buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT));
    }

    /** 적의 얼굴. enemy는 엔티티의 등록 이름 */
    public void face(String enemy, int x, int y, int size, int layer) {
        int u = HudParts.enemyFaceU(enemy);
        quad(HudParts.FACES, x, y, x + size, y + size, u, HudParts.ENEMY_FACE_V, u + 18, HudParts.ENEMY_FACE_V + 18, layer, 0xFFFFFF);
    }

    private void layer(int layer, Consumer<Matrix4f> draw) {
        this.pose.pushPose();
        this.pose.translate(0.0D, 0.0D, layer * STEP);
        draw.accept(this.pose.last().pose());
        this.pose.popPose();
    }

    private void solid(float x0, float y0, float x1, float y1, int layer, int color) {
        // 흰 점 하나를 늘려 단색으로 씁니다
        quad(x0, y0, x1, y1, HudParts.WHITE.u() + 0.5F, HudParts.WHITE.v() + 0.5F, HudParts.WHITE.u() + 0.5F, HudParts.WHITE.v() + 0.5F, layer, color);
    }

    private void quad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int layer, int color) {
        quad(HudParts.TEXTURE, x0, y0, x1, y1, u0, v0, u1, v1, layer, color);
    }

    private void quad(ResourceLocation texture, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int layer, int color) {
        VertexConsumer out = this.buffers.getBuffer(RenderType.text(texture));
        float z = layer * STEP;
        vertex(out, x0, y1, z, u0, v1, color);
        vertex(out, x1, y1, z, u1, v1, color);
        vertex(out, x1, y0, z, u1, v0, color);
        vertex(out, x0, y0, z, u0, v0, color);
    }

    private void vertex(VertexConsumer out, float x, float y, float z, float u, float v, int color) {
        out.vertex(this.at, x, y, z).color(color >> 16 & 255, color >> 8 & 255, color & 255, 255).uv(u / SIZE, v / SIZE).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }
}
