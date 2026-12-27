package changmin.changmin_villager_turret.moth.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 나방 마녀의 빛 그림. 좌표는 16칸 = 1블록이고 원점은 효과의 한가운데입니다.
 * 반투명한 면은 모아 두었다가 몹과 물이 모두 그려진 뒤에, 정해진 그림 차례대로 한 번에 그립니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
final class MothLight {

    /** 그리는 차례대로. _ADD는 뒤의 색에 더해지는 빛입니다. */
    enum Sheet {
        DIAL("moon_dial", false), PUFF("dust_puff", false), WAVE("dust_wave", false), HALO("moon_halo", true),
        HIND("moon_wing_hind", false), HIND_ADD("moon_wing_hind", true), FORE("moon_wing_fore", false), FORE_ADD("moon_wing_fore", true),
        BEAM("moon_beam", true), RING("moon_ring", true), DOT("moon_dot", true),
        MOTE("dust_mote", false), MOTE_ADD("dust_mote", true), ZED("dust_z", false);

        final RenderType type;

        Sheet(String name, boolean add) {
            this.type = Type.of(new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/moth/" + name + ".png"), add);
        }
    }

    interface Painter {
        void paint(MothLight light);
    }

    static final float[] GOLD = {1.0F, 0.91F, 0.63F};
    static final float[] LILAC = {0.78F, 0.61F, 1.0F};
    static final float[] WHITE = {1.0F, 1.0F, 1.0F};
    static final float[] ALL = {0.0F, 0.0F, 1.0F, 1.0F};

    private record Scene(Matrix4f at, double[] eye, Painter painter) {}

    private static final List<Scene> SCENES = new ArrayList<>();

    /** 보는 눈의 자리(효과의 좌표로) */
    final double[] eye;
    private final Matrix4f at;
    private final Map<Sheet, List<float[]>> quads = new EnumMap<>(Sheet.class);

    private MothLight(Scene scene) {
        this.at = scene.at;
        this.eye = scene.eye;
    }

