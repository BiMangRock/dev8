package changmin.changmin_villager_turret.rewards.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.GlowRenderType;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import org.slf4j.Logger;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoCube;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.geo.render.built.GeoQuad;
import software.bernie.geckolib3.geo.render.built.GeoVertex;
import software.bernie.geckolib3.resource.GeckoLibCache;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 보상 도안 하나(geo, animation, 그림)를 그리기 좋게 풀어 둔 것.
 * 블록, 손에 든 아이템, 상자 위에 뜬 선물, 떨어지는 금화가 모두 이것으로 그려집니다.
 */
public final class PropModel {

    /** 도안 32칸 = 1블록 */
    static final float SCALE = 0.5F;
    /** 다른 묶음에서 32칸 도안을 그릴 때 */
    public static final float BLOCK = SCALE;
    /** 조각상, 미니 동상, 왕좌처럼 두 배 더 촘촘하게 그린 도안 (64칸 = 1블록) */
    static final float FINE_SCALE = 0.25F;

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<String, Optional<PropModel>> CACHE = new HashMap<>();
    /** 면 하나: 꼭짓점 넷(x y z u v)과 법선 */
    private static final int STRIDE = 23;
    private static final float HIDDEN = 0.01F;

    private record Bone(String name, float px, float py, float pz, float rx, float ry, float rz,
                        float[] quads, boolean[] glows, boolean[] shines, List<Bone> children) {}

    private record Track(float[] times, float[][] values) {
        void at(float time, float[] out) {
            int last = this.times.length - 1;
            int next = 0;
            while (next <= last && this.times[next] <= time) next++;
            float[] a = this.values[Math.max(0, next - 1)];
            float[] b = this.values[Math.min(last, next)];
            float span = next == 0 || next > last ? 0.0F : this.times[next] - this.times[next - 1];
            float t = span <= 0.0F ? 0.0F : (time - this.times[next - 1]) / span;
            for (int i = 0; i < 3; i++) out[i] = Mth.lerp(t, a[i], b[i]);
        }
    }

    private record Motion(@Nullable Track position, @Nullable Track rotation, @Nullable Track scale) {}

    private record Clip(float length, Map<String, Motion> bones) {}

    private record Posed(Bone bone, PoseStack.Pose pose) {}

