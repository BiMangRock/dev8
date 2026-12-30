package changmin.changmin_villager_turret.trail.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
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

/** 투사체의 꼬리와 터짐을 그리는 붓. 자리는 모두 월드 좌표입니다. */
final class Brush {

    /** 그림의 칸: x, y, 폭, 높이(점) */
    static final int[] WHITE = {4, 4, 8, 8}, SOFT = {20, 0, 8, 16}, STAR = {32, 0, 9, 9}, DROP = {48, 0, 8, 8}, PUFF = {0, 16, 10, 9}, FOAM = {16, 16, 8, 8}, FLAKE = {32, 16, 5, 5};

    private static final ResourceLocation TEXTURE = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/trail/trail.png");
    private static final float SIZE = 64.0F;
    private static final int[][] SIDES = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};

    private final BufferBuilder out = Tesselator.getInstance().getBuilder();
    private final PoseStack.Pose at;
    final Vec3 eye, look, up, right;
    private final double[] corners = new double[24];

    Brush(PoseStack stack, Vec3 eye, float pitch, float yaw) {
        this.at = stack.last();
        this.eye = eye;
        this.look = Vec3.directionFromRotation(pitch, yaw);
        this.up = Vec3.directionFromRotation(pitch - 90.0F, yaw);
        this.right = this.look.cross(this.up);
    }

    /** solid면 서로 가려지는 불투명한 것, 아니면 비치는 것 */
    void begin(boolean solid) {
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShaderTexture(0, TEXTURE);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.depthMask(solid);
        if (solid) RenderSystem.disableBlend();
        else {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        }
        this.out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
    }

    void end() {
        Tesselator.getInstance().end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private void vertex(double x, double y, double z, int color, double lum, double alpha, float u, float v) {
        this.out.vertex(this.at.pose(), (float) (x - this.eye.x), (float) (y - this.eye.y), (float) (z - this.eye.z))
                .color((float) Math.min(1.0D, (color >> 16 & 255) / 255.0D * lum), (float) Math.min(1.0D, (color >> 8 & 255) / 255.0D * lum), (float) Math.min(1.0D, (color & 255) / 255.0D * lum), (float) Math.min(1.0D, alpha))
                .uv(u / SIZE, v / SIZE).endVertex();
    }

    /** 카메라를 보는 그림. pull만큼 카메라 쪽으로 당겨 몸에 파묻히지 않게 합니다. */
    void sprite(int[] art, Vec3 p, double size, int color, double lum, double alpha, double turn, double pull) {
        if (size <= 0.005D || alpha < 0.1D) return;
        double cos = Math.cos(turn) * size / 2.0D, sin = Math.sin(turn) * size / 2.0D;
        Vec3 a = this.right.scale(cos).add(this.up.scale(sin)), b = this.up.scale(cos).subtract(this.right.scale(sin)), o = p.subtract(this.look.scale(pull));
        float u0 = art[0] + 0.02F, v0 = art[1] + 0.02F, u1 = art[0] + art[2] - 0.02F, v1 = art[1] + art[3] - 0.02F;
        this.vertex(o.x - a.x + b.x, o.y - a.y + b.y, o.z - a.z + b.z, color, lum, alpha, u0, v0);
        this.vertex(o.x + a.x + b.x, o.y + a.y + b.y, o.z + a.z + b.z, color, lum, alpha, u1, v0);
        this.vertex(o.x + a.x - b.x, o.y + a.y - b.y, o.z + a.z - b.z, color, lum, alpha, u1, v1);
        this.vertex(o.x - a.x - b.x, o.y - a.y - b.y, o.z - a.z - b.z, color, lum, alpha, u0, v1);
    }

    /** 점마다의 굵기, 투명도, 색 */
    record Knot(Vec3 at, double width, double alpha, int color) {}

    void ribbon(int[] art, List<Knot> knots) {
        Vec3 before = null;
        float u = art[0] + art[2] / 2.0F, v0 = art[1] + 0.02F, v1 = art[1] + art[3] - 0.02F;
        for (int i = 0; i < knots.size(); i++) {
            Knot k = knots.get(i);
            Vec3 along = knots.get(Math.min(knots.size() - 1, i + 1)).at.subtract(knots.get(Math.max(0, i - 1)).at);
            Vec3 side = along.cross(k.at.subtract(this.eye)).normalize().scale(k.width / 2.0D);
            if (i > 0) {
                Knot j = knots.get(i - 1);
                this.vertex(j.at.x + before.x, j.at.y + before.y, j.at.z + before.z, j.color, 1.0D, j.alpha, u, v0);
                this.vertex(k.at.x + side.x, k.at.y + side.y, k.at.z + side.z, k.color, 1.0D, k.alpha, u, v0);
                this.vertex(k.at.x - side.x, k.at.y - side.y, k.at.z - side.z, k.color, 1.0D, k.alpha, u, v1);
                this.vertex(j.at.x - before.x, j.at.y - before.y, j.at.z - before.z, j.color, 1.0D, j.alpha, u, v1);
            }
            before = side;
        }
    }

    /** 바닥에 누운 고리 */
    void ring(Vec3 p, double radius, double width, int color, double lum, double alpha) {
        if (alpha < 0.1D) return;
        double inner = Math.max(0.0D, radius - width);
        float u = WHITE[0] + 4.0F, v = WHITE[1] + 4.0F;
        for (int i = 0; i < 24; i++) {
            double a = i / 24.0D * Math.PI * 2.0D, b = (i + 1) / 24.0D * Math.PI * 2.0D;
            this.vertex(p.x + Math.cos(a) * radius, p.y, p.z + Math.sin(a) * radius, color, lum, alpha, u, v);
            this.vertex(p.x + Math.cos(b) * radius, p.y, p.z + Math.sin(b) * radius, color, lum, alpha, u, v);
            this.vertex(p.x + Math.cos(b) * inner, p.y, p.z + Math.sin(b) * inner, color, lum, alpha, u, v);
            this.vertex(p.x + Math.cos(a) * inner, p.y, p.z + Math.sin(a) * inner, color, lum, alpha, u, v);
        }
    }

    /** 세 축이 a b c인 상자. 축의 길이가 그 방향 폭의 절반입니다. 등을 돌린 면은 그리지 않습니다. */
    void box(Vec3 p, Vec3 a, Vec3 b, Vec3 c, int color, double lum, double alpha) {
        double[] q = this.corners;
        for (int i = 0; i < 8; i++) {
            int x = (i & 1) == 0 ? -1 : 1, y = (i & 2) == 0 ? -1 : 1, z = (i & 4) == 0 ? -1 : 1;
            q[i * 3] = p.x + a.x * x + b.x * y + c.x * z;
            q[i * 3 + 1] = p.y + a.y * x + b.y * y + c.y * z;
            q[i * 3 + 2] = p.z + a.z * x + b.z * y + c.z * z;
        }
        float u = WHITE[0] + 4.0F, v = WHITE[1] + 4.0F;
        for (int n = 0; n < 6; n++) {
            Vec3 out = n == 0 ? c.reverse() : n == 1 ? c : n == 2 ? b.reverse() : n == 3 ? b : n == 4 ? a.reverse() : a;
            if (out.dot(p.add(out).subtract(this.eye)) >= 0.0D) continue;
            Vec3 way = out.normalize();
            double shade = lum * (way.y >= 0.0D ? 0.78D + 0.22D * way.y : 0.78D + 0.26D * way.y) * (1.0D - 0.12D * Math.abs(way.x));
            for (int i : SIDES[n]) this.vertex(q[i * 3], q[i * 3 + 1], q[i * 3 + 2], color, shade, alpha, u, v);
        }
    }

    /** 제멋대로 구르는 정육면체 조각 */
    void chip(Vec3 p, double size, double turn, double tilt, int color, double lum) {
        if (size <= 0.01D) return;
        double h = size / 2.0D, ct = Math.cos(turn) * h, st = Math.sin(turn) * h, cp = Math.cos(tilt), sp = Math.sin(tilt);
        this.box(p, new Vec3(ct, 0.0D, st), new Vec3(-st * sp, cp * h, ct * sp), new Vec3(-st * cp, -sp * h, ct * cp), color, lum, 1.0D);
    }
}
