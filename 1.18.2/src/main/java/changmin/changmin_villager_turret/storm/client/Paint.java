package changmin.changmin_villager_turret.storm.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * 폭풍의 빛과 연기를 그리는 붓. 자리는 {@link #move}로 정한 곳에서 잰 거리(블록)입니다.
 * 빛은 화면 색에 더해지므로 투명도 대신 밝기로 옅어집니다. 가장자리가 잘리지 않습니다.
 */
final class Paint {

    /** 빛 그림의 칸: u0, v0, u1, v1 */
    static final float[] GLOW = cell(0, 0, 128, 128), BEAM = cell(128, 0, 64, 64), CORE = cell(192, 0, 64, 64), RING = cell(128, 64, 64, 64), STAR = cell(192, 64, 64, 64);
    static final float[] PUFF = {0, 0, 10 / 48F, 10 / 16F};

    private static final ResourceLocation LIGHT = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/storm/light.png");
    private static final ResourceLocation SMOKE = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/storm/puff.png");

    private final BufferBuilder out = Tesselator.getInstance().getBuilder();
    private final PoseStack.Pose at;
    final Vec3 eye;
    private final Vec3 look, up, right;
    private double ox, oy, oz;

    Paint(PoseStack stack, Vec3 eye, float pitch, float yaw) {
        this.at = stack.last();
        this.eye = eye;
        this.look = Vec3.directionFromRotation(pitch, yaw);
        this.up = Vec3.directionFromRotation(pitch - 90.0F, yaw);
        this.right = this.look.cross(this.up);
    }

    private static float[] cell(int x, int y, int w, int h) {
        return new float[]{(x + 1) / 256.0F, (y + 1) / 128.0F, (x + w - 1) / 256.0F, (y + h - 1) / 128.0F};
    }

    static float red(int color) { return (color >> 16 & 255) / 255.0F; }
    static float green(int color) { return (color >> 8 & 255) / 255.0F; }
    static float blue(int color) { return (color & 255) / 255.0F; }

    void move(double x, double y, double z) {
        this.ox = x - this.eye.x;
        this.oy = y - this.eye.y;
        this.oz = z - this.eye.z;
    }

    // ───────────────────── 붓 바꾸기 ─────────────────────

    /** 화면 전체를 어둡게. 색을 곱하므로 1이면 그대로입니다. */
    void dim(float r, float g, float b) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.DST_COLOR, GlStateManager.DestFactor.ZERO);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        this.out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int[] c : new int[][]{{-1, 1}, {1, 1}, {1, -1}, {-1, -1}}) {
            Vec3 p = this.look.scale(0.3D).add(this.right.scale(c[0] * 2.0D)).add(this.up.scale(c[1] * 2.0D));
            this.out.vertex(this.at.pose(), (float) p.x, (float) p.y, (float) p.z).color(r, g, b, 1.0F).endVertex();
        }
        Tesselator.getInstance().end();
        this.reset();
    }

    /** 구름의 네모. 앞뒤가 가려집니다. */
    void beginSolid() {
        this.begin(SMOKE);
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
    }

    void beginSmoke() {
        this.begin(SMOKE);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
    }

    void beginLight() {
        this.begin(LIGHT);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
    }

    private void begin(ResourceLocation texture) {
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.enableDepthTest();
        this.out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
    }

    void end() {
        Tesselator.getInstance().end();
        this.reset();
    }

    private void reset() {
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    // ───────────────────── 그리기 ─────────────────────

    void vertex(double x, double y, double z, float r, float g, float b, float a, float u, float v) {
        this.out.vertex(this.at.pose(), (float) (x + this.ox), (float) (y + this.oy), (float) (z + this.oz)).color(r, g, b, a).uv(u, v).endVertex();
    }

    private static float cap(double v) {
        return (float) Math.min(1.0D, v);
    }

    /** 카메라를 보는 빛 덩어리. 땅에 파묻히지 않게 크기의 pull배만큼 카메라 쪽으로 당깁니다. */
    void light(float[] cell, double x, double y, double z, double size, int color, double bright, double turn, double pull) {
        if (bright <= 0.004D || size <= 0.0D) return;
        bright = Math.min(1.0D, bright);
        this.board(cell, x - this.look.x * pull * size, y - this.look.y * pull * size, z - this.look.z * pull * size, size, turn,
                cap(red(color) * bright), cap(green(color) * bright), cap(blue(color) * bright), 1.0F);
    }

    void light(float[] cell, double x, double y, double z, double size, int color, double bright) {
        this.light(cell, x, y, z, size, color, bright, 0.0D, 0.3D);
    }

    /** 흙먼지와 연기 */
    void smoke(double x, double y, double z, double size, int color, double lum, double alpha, double turn) {
        if (alpha < 0.1D || size <= 0.0D) return;
        this.board(PUFF, x, y, z, size, turn, (float) (red(color) * lum), (float) (green(color) * lum), (float) (blue(color) * lum), cap(alpha));
    }

    private void board(float[] c, double x, double y, double z, double size, double turn, float r, float g, float b, float a) {
        double cos = Math.cos(turn) * size / 2.0D, sin = Math.sin(turn) * size / 2.0D;
        double ax = this.right.x * cos + this.up.x * sin, ay = this.right.y * cos + this.up.y * sin, az = this.right.z * cos + this.up.z * sin;
        double bx = this.up.x * cos - this.right.x * sin, by = this.up.y * cos - this.right.y * sin, bz = this.up.z * cos - this.right.z * sin;
        this.vertex(x - ax + bx, y - ay + by, z - az + bz, r, g, b, a, c[0], c[1]);
        this.vertex(x + ax + bx, y + ay + by, z + az + bz, r, g, b, a, c[2], c[1]);
        this.vertex(x + ax - bx, y + ay - by, z + az - bz, r, g, b, a, c[2], c[3]);
        this.vertex(x - ax - bx, y - ay - by, z - az - bz, r, g, b, a, c[0], c[3]);
    }

    /** 땅에 누운 빛 */
    void flat(float[] c, double x, double y, double z, double radius, int color, double bright) {
        if (bright <= 0.004D) return;
        bright = Math.min(1.0D, bright);
        float r = cap(red(color) * bright), g = cap(green(color) * bright), b = cap(blue(color) * bright);
        this.vertex(x - radius, y, z - radius, r, g, b, 1.0F, c[0], c[1]);
        this.vertex(x + radius, y, z - radius, r, g, b, 1.0F, c[2], c[1]);
        this.vertex(x + radius, y, z + radius, r, g, b, 1.0F, c[2], c[3]);
        this.vertex(x - radius, y, z + radius, r, g, b, 1.0F, c[0], c[3]);
    }

    /** 이음새 없는 빛 띠. 점은 x, y, z, 굵기 비율 */
    void beam(float[] c, List<double[]> points, double width, int color, double bright) {
        int n = points.size();
        if (bright <= 0.004D || width <= 0.0D || n < 2) return;
        bright = Math.min(1.0D, bright);
        float r = cap(red(color) * bright), g = cap(green(color) * bright), b = cap(blue(color) * bright), u = (c[0] + c[2]) / 2.0F;
        double px = 0, py = 0, pz = 0;
        for (int i = 0; i < n; i++) {
            double[] from = points.get(Math.max(0, i - 1)), to = points.get(Math.min(n - 1, i + 1)), p = points.get(i);
            double dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2], vx = p[0] + this.ox, vy = p[1] + this.oy, vz = p[2] + this.oz;
            double x = dy * vz - dz * vy, y = dz * vx - dx * vz, z = dx * vy - dy * vx;
            double s = width * p[3] / 2.0D / Math.max(1.0E-6D, Math.sqrt(x * x + y * y + z * z));
            x *= s;
            y *= s;
            z *= s;
            if (i > 0) {
                double[] q = points.get(i - 1);
                this.vertex(q[0] + px, q[1] + py, q[2] + pz, r, g, b, 1.0F, u, c[1]);
                this.vertex(p[0] + x, p[1] + y, p[2] + z, r, g, b, 1.0F, u, c[1]);
                this.vertex(p[0] - x, p[1] - y, p[2] - z, r, g, b, 1.0F, u, c[3]);
                this.vertex(q[0] - px, q[1] - py, q[2] - pz, r, g, b, 1.0F, u, c[3]);
            }
            px = x;
            py = y;
            pz = z;
        }
    }
}
