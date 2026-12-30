package changmin.changmin_villager_turret.swallow.client;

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
 * 밤제비의 빛 그림. 구름학도 함께 씁니다. 좌표는 16칸 = 1블록이고 원점은 효과의 한가운데입니다.
 * 반투명한 면은 모아 두었다가 몹과 물이 모두 그려진 뒤에, 정해진 그림 차례대로 한 번에 그립니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class SwallowInk {

    /** 그리는 차례대로 */
    public enum Sheet {
        ZONE("zone"), WAVE("wave"), RING_SKY("ring_sky"), RING_RUST("ring_rust"), DOT("dot"), SLIT_SKY("slit_sky"), SLIT_RUST("slit_rust"),
        BIRD_SKY_OPEN("bird_sky_open"), BIRD_SKY_FOLD("bird_sky_fold"), BIRD_RUST_OPEN("bird_rust_open"), BIRD_RUST_FOLD("bird_rust_fold"), RESET("reset");

        final RenderType type;

        Sheet(String name) {
            this.type = Type.of("swallow/" + name, false);
        }
    }

    /** 지나간 자리에 남는 잔상 */
    static final RenderType GHOST = ghost("swallow/ghost");

    public interface Painter {
        void paint(SwallowInk light);
    }

    public static final float[] SKY = {0.55F, 0.85F, 1.0F};
    static final float[] RUST = {0.95F, 0.42F, 0.16F};
    public static final float[] CREAM = {1.0F, 0.9F, 0.72F};
    public static final float[] WHITE = {1.0F, 1.0F, 1.0F};
    public static final float[] ALL = {0.0F, 0.0F, 1.0F, 1.0F};

    /** 꼭짓점 하나: x y z u v r g b a */
    private static final int CORNER = 9;
    private static final int STRIDE = CORNER * 4;

    private record Scene(Matrix4f at, double[] eye, Painter painter) {}

    private static final List<Scene> SCENES = new ArrayList<>();

    /** 보는 눈의 자리(효과의 좌표로) */
    final double[] eye;
    private final Matrix4f at;
    private final Map<Sheet, List<float[]>> quads = new EnumMap<>(Sheet.class);

    private SwallowInk(Scene scene) {
        this.at = scene.at;
        this.eye = scene.eye;
    }

    /** textures/entity 아래의 그림으로 잔상을 그리는 방식. 한 번만 만들어 두고 씁니다. */
    public static RenderType ghost(String texture) {
        return Type.of(texture, true);
    }

    /**
     * 이번 화면에 그릴 빛을 맡깁니다.
     *
     * @param pose  효과의 자리(블록 단위)까지 옮겨 둔 것
     * @param where 효과가 있는 월드의 자리
     * @param turn  세로축으로 돌릴 각도(도)
     */
    public static void add(PoseStack pose, Vec3 where, float turn, float size, Painter painter) {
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
            SwallowInk light = new SwallowInk(scene);
            scene.painter.paint(light);
            light.flush(buffers);
        }
        SCENES.clear();
    }

    private void flush(MultiBufferSource.BufferSource buffers) {
        this.quads.forEach((sheet, list) -> {
            VertexConsumer out = buffers.getBuffer(sheet.type);
            for (float[] q : list) {
                for (int i = 0; i < STRIDE; i += CORNER) {
                    out.vertex(this.at, q[i], q[i + 1], q[i + 2]).color(q[i + 5], q[i + 6], q[i + 7], q[i + 8])
                            .uv(q[i + 3], q[i + 4]).overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(LightTexture.FULL_BRIGHT).normal(0.0F, 1.0F, 0.0F).endVertex();
                }
            }
            buffers.endBatch(sheet.type);
        });
    }

    // ── 그림 조각 ──

    /** 네 점은 왼쪽 위, 오른쪽 위, 오른쪽 아래, 왼쪽 아래 */
    void quad(Sheet sheet, double[][] p, float[] uv, float[] color, double alpha) {
        if (alpha < 0.01D) return;
        float[] q = new float[STRIDE];
        for (int v = 0; v < 4; v++) put(q, v, p[v], uv[v == 1 || v == 2 ? 2 : 0], uv[v > 1 ? 3 : 1], color, alpha);
        this.quads.computeIfAbsent(sheet, key -> new ArrayList<>()).add(q);
    }

    private static void put(float[] q, int vertex, double[] at, float u, float v, float[] color, double alpha) {
        int i = vertex * CORNER;
        for (int n = 0; n < 3; n++) {
            q[i + n] = (float) at[n];
            q[i + 5 + n] = color[n];
        }
        q[i + 3] = u;
        q[i + 4] = v;
        q[i + 8] = clamp(alpha);
    }

    /** 바닥에 눕힌 그림 */
    void flat(Sheet sheet, double size, double x, double y, double z, double turn, float[] uv, float[] color, double alpha) {
        double c = Math.cos(turn) * size / 2.0D, s = Math.sin(turn) * size / 2.0D;
        quad(sheet, new double[][]{{x - c + s, y, z - s - c}, {x + c + s, y, z + s - c}, {x + c - s, y, z + s + c}, {x - c - s, y, z - s + c}}, uv, color, alpha);
    }

    /** 늘 보는 쪽을 향하는 그림. back만큼 뒤로 물려 그립니다. */
    public void board(Sheet sheet, double px, double py, double pz, double wide, double tall, double turn, double alpha, double back) {
        double x = this.eye[0] - px, y = this.eye[1] - py, z = this.eye[2] - pz;
        double h = Math.max(1.0E-4D, Math.hypot(x, z)), l = Math.max(1.0E-4D, Math.hypot(h, y));
        double[] right = {z / h, 0.0D, -x / h}, up = {-x * y / h / l, h / l, -z * y / h / l}, front = {x / l, y / l, z / l}, at = {px, py, pz};
        double c = Math.cos(turn), s = Math.sin(turn);
        double[][] p = new double[4][3];
        for (int v = 0; v < 4; v++) {
            double i = (v == 0 || v == 3 ? -wide : wide) / 2.0D, j = (v < 2 ? tall : -tall) / 2.0D;
            double a = i * c - j * s, b = i * s + j * c;
            for (int n = 0; n < 3; n++) p[v][n] = at[n] + right[n] * a + up[n] * b - front[n] * back;
        }
        quad(sheet, p, ALL, WHITE, alpha);
    }

    /** 날이 지나간 자리를 잇는 띠 한 토막. 안쪽 두 점과 바깥쪽 두 점, 앞뒤의 진하기 */
    void ribbon(double[] innerA, double[] outerA, double[] outerB, double[] innerB, float[] inner, float[] outer, double alphaA, double alphaB) {
        if (alphaA < 0.01D && alphaB < 0.01D) return;
        double[][] p = {innerA, outerA, outerB, innerB};
        double[] alpha = {alphaA * 0.25D, alphaA * 0.95D, alphaB * 0.95D, alphaB * 0.25D};
        float[][] color = {inner, outer, outer, inner};
        float[] q = new float[STRIDE];
        for (int v = 0; v < 4; v++) put(q, v, p[v], v == 1 || v == 2 ? 1.0F : 0.0F, v > 1 ? 1.0F : 0.0F, color[v], alpha[v]);
        this.quads.computeIfAbsent(Sheet.DOT, key -> new ArrayList<>()).add(q);
    }

    // ── 식 ──

    public static float clamp(double x) { return (float) Math.min(1.0D, Math.max(0.0D, x)); }
    public static double ease(double k) { k = clamp(k); return k * k * (3.0D - 2.0D * k); }
    public static double out(double k) { k = 1.0D - clamp(k); return 1.0D - k * k * k; }

    private static final class Type extends RenderType {

        private Type(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }

        static RenderType of(String name, boolean solid) {
            ResourceLocation texture = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/" + name + ".png");
            // 잔상은 깊이도 적어, 겹친 팔다리가 비쳐 보이지 않고 한 겹으로 보입니다
            return create("changmin_villager_turret_swallow_ink", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, solid ? 65536 : 4096, false, false,
                    CompositeState.builder()
                            .setShaderState(RENDERTYPE_EYES_SHADER)
                            .setTextureState(new TextureStateShard(texture, false, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setLayeringState(solid ? NO_LAYERING : VIEW_OFFSET_Z_LAYERING)
                            .setWriteMaskState(solid ? COLOR_DEPTH_WRITE : COLOR_WRITE)
                            .createCompositeState(false));
        }
    }
}
