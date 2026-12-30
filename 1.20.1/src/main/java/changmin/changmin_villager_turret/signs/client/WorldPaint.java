package changmin.changmin_villager_turret.signs.client;

import changmin.changmin_villager_turret.screens.client.PlatePainter;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.function.Consumer;

/** 월드 안에 단색 판과 큰 글자를 그립니다. 좌표는 월드 좌표이고, 카메라 자리는 여기서 뺍니다. */
final class WorldPaint {

    private static final float TEXT_SIZE = 0.025F;
    /** 이보다 멀면 글자가 작아지지 않게 키웁니다(블록). */
    private static final double TEXT_FAR = 9.0D;

    private final PoseStack pose;
    private final MultiBufferSource buffers;
    private final Camera camera;
    private final Vec3 eye;
    private final Matrix4f matrix;

    WorldPaint(PoseStack pose, MultiBufferSource buffers, Camera camera) {
        this.pose = pose;
        this.buffers = buffers;
        this.camera = camera;
        this.eye = camera.getPosition();
        this.matrix = pose.last().pose();
    }

    private void dot(VertexConsumer out, double x, double y, double z, int color, float alpha) {
        out.vertex(this.matrix, (float) (x - this.eye.x), (float) (y - this.eye.y), (float) (z - this.eye.z))
                .color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0F * Mth.clamp(alpha, 0.0F, 1.0F))).endVertex();
    }

    /** 바닥에 누운 네모 */
    void floor(double x0, double z0, double x1, double z1, double y, int color, float alpha) {
        VertexConsumer out = this.buffers.getBuffer(Type.FLAT);
        dot(out, x0, y, z0, color, alpha);
        dot(out, x0, y, z1, color, alpha);
        dot(out, x1, y, z1, color, alpha);
        dot(out, x1, y, z0, color, alpha);
    }

    /** 바닥에 누운 고리의 한 토막 */
    void arc(double cx, double cz, double y, double inner, double outer, double from, double to, int color, float alpha) {
        VertexConsumer out = this.buffers.getBuffer(Type.FLAT);
        double c0 = Math.cos(from), s0 = Math.sin(from), c1 = Math.cos(to), s1 = Math.sin(to);
        dot(out, cx + c0 * inner, y, cz + s0 * inner, color, alpha);
        dot(out, cx + c0 * outer, y, cz + s0 * outer, color, alpha);
        dot(out, cx + c1 * outer, y, cz + s1 * outer, color, alpha);
        dot(out, cx + c1 * inner, y, cz + s1 * inner, color, alpha);
    }

    /** 평평한 고리 전체 */
    void ring(double cx, double cz, double y, double radius, double width, int color, float alpha) {
        int parts = Mth.clamp((int) (radius * 16.0D), 24, 96);
        for (int i = 0; i < parts; i++) arc(cx, cz, y, radius - width, radius, Mth.TWO_PI * i / parts, Mth.TWO_PI * (i + 1) / parts, color, alpha);
    }

    /** 네 토막으로 끊긴 고리. turn만큼 돌려 그립니다. */
    void mark(double cx, double cz, double y, double radius, double turn, int color, float alpha) {
        for (int i = 0; i < 4; i++) {
            double from = turn + Mth.HALF_PI * i;
            for (int j = 0; j < 4; j++) arc(cx, cz, y, radius * 0.76D, radius, from + 0.24D * j, from + 0.24D * (j + 1), color, alpha);
        }
    }

    /** 위로 갈수록 옅어지는 벽 한 장 */
    void wall(double x0, double z0, double x1, double z1, double y, double height, int color, float alpha, boolean glow) {
        VertexConsumer out = this.buffers.getBuffer(glow ? Type.GLOW : Type.FLAT);
        dot(out, x0, y, z0, color, alpha);
        dot(out, x1, y, z1, color, alpha);
        dot(out, x1, y + height, z1, color, 0.0F);
        dot(out, x0, y + height, z0, color, 0.0F);
    }

    /** 네모난 빛기둥 */
    void pillar(double cx, double cz, double y, double half, double height, double turn, int color, float alpha) {
        double reach = half * Math.sqrt(2.0D);
        for (int i = 0; i < 4; i++) {
            double from = turn + Mth.HALF_PI * i, to = from + Mth.HALF_PI;
            wall(cx + Math.cos(from) * reach, cz + Math.sin(from) * reach, cx + Math.cos(to) * reach, cz + Math.sin(to) * reach, y, height, color, alpha, true);
        }
    }

    /**
     * 늘 화면을 보는 글자. at이 가운데입니다.
     *
     * @param side 화면 오른쪽으로 옮기는 거리(블록)
     */
    void text(String text, Vec3 at, double side, float size, int color, int shadow, float alpha) {
        int opacity = (int) (255.0F * Mth.clamp(alpha, 0.0F, 1.0F));
        if (opacity < 8) return;
        Font font = Minecraft.getInstance().font;
        float scale = TEXT_SIZE * size * (float) Math.max(1.0D, at.distanceTo(this.eye) / TEXT_FAR);
        float x = -(font.width(text) - 1) / 2.0F;
        this.pose.pushPose();
        this.pose.translate(at.x - this.eye.x, at.y - this.eye.y, at.z - this.eye.z);
        this.pose.mulPose(this.camera.rotation());
        this.pose.translate(-side, 0.0D, 0.0D);
        this.pose.scale(-scale, -scale, scale);
        font.drawInBatch(text, x + 1.0F, -3.0F, opacity << 24 | shadow, false, this.pose.last().pose(), this.buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        this.pose.translate(0.0D, 0.0D, -0.4D);
        font.drawInBatch(text, x, -4.0F, opacity << 24 | color, false, this.pose.last().pose(), this.buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        this.pose.popPose();
    }

    /** 이 자리가 눈에서 이만큼 안에 있는지 */
    boolean near(Vec3 at, double distance) {
        return at.distanceToSqr(this.eye) < distance * distance;
    }

    private void facing(Vec3 at, Runnable draw) {
        this.pose.pushPose();
        this.pose.translate(at.x - this.eye.x, at.y - this.eye.y, at.z - this.eye.z);
        this.pose.mulPose(this.camera.rotation());
        draw.run();
        this.pose.popPose();
    }

    /** 늘 화면을 보는 작은 그림. at이 가운데이고 height는 블록 */
    void sprite(Sprite sprite, Vec3 at, double height, float alpha) {
        facing(at, () -> {
            VertexConsumer out = this.buffers.getBuffer(RenderType.text(Sprite.TEXTURE));
            Matrix4f to = this.pose.last().pose();
            float w = (float) (height * sprite.wide * 0.5D), h = (float) (height * 0.5D);
            corner(out, to, w, -h, 0.0F, sprite.u0, sprite.v1, alpha);
            corner(out, to, -w, -h, 0.0F, sprite.u1, sprite.v1, alpha);
            corner(out, to, -w, h, 0.0F, sprite.u1, sprite.v0, alpha);
            corner(out, to, w, h, 0.0F, sprite.u0, sprite.v0, alpha);
        });
    }

    /** 바닥에 누운 작은 그림 */
    void decal(Sprite sprite, double x, double y, double z, double half, float alpha) {
        VertexConsumer out = this.buffers.getBuffer(RenderType.text(Sprite.TEXTURE));
        float cx = (float) (x - this.eye.x), cy = (float) (y - this.eye.y), cz = (float) (z - this.eye.z), h = (float) half;
        corner(out, this.matrix, cx - h, cy, cz - h, sprite.u0, sprite.v0, alpha);
        corner(out, this.matrix, cx - h, cy, cz + h, sprite.u0, sprite.v1, alpha);
        corner(out, this.matrix, cx + h, cy, cz + h, sprite.u1, sprite.v1, alpha);
        corner(out, this.matrix, cx + h, cy, cz - h, sprite.u1, sprite.v0, alpha);
    }

    private static void corner(VertexConsumer out, Matrix4f to, float x, float y, float z, float u, float v, float alpha) {
        out.vertex(to, x, y, z).color(255, 255, 255, (int) (255.0F * Mth.clamp(alpha, 0.0F, 1.0F))).uv(u, v).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }

    /** 늘 화면을 보는 물건 그림. side는 화면 오른쪽으로 옮기는 거리(블록) */
    void item(ItemStack stack, Vec3 at, double side, float size) {
        if (size < 0.02F) return;
        facing(at, () -> {
            this.pose.translate(-side, 0.0D, 0.0D);
            this.pose.mulPose(Axis.YP.rotationDegrees(180.0F));
            this.pose.scale(size, size, size);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.GUI, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, this.pose, this.buffers, null, 0);
        });
    }

    /** 늘 화면을 보는 나무 판 조각들. 크기 1이 이름표와 같습니다. */
    void plate(Vec3 at, float size, Consumer<PlatePainter> draw) {
        facing(at, () -> {
            this.pose.scale(-TEXT_SIZE * size, -TEXT_SIZE * size, TEXT_SIZE * size);
            draw.accept(new PlatePainter(this.pose, this.buffers, Minecraft.getInstance().font));
        });
    }

    private static final class Type extends RenderType {

        /** 뒤에 있는 것을 가리지 않는 비치는 단색 */
        static final RenderType FLAT = paint("changmin_villager_turret_sign", TRANSLUCENT_TRANSPARENCY);
        static final RenderType GLOW = paint("changmin_villager_turret_sign_glow", LIGHTNING_TRANSPARENCY);

        private Type(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }

        private static RenderType paint(String name, TransparencyStateShard transparency) {
            return create(name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 4096, false, false,
                    CompositeState.builder()
                            .setShaderState(POSITION_COLOR_SHADER)
                            .setTransparencyState(transparency)
                            .setCullState(NO_CULL)
                            .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                            .setWriteMaskState(COLOR_WRITE)
                            .createCompositeState(false));
        }
    }
}