    private final ResourceLocation texture;
    @Nullable
    private final ResourceLocation glow;
    @Nullable
    private final ResourceLocation shine;
    private final List<Bone> roots = new ArrayList<>();
    private final Map<String, Clip> clips = new HashMap<>();
    private final float[] min = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
    private final float[] max = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};

    // ───────────────────── 불러오기 ─────────────────────

    /** 이름이 같은 도안. 없으면 null */
    @Nullable
    public static PropModel get(String name) {
        return CACHE.computeIfAbsent(name, PropModel::load).orElse(null);
    }

    static void clearCache() {
        CACHE.clear();
    }

    private static Optional<PropModel> load(String name) {
        GeoModel geo = GeckoLibCache.getInstance().getGeoModels().get(id("geo/" + name + ".geo.json"));
        if (geo == null) return Optional.empty();
        try {
            return Optional.of(new PropModel(name, geo, Minecraft.getInstance().getResourceManager()));
        } catch (IOException | RuntimeException e) {
            LOGGER.error("보상 도안 {} 을(를) 불러오지 못했습니다", name, e);
            return Optional.empty();
        }
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(changmin_villager_turret.MODID, path);
    }

    private PropModel(String name, GeoModel geo, ResourceManager resources) throws IOException {
        this.texture = id("textures/entity/" + name + ".png");
        ResourceLocation glowId = GlowRenderType.maskOf(this.texture);
        ResourceLocation shineId = id("textures/entity/" + name + "_shine.png");
        this.glow = resources.hasResource(glowId) ? glowId : null;
        this.shine = resources.hasResource(shineId) ? shineId : null;
        try (NativeImage glowMask = read(resources, this.glow); NativeImage shineMask = read(resources, this.shine)) {
            for (GeoBone bone : geo.topLevelBones) this.roots.add(compile(bone, glowMask, shineMask));
        }
        ResourceLocation animation = id("animations/" + name + ".animation.json");
        if (resources.hasResource(animation)) this.loadClips(resources, animation);

        PoseStack pose = new PoseStack();
        for (Posed posed : this.pose(pose, null, 0.0F)) this.measure(posed);
    }

    @Nullable
    private static NativeImage read(ResourceManager resources, @Nullable ResourceLocation id) throws IOException {
        if (id == null) return null;
        try (Resource resource = resources.getResource(id)) {
            return NativeImage.read(resource.getInputStream());
        }
    }

    private static Bone compile(GeoBone bone, @Nullable NativeImage glowMask, @Nullable NativeImage shineMask) {
        List<GeoQuad> quads = new ArrayList<>();
        for (GeoCube cube : bone.childCubes) {
            for (GeoQuad quad : cube.quads) if (quad != null) quads.add(quad);
        }
        float[] data = new float[quads.size() * STRIDE];
        boolean[] glows = new boolean[quads.size()];
        boolean[] shines = new boolean[quads.size()];
        int i = 0;
        for (int q = 0; q < quads.size(); q++) {
            GeoQuad quad = quads.get(q);
            for (GeoVertex vertex : quad.vertices) {
                data[i++] = vertex.position.x();
                data[i++] = vertex.position.y();
                data[i++] = vertex.position.z();
                data[i++] = vertex.textureU;
                data[i++] = vertex.textureV;
            }
            data[i++] = quad.normal.x();
            data[i++] = quad.normal.y();
            data[i++] = quad.normal.z();
            glows[q] = touches(glowMask, quad, 24);
            shines[q] = touches(shineMask, quad, 8);
        }
        List<Bone> children = new ArrayList<>();
        for (GeoBone child : bone.childBones) children.add(compile(child, glowMask, shineMask));
        return new Bone(bone.name, bone.rotationPointX / 16.0F, bone.rotationPointY / 16.0F, bone.rotationPointZ / 16.0F,
                bone.getRotationX(), bone.getRotationY(), bone.getRotationZ(), data, glows, shines, children);
    }

    /** 이 면이 덧그릴 그림에서 비어 있지 않은 곳을 쓰는지. 빈 면은 덧그리지 않습니다. (shift: 24 투명도, 8 초록) */
    private static boolean touches(@Nullable NativeImage mask, GeoQuad quad, int shift) {
        if (mask == null) return false;
        float u0 = 1.0F, v0 = 1.0F, u1 = 0.0F, v1 = 0.0F;
        for (GeoVertex vertex : quad.vertices) {
            u0 = Math.min(u0, vertex.textureU);
            v0 = Math.min(v0, vertex.textureV);
            u1 = Math.max(u1, vertex.textureU);
            v1 = Math.max(v1, vertex.textureV);
        }
        int endX = Math.min(mask.getWidth(), Math.round(u1 * mask.getWidth()));
        int endY = Math.min(mask.getHeight(), Math.round(v1 * mask.getHeight()));
        for (int y = Math.max(0, Math.round(v0 * mask.getHeight())); y < endY; y++) {
            for (int x = Math.max(0, Math.round(u0 * mask.getWidth())); x < endX; x++) {
                if ((mask.getPixelRGBA(x, y) >> shift & 255) != 0) return true;
            }
        }
        return false;
    }

    private void loadClips(ResourceManager resources, ResourceLocation id) throws IOException {
        JsonObject root;
        try (Resource resource = resources.getResource(id);
             InputStreamReader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
            root = JsonParser.parseReader(reader).getAsJsonObject();
        }
        for (Map.Entry<String, JsonElement> entry : GsonHelper.getAsJsonObject(root, "animations").entrySet()) {
            JsonObject json = entry.getValue().getAsJsonObject();
            Map<String, Motion> bones = new HashMap<>();
            if (json.has("bones")) {
                for (Map.Entry<String, JsonElement> bone : json.getAsJsonObject("bones").entrySet()) {
                    JsonObject motion = bone.getValue().getAsJsonObject();
                    bones.put(bone.getKey(), new Motion(track(motion, "position"), track(motion, "rotation"), track(motion, "scale")));
                }
            }
            this.clips.put(entry.getKey(), new Clip(GsonHelper.getAsFloat(json, "animation_length", 1.0F), bones));
        }
    }

    @Nullable
    private static Track track(JsonObject motion, String key) {
        if (!motion.has(key)) return null;
        JsonElement json = motion.get(key);
        if (!json.isJsonObject() || json.getAsJsonObject().has("vector")) return new Track(new float[]{0.0F}, new float[][]{vector(json)});
        List<Map.Entry<String, JsonElement>> frames = new ArrayList<>(json.getAsJsonObject().entrySet());
        frames.sort((a, b) -> Float.compare(Float.parseFloat(a.getKey()), Float.parseFloat(b.getKey())));
        float[] times = new float[frames.size()];
        float[][] values = new float[frames.size()][];
        for (int i = 0; i < times.length; i++) {
            times[i] = Float.parseFloat(frames.get(i).getKey());
            values[i] = vector(frames.get(i).getValue());
        }
        return new Track(times, values);
    }

    private static float[] vector(JsonElement json) {
        if (json.isJsonObject()) json = json.getAsJsonObject().get("vector");
        if (json.isJsonPrimitive()) return new float[]{json.getAsFloat(), json.getAsFloat(), json.getAsFloat()};
        JsonArray array = json.getAsJsonArray();
        return new float[]{array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()};
    }

    /** 크기 재기. 반짝이는 조각(spark)은 멀리 떨어져 있어서 뺍니다. */
    private void measure(Posed posed) {
        if (posed.bone.name.startsWith("spark")) return;
        float[] quads = posed.bone.quads;
        Matrix4f matrix = posed.pose.pose();
        for (int q = 0; q < quads.length; q += STRIDE) {
            for (int v = q; v < q + 20; v += 5) {
                Vector4f point = new Vector4f(quads[v], quads[v + 1], quads[v + 2], 1.0F);
                point.transform(matrix);
                float[] xyz = {point.x(), point.y(), point.z()};
                for (int i = 0; i < 3; i++) {
                    this.min[i] = Math.min(this.min[i], xyz[i]);
                    this.max[i] = Math.max(this.max[i], xyz[i]);
                }
            }
        }
    }

    // ───────────────────── 그리기 ─────────────────────

    /** 이 동작의 길이(초). 없는 동작이면 0 */
    public float length(String clip) {
        Clip found = this.clips.get(clip);
        return found == null ? 0.0F : found.length;
    }

    /** 가운데를 (0,0,0)에 놓고 가장 긴 쪽이 size가 되게 맞춥니다. */
    public void fit(PoseStack pose, float size) {
        float longest = Math.max(this.max[0] - this.min[0], Math.max(this.max[1] - this.min[1], this.max[2] - this.min[2]));
        float scale = size / longest;
        pose.scale(scale, scale, scale);
        pose.translate(-(this.min[0] + this.max[0]) / 2.0F, -(this.min[1] + this.max[1]) / 2.0F, -(this.min[2] + this.max[2]) / 2.0F);
    }

    /** 멈춘 모습 */
    public void renderStill(PoseStack pose, MultiBufferSource buffers, int light) {
        this.render(pose, buffers, null, 0.0F, false, light, OverlayTexture.NO_OVERLAY, false);
    }

    /**
     * @param clip  동작 이름. null이거나 없는 동작이면 기본 자세
     * @param loop  길이를 넘으면 처음부터 다시. false면 마지막 모습에서 멈춤
     * @param shiny 지나가는 빛줄기까지 그릴지
     */
    public void render(PoseStack pose, MultiBufferSource buffers, @Nullable String clip, float seconds, boolean loop,
                       int light, int overlay, boolean shiny) {
        Clip motion = clip == null ? null : this.clips.get(clip);
        float time = motion == null ? 0.0F : loop && motion.length > 0.0F ? seconds % motion.length : Math.min(seconds, motion.length);
        List<Posed> bones = this.pose(pose, motion, time);

        VertexConsumer base = buffers.getBuffer(RenderType.entityCutoutNoCull(this.texture));
        for (Posed posed : bones) draw(posed, base, null, light, overlay);
        if (this.glow != null) {
            VertexConsumer consumer = buffers.getBuffer(GlowRenderType.glow(this.glow));
            for (Posed posed : bones) draw(posed, consumer, posed.bone.glows, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
        if (shiny && this.shine != null && ShineRenderType.isSweeping()) {
            VertexConsumer consumer = buffers.getBuffer(ShineRenderType.shine(this.shine));
            for (Posed posed : bones) draw(posed, consumer, posed.bone.shines, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
    }

    private List<Posed> pose(PoseStack pose, @Nullable Clip clip, float time) {
        List<Posed> out = new ArrayList<>();
        for (Bone bone : this.roots) pose(bone, pose, clip, time, out);
        return out;
    }

    private static void pose(Bone bone, PoseStack pose, @Nullable Clip clip, float time, List<Posed> out) {
        Motion motion = clip == null ? null : clip.bones.get(bone.name);
        float rx = bone.rx, ry = bone.ry, rz = bone.rz;
        float[] v = new float[3];
        pose.pushPose();
        if (motion != null && motion.position != null) {
            motion.position.at(time, v);
            pose.translate(-v[0] / 16.0F, v[1] / 16.0F, v[2] / 16.0F);
        }
        if (motion != null && motion.rotation != null) {
            motion.rotation.at(time, v);
            rx -= v[0] * Mth.DEG_TO_RAD;
            ry -= v[1] * Mth.DEG_TO_RAD;
            rz += v[2] * Mth.DEG_TO_RAD;
        }
        pose.translate(bone.px, bone.py, bone.pz);
        if (rz != 0.0F) pose.mulPose(Vector3f.ZP.rotation(rz));
        if (ry != 0.0F) pose.mulPose(Vector3f.YP.rotation(ry));
        if (rx != 0.0F) pose.mulPose(Vector3f.XP.rotation(rx));
        boolean hidden = false;
        if (motion != null && motion.scale != null) {
            motion.scale.at(time, v);
            hidden = v[0] < HIDDEN && v[1] < HIDDEN && v[2] < HIDDEN;
            pose.scale(Math.max(v[0], 0.001F), Math.max(v[1], 0.001F), Math.max(v[2], 0.001F));
        }
        if (!hidden) {
            pose.translate(-bone.px, -bone.py, -bone.pz);
            if (bone.quads.length > 0) out.add(new Posed(bone, pose.last()));
            for (Bone child : bone.children) pose(child, pose, clip, time, out);
        }
        pose.popPose();
    }

    /** @param only 그릴 면. null이면 모두 */
    private static void draw(Posed posed, VertexConsumer consumer, @Nullable boolean[] only, int light, int overlay) {
        float[] quads = posed.bone.quads;
        Matrix4f matrix = posed.pose.pose();
        Vector4f point = new Vector4f();
        Vector3f normal = new Vector3f();
        for (int q = 0, i = 0; i < quads.length; q++, i += STRIDE) {
            if (only != null && !only[q]) continue;
            normal.set(quads[i + 20], quads[i + 21], quads[i + 22]);
            normal.transform(posed.pose.normal());
            for (int v = i; v < i + 20; v += 5) {
                point.set(quads[v], quads[v + 1], quads[v + 2], 1.0F);
                point.transform(matrix);
                consumer.vertex(point.x(), point.y(), point.z(), 1.0F, 1.0F, 1.0F, 1.0F, quads[v + 3], quads[v + 4],
                        overlay, light, normal.x(), normal.y(), normal.z());
            }
        }
    }
}