    /**
     * 이번 화면에 그릴 빛을 맡깁니다.
     *
     * @param pose  효과의 자리(블록 단위)까지 옮겨 둔 것
     * @param where 효과가 있는 월드의 자리
     * @param turn  세로축으로 돌릴 각도(도)
     */
    static void add(PoseStack pose, Vec3 where, float turn, float size, Painter painter) {
        float scale = size / 16.0F;
        pose.pushPose();
        pose.mulPose(Vector3f.YP.rotationDegrees(turn));
        pose.scale(scale, scale, scale);
        Vec3 look = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(where).scale(1.0D / scale);
        double angle = Math.toRadians(turn), c = Math.cos(angle), s = Math.sin(angle);
        SCENES.add(new Scene(pose.last().pose().copy(), new double[]{look.x * c - look.z * s, look.y, look.x * s + look.z * c}, painter));
        pose.popPose();
    }

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || SCENES.isEmpty()) return;
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        for (Scene scene : SCENES) {
            MothLight light = new MothLight(scene);
            scene.painter.paint(light);
            light.flush(buffers);
        }
        SCENES.clear();
    }

    private void flush(MultiBufferSource.BufferSource buffers) {
        this.quads.forEach((sheet, list) -> {
            VertexConsumer out = buffers.getBuffer(sheet.type);
            for (float[] q : list) {
                for (int v = 0; v < 4; v++) {
                    out.vertex(this.at, q[v * 3], q[v * 3 + 1], q[v * 3 + 2]).color(q[16], q[17], q[18], q[19 + v])
                            .uv(q[v == 1 || v == 2 ? 14 : 12], q[v > 1 ? 15 : 13]).overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(LightTexture.FULL_BRIGHT).normal(0.0F, 1.0F, 0.0F).endVertex();
                }
            }
            buffers.endBatch(sheet.type);
        });
    }

    // ── 그림 조각 ──

    /** 네 점은 왼쪽 위, 오른쪽 위, 오른쪽 아래, 왼쪽 아래. top은 위 두 점, bottom은 아래 두 점의 진하기 */
    void quad(Sheet sheet, double[][] p, float[] uv, float[] color, double top, double bottom) {
        if (top < 0.01D && bottom < 0.01D) return;
        float[] q = new float[23];
        for (int v = 0; v < 4; v++) for (int n = 0; n < 3; n++) q[v * 3 + n] = (float) p[v][n];
        System.arraycopy(uv, 0, q, 12, 4);
        System.arraycopy(color, 0, q, 16, 3);
        q[19] = q[20] = clamp(top);
        q[21] = q[22] = clamp(bottom);
        this.quads.computeIfAbsent(sheet, key -> new ArrayList<>()).add(q);
    }

    void quad(Sheet sheet, double[][] p, float[] uv, float[] color, double alpha) {
        quad(sheet, p, uv, color, alpha, alpha);
    }

    /** 바닥에 눕힌 그림 */
    void flat(Sheet sheet, double size, double x, double y, double z, double turn, float[] uv, float[] color, double alpha) {
        double c = Math.cos(turn) * size / 2.0D, s = Math.sin(turn) * size / 2.0D;
        quad(sheet, new double[][]{{x - c + s, y, z - s - c}, {x + c + s, y, z + s - c}, {x + c - s, y, z + s + c}, {x - c - s, y, z - s + c}}, uv, color, alpha);
    }

    /** 늘 보는 쪽을 향하는 그림. back만큼 뒤로 물려 그립니다. */
    void board(Sheet sheet, double px, double py, double pz, double size, double turn, float[] color, double alpha, double back) {
        board(sheet, px, py, pz, size, turn, ALL, color, alpha, back);
    }

    void board(Sheet sheet, double px, double py, double pz, double size, double turn, float[] uv, float[] color, double alpha, double back) {
        if (alpha < 0.01D) return;
        double x = this.eye[0] - px, y = this.eye[1] - py, z = this.eye[2] - pz;
        double h = Math.max(1.0E-4D, Math.hypot(x, z)), l = Math.max(1.0E-4D, Math.hypot(h, y));
        double[] right = {z / h, 0.0D, -x / h}, up = {-x * y / h / l, h / l, -z * y / h / l}, front = {x / l, y / l, z / l}, at = {px, py, pz};
        double c = Math.cos(turn), s = Math.sin(turn), w = size / 2.0D;
        double[][] p = new double[4][3];
        for (int v = 0; v < 4; v++) {
            int i = v == 0 || v == 3 ? -1 : 1, j = v < 2 ? 1 : -1;
            double a = (i * c - j * s) * w, b = (i * s + j * c) * w;
            for (int n = 0; n < 3; n++) p[v][n] = at[n] + right[n] * a + up[n] * b - front[n] * back;
        }
        quad(sheet, p, uv, color, alpha);
    }

    /** 위아래로 선 빛기둥. scroll은 빛줄기가 흐른 정도 */
    void tube(double low, double high, double lowRadius, double highRadius, double turn, double scroll, double wrap, float[] color, double lowAlpha, double highAlpha) {
        tube(low, high, lowRadius, highRadius, turn, scroll, wrap, color, lowAlpha, highAlpha, 10);
    }

    void tube(double low, double high, double lowRadius, double highRadius, double turn, double scroll, double wrap, float[] color, double lowAlpha, double highAlpha, int sides) {
        double tall = (high - low) / 90.0D;
        for (int i = 0; i < sides; i++) {
            double a = turn + i * Math.PI * 2.0D / sides, b = turn + (i + 1) * Math.PI * 2.0D / sides, u = i * wrap / sides;
            quad(Sheet.BEAM, new double[][]{{Math.cos(a) * highRadius, high, Math.sin(a) * highRadius}, {Math.cos(b) * highRadius, high, Math.sin(b) * highRadius},
                            {Math.cos(b) * lowRadius, low, Math.sin(b) * lowRadius}, {Math.cos(a) * lowRadius, low, Math.sin(a) * lowRadius}},
                    new float[]{(float) u, (float) scroll, (float) (u + wrap / sides), (float) (scroll + tall)}, color, highAlpha, lowAlpha);
        }
    }

    /** 두 점을 잇는 빛줄기 */
    void string(double[] from, double[] to, double width, float[] color, double alpha) {
        double[] d = new double[3], v = new double[3];
        for (int n = 0; n < 3; n++) {
            d[n] = to[n] - from[n];
            v[n] = this.eye[n] - (from[n] + to[n]) / 2.0D;
        }
        double[] s = {d[1] * v[2] - d[2] * v[1], d[2] * v[0] - d[0] * v[2], d[0] * v[1] - d[1] * v[0]};
        double l = Math.max(1.0E-4D, Math.sqrt(s[0] * s[0] + s[1] * s[1] + s[2] * s[2])) / width * 2.0D;
        double[][] p = new double[4][3];
        for (int n = 0; n < 3; n++) {
            p[0][n] = to[n] - s[n] / l;
            p[1][n] = to[n] + s[n] / l;
            p[2][n] = from[n] + s[n] / l;
            p[3][n] = from[n] - s[n] / l;
        }
        quad(Sheet.DOT, p, new float[]{0.4F, 0.4F, 0.6F, 0.6F}, color, alpha);
    }

    // ── 식 ──

    static float clamp(double x) { return (float) Math.min(1.0D, Math.max(0.0D, x)); }
    static double ease(double k) { k = clamp(k); return k * k * (3.0D - 2.0D * k); }
    static double out(double k) { k = 1.0D - clamp(k); return 1.0D - k * k * k; }
    static double mix(double a, double b, double k) { return a + (b - a) * k; }
    /** 번호마다 정해진 0~1의 값 */
    static double hash(double n) { double v = Math.sin(n * 12.9898D) * 43758.5453D; return v - Math.floor(v); }

    private static final class Type extends RenderType {

        private Type(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }

        static RenderType of(ResourceLocation texture, boolean add) {
            return create("changmin_villager_turret_moth_light", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 4096, false, false,
                    CompositeState.builder()
                            .setShaderState(RENDERTYPE_EYES_SHADER)
                            .setTextureState(new TextureStateShard(texture, false, false))
                            .setTransparencyState(add ? LIGHTNING_TRANSPARENCY : TRANSLUCENT_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                            .setWriteMaskState(COLOR_WRITE)
                            .createCompositeState(false));
        }
    }
}
