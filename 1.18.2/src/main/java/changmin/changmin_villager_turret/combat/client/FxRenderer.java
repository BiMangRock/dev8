package changmin.changmin_villager_turret.combat.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.fx.FxEntity;
import changmin.changmin_villager_turret.feature.turret.golem.GolemSlam;
import changmin.changmin_villager_turret.storm.StormStrikes;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.Util;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * 전투 효과를 그립니다. 반투명한 면은 바로 그리지 않고 모아 두었다가 몹과 물이 모두 그려진 뒤에 그립니다.
 * 그러지 않으면 얼음 속에 갇힌 몹이 보이지 않습니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public class FxRenderer extends EntityRenderer<FxEntity> {

    private record Glass(BoxModel model, String take, float time, Matrix4f at, int light, @Nullable Pattern without) {}

    private static final Set<String> FAR = Set.of("great_whirl");
    private static final float COMBO_FADE_TICKS = 8.0F;
    private static final double FAR_DISTANCE = 24.0D;
    /** 강화+의 흔적이 이어받은 뒤 감추는 뼈 */
    private static final Map<String, Pattern> TAKEN = Map.of(
            "plasma_blackhole", Pattern.compile("^(soil|edge|core|seed|tilt|disk|rim)"),
            "heal_garden", Pattern.compile("^(stem|lotus|petal|heart)"),
            "thunder_strike", Pattern.compile("^crust"),
            "flame_pillar", Pattern.compile("^(ring|rim)"));

    private static final List<Glass> GLASS = new ArrayList<>();

    /** 지금까지 그린 면의 수와 걸린 시간. 부담을 잴 때 씁니다. */
    static long quads;
    static long nanos;

    public FxRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(FxEntity fx) {
        if (fx.model().startsWith(ComboRenderer.PREFIX)) return ComboRenderer.PAINT;
        return BoxModel.get(fx.model()).texture;
    }

    @Override
    protected int getBlockLightLevel(FxEntity fx, BlockPos pos) {
        return super.getBlockLightLevel(fx, pos.above());
    }

    @Override
    protected int getSkyLightLevel(FxEntity fx, BlockPos pos) {
        return super.getSkyLightLevel(fx, pos.above());
    }

    @Override
    public void render(FxEntity fx, float yaw, float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
        // 번개 마법사의 낙뢰와 철골렘의 구덩이는 StormScene이 그립니다
        if (fx.model().isEmpty() || fx.model().equals(GolemSlam.MODEL) || fx.model().startsWith(StormStrikes.PREFIX)) return;
        if (fx.model().startsWith(ComboRenderer.PREFIX)) {
            this.renderCombo(fx, partialTick, stack, buffers, light);
            return;
        }
        BoxModel model = BoxModel.get(fx.model());
        // 멀리서는 면이 적은 모델로 바꿉니다
        if (FAR.contains(fx.model()) && this.entityRenderDispatcher.distanceToSqr(fx) > FAR_DISTANCE * FAR_DISTANCE) model = BoxModel.get(fx.model() + "_far");
        model.hide(fx.isTakenOver(partialTick) ? TAKEN.get(fx.model()) : null);
        float ticks = fx.tickCount + partialTick;
        String take;
        float time;
        if (ticks >= fx.endAt() && model.takes.containsKey("end")) {
            take = "end";
            time = (ticks - fx.endAt()) / 20.0F;
        } else if (ticks >= fx.playTicks() && model.takes.containsKey("stay")) {
            take = "stay";
            time = (ticks - fx.playTicks()) / 20.0F;
        } else {
            take = "play";
            time = ticks / 20.0F;
        }
        stack.pushPose();
        stack.mulPose(Vector3f.YP.rotationDegrees(-fx.getYRot()));
        float size = fx.size() / 16.0F;
        stack.scale(size, size, size);
        draw(model, take, time, stack.last().pose(), buffers, light);
        stack.popPose();
    }

    private void renderCombo(FxEntity fx, float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
        long start = System.nanoTime();
        stack.pushPose();
        stack.mulPose(Vector3f.YP.rotationDegrees(-fx.getYRot()));
        // 끝까지 남아 있는 것(얼음, 나무, 모닥불)은 줄어들며 사라집니다
        float left = Mth.clamp((fx.endAt() - fx.tickCount - partialTick) / COMBO_FADE_TICKS, 0.0F, 1.0F);
        float size = fx.size() / 16.0F * left * (2.0F - left);
        if (size < 1.0E-4F) {
            stack.popPose();
            return;
        }
        stack.scale(size, size, size);
        ComboRenderer.render(fx.model().substring(ComboRenderer.PREFIX.length()), (fx.tickCount + partialTick) / 20.0F,
                ComboRenderer.isFar(this.entityRenderDispatcher.distanceToSqr(fx)), stack, buffers, light);
        stack.popPose();
        nanos += System.nanoTime() - start;
    }

    /** 다른 곳(터렛에 붙는 보호막 등)에서도 이 함수로 그립니다. */
    static void draw(BoxModel model, String take, float time, Matrix4f at, MultiBufferSource buffers, int light) {
        long start = System.nanoTime();
        model.pose(take, time);
        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(model.texture));
        emit(model, BoxModel.Layer.LIT, at, solid, light);
        emit(model, BoxModel.Layer.GLOW, at, solid, LightTexture.FULL_BRIGHT);
        if (model.hasClear) GLASS.add(new Glass(model, take, time, at.copy(), light, model.without));
        nanos += System.nanoTime() - start;
    }

    private static void emit(BoxModel model, BoxModel.Layer layer, Matrix4f at, VertexConsumer out, int light) {
        float[] world = affine(at);
        float[] m = new float[12];
        // 스스로 빛나는 면은 게임이 음영을 덧칠하지 않게 법선을 위쪽으로 넘깁니다
        float[] up = layer == BoxModel.Layer.GLOW ? unit(world[1], world[5], world[9]) : null;
        for (int i = 0; i < model.bones.size(); i++) {
            if (model.hidden[i]) continue;
            BoxModel.Bone bone = model.bones.get(i);
            float[] closed = bone.closed[layer.ordinal()];
            float[] open = bone.open[layer.ordinal()];
            if (closed == null || closed.length + open.length == 0) continue;
            multiply(world, model.matrices[i], m);
            faces(closed, m, up, out, light, true);
            faces(open, m, up, out, light, false);
        }
    }

    private static void faces(float[] faces, float[] m, @Nullable float[] up, VertexConsumer out, int light, boolean closed) {
        if (faces.length == 0) return;
        float flip = m[0] * (m[5] * m[10] - m[6] * m[9]) - m[1] * (m[4] * m[10] - m[6] * m[8]) + m[2] * (m[4] * m[9] - m[5] * m[8]) < 0 ? -1 : 1;
        float[] p = new float[12];
        for (int f = 0; f < faces.length; f += BoxModel.FACE_FLOATS) {
            for (int v = 0; v < 4; v++) {
                float x = faces[f + v * 5], y = faces[f + v * 5 + 1], z = faces[f + v * 5 + 2];
                p[v * 3] = m[0] * x + m[1] * y + m[2] * z + m[3];
                p[v * 3 + 1] = m[4] * x + m[5] * y + m[6] * z + m[7];
                p[v * 3 + 2] = m[8] * x + m[9] * y + m[10] * z + m[11];
            }
            float ax = p[3] - p[0], ay = p[4] - p[1], az = p[5] - p[2], bx = p[9] - p[0], by = p[10] - p[1], bz = p[11] - p[2];
            float nx = (az * by - ay * bz) * flip, ny = (ax * bz - az * bx) * flip, nz = (ay * bx - ax * by) * flip;
            // 카메라가 원점이므로, 등을 돌린 면은 보낼 필요가 없습니다
            if (closed && nx * p[0] + ny * p[1] + nz * p[2] >= 0.0F) continue;
            float[] n = up != null ? up : unit(nx, ny, nz);
            for (int v = 0; v < 4; v++) {
                out.vertex(p[v * 3], p[v * 3 + 1], p[v * 3 + 2], 1.0F, 1.0F, 1.0F, 1.0F,
                        faces[f + v * 5 + 3], faces[f + v * 5 + 4], OverlayTexture.NO_OVERLAY, light, n[0], n[1], n[2]);
            }
            quads++;
        }
    }

    private static float[] unit(float x, float y, float z) {
        float length = (float) Math.sqrt(x * x + y * y + z * z);
        return length < 1.0E-9F ? new float[]{0, 1, 0} : new float[]{x / length, y / length, z / length};
    }

    static float[] affine(Matrix4f matrix) {
        float[] m = new float[12];
        for (int column = 0; column < 4; column++) {
            Vector4f v = new Vector4f(column == 0 ? 1 : 0, column == 1 ? 1 : 0, column == 2 ? 1 : 0, column == 3 ? 1 : 0);
            v.transform(matrix);
            m[column] = v.x();
            m[4 + column] = v.y();
            m[8 + column] = v.z();
        }
        return m;
    }

    private static void multiply(float[] a, float[] b, float[] out) {
        for (int r = 0; r < 12; r += 4) {
            for (int c = 0; c < 4; c++) out[r + c] = a[r] * b[c] + a[r + 1] * b[4 + c] + a[r + 2] * b[8 + c];
            out[r + 3] += a[r + 3];
        }
    }

    // ───────────────────── 반투명 ─────────────────────

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        MultiBufferSource.BufferSource buffers = net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource();
        for (Glass glass : GLASS) {
            RenderType type = GlassType.of(glass.model.texture);
            VertexConsumer out = buffers.getBuffer(type);
            glass.model.hide(glass.without);
            glass.model.pose(glass.take, glass.time);
            emit(glass.model, BoxModel.Layer.CLEAR, glass.at, out, glass.light);
            buffers.endBatch(type);
        }
        GLASS.clear();
        ComboRenderer.drawGlass(buffers);
    }

    static RenderType glass(ResourceLocation texture) {
        return GlassType.of(texture);
    }

    /** 뒤에 있는 것을 가리지 않는 반투명 */
    private static final class GlassType extends RenderType {

        private static final Function<ResourceLocation, RenderType> TYPES = Util.memoize(texture -> create(
                "changmin_villager_turret_glass", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, true,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                        .setTextureState(new TextureStateShard(texture, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false)));

        private GlassType(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling,
                          boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }

        static RenderType of(ResourceLocation texture) {
            return TYPES.apply(texture);
        }
    }
}
