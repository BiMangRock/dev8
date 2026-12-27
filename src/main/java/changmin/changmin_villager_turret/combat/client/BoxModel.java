package changmin.changmin_villager_turret.combat.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 상자가 아주 많은 효과용 모델. GeckoLib과 같은 geo, animation 파일을 같은 규칙으로 읽지만,
 * 그리는 양을 줄이려고 면을 미리 구워 둡니다.
 *   - 그림이 비어 있는 면은 버립니다.
 *   - 크기가 0인 뼈는 딸린 뼈까지 통째로 건너뜁니다.
 *   - 빛나는 면과 반투명한 면을 미리 갈라 두어 두 번 그리지 않습니다.
 */
final class BoxModel {

    /** 면 하나: 꼭짓점 넷(x, y, z, u, v)과 법선 */
    static final int FACE_FLOATS = 4 * 5 + 3;

    /** 주변 밝기를 받는 면, 스스로 빛나는 면, 반투명한 면 */
    enum Layer { LIT, GLOW, CLEAR }

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<String, BoxModel> CACHE = new HashMap<>();
    private static final int SEE_THROUGH = 252;
    private static final int INVISIBLE = 25; // 투명도 10% 아래는 게임이 그리지 않는다

    static final class Bone {
        String name;
        int parent = -1;
        float[] pivot;
        float[] home;
        float[] rest;
        /** 층마다의 면. 닫힌 상자의 면은 closed에, 양쪽이 다 보여야 하는 면은 open에 */
        final float[][] closed = new float[Layer.values().length][];
        final float[][] open = new float[Layer.values().length][];
    }

    private record Track(int bone, int channel, float[] times, float[] values) {}

    static final class Take {
        float length;
        boolean loop;
        final List<Track> tracks = new ArrayList<>();
    }

    final ResourceLocation texture;
    final List<Bone> bones = new ArrayList<>();
    final Map<String, Take> takes = new HashMap<>();
    boolean hasClear;

    // 자세를 셈할 때 쓰는 자리 (화면 스레드에서만 씀)
    private float[] pose;
    /** 뼈마다 3x4 행렬 */
    float[][] matrices;
    boolean[] hidden;
    @Nullable
    Pattern without;
    private boolean[] off;

    static void clear() {
        CACHE.clear();
    }

    /** 파일이 없거나 깨졌으면 빈 모델 */
    static BoxModel get(String name) {
        return CACHE.computeIfAbsent(name, BoxModel::new);
    }

    private BoxModel(String name) {
        this.texture = file("textures/entity/" + name + ".png");
        ResourceManager manager = Minecraft.getInstance().getResourceManager();
        try (NativeImage image = image(manager, this.texture); NativeImage glow = glow(manager, name)) {
            Map<String, Integer> index = this.readBones(json(manager, "geo/" + name + ".geo.json"), image, glow);
            this.readTakes(json(manager, "animations/" + name + ".animation.json"), index);
        } catch (IOException | RuntimeException e) {
            LOGGER.error("전투 효과 모델을 읽지 못했습니다: {}", name, e);
            this.bones.clear();
            this.takes.clear();
        }
        this.pose = new float[this.bones.size() * 9];
        this.matrices = new float[this.bones.size()][12];
        this.hidden = new boolean[this.bones.size()];
        this.off = new boolean[this.bones.size()];
    }

    private static ResourceLocation file(String path) {
        return new ResourceLocation(changmin_villager_turret.MODID, path);
    }

    private static JsonObject json(ResourceManager manager, String path) throws IOException {
        try (Resource resource = manager.getResource(file(path));
             Reader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static NativeImage image(ResourceManager manager, ResourceLocation at) throws IOException {
        try (Resource resource = manager.getResource(at)) {
            return NativeImage.read(resource.getInputStream());
        }
    }

    @Nullable
    private static NativeImage glow(ResourceManager manager, String name) throws IOException {
        ResourceLocation at = file("textures/entity/" + name + "_glowmask.png");
        return manager.hasResource(at) ? image(manager, at) : null;
    }

    // ───────────────────── 읽기 ─────────────────────

    private Map<String, Integer> readBones(JsonObject root, NativeImage image, @Nullable NativeImage glow) {
        JsonObject geo = root.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        JsonObject about = geo.getAsJsonObject("description");
        float width = about.get("texture_width").getAsFloat();
        float height = about.get("texture_height").getAsFloat();
        Map<String, Integer> index = new HashMap<>();
        for (JsonElement element : geo.getAsJsonArray("bones")) {
            JsonObject json = element.getAsJsonObject();
            Bone bone = new Bone();
            bone.name = json.get("name").getAsString();
            bone.pivot = mirrored(json.getAsJsonArray("pivot"));
            bone.rest = json.has("rotation") ? vector(json.getAsJsonArray("rotation")) : new float[3];
            bone.home = bone.pivot.clone();
            if (json.has("parent")) {
                bone.parent = index.get(json.get("parent").getAsString());
                float[] up = this.bones.get(bone.parent).pivot;
                for (int i = 0; i < 3; i++) bone.home[i] -= up[i];
            }
            if (json.has("cubes")) this.readCubes(bone, json.getAsJsonArray("cubes"), width, height, image, glow);
            index.put(json.get("name").getAsString(), this.bones.size());
            this.bones.add(bone);
        }
        return index;
    }

    private void readCubes(Bone bone, JsonArray cubes, float width, float height, NativeImage image, @Nullable NativeImage glow) {
        List<List<float[]>> closed = new ArrayList<>();
        List<List<float[]>> open = new ArrayList<>();
        for (Layer ignored : Layer.values()) {
            closed.add(new ArrayList<>());
            open.add(new ArrayList<>());
        }
        for (JsonElement element : cubes) {
            JsonObject cube = element.getAsJsonObject();
            float[] size = vector(cube.getAsJsonArray("size"));
            float[] from = vector(cube.getAsJsonArray("origin"));
            from[0] = -(from[0] + size[0]);
            float grow = cube.has("inflate") ? cube.get("inflate").getAsFloat() : 0.0F;
            float[] low = {from[0] - grow, from[1] - grow, from[2] - grow};
            float[] high = {from[0] + size[0] + grow, from[1] + size[1] + grow, from[2] + size[2] + grow};
            float[] hinge = cube.has("pivot") ? mirrored(cube.getAsJsonArray("pivot")) : new float[3];
            float[] turn = rotation(cube.has("rotation") ? vector(cube.getAsJsonArray("rotation")) : new float[3]);

            Map<String, float[]> faces = faces(cube.get("uv"), size);
            List<float[]> baked = new ArrayList<>();
            List<Layer> layers = new ArrayList<>();
            boolean whole = faces.size() == 6;
            for (Map.Entry<String, float[]> face : faces.entrySet()) {
                float[] uv = face.getValue();
                Paint paint = Paint.of(image, glow, uv, width, height);
                whole &= paint.full;
                float[] quad = quad(face.getKey(), low, high, uv, width, height, hinge, turn, bone.pivot);
                if (paint.lit) { baked.add(quad); layers.add(Layer.LIT); }
                if (paint.glow) { baked.add(quad); layers.add(Layer.GLOW); }
                if (paint.clear) { baked.add(quad); layers.add(Layer.CLEAR); this.hasClear = true; }
            }
            for (int i = 0; i < baked.size(); i++) (whole ? closed : open).get(layers.get(i).ordinal()).add(baked.get(i));
        }
        for (Layer layer : Layer.values()) {
            bone.closed[layer.ordinal()] = flat(closed.get(layer.ordinal()));
            bone.open[layer.ordinal()] = flat(open.get(layer.ordinal()));
        }
    }

    /** 면 하나에 칠해진 픽셀의 종류. full은 빈틈없이 칠해져 뒤가 보이지 않는다는 뜻 */
    private record Paint(boolean lit, boolean glow, boolean clear, boolean full) {

        static Paint of(NativeImage image, @Nullable NativeImage glow, float[] uv, float width, float height) {
            float sx = image.getWidth() / width;
            float sy = image.getHeight() / height;
            int x0 = Mth.clamp(Mth.floor(Math.min(uv[0], uv[0] + uv[2]) * sx + 0.01F), 0, image.getWidth() - 1);
            int y0 = Mth.clamp(Mth.floor(Math.min(uv[1], uv[1] + uv[3]) * sy + 0.01F), 0, image.getHeight() - 1);
            int x1 = Mth.clamp(Mth.ceil(Math.max(uv[0], uv[0] + uv[2]) * sx - 0.01F), x0 + 1, image.getWidth());
            int y1 = Mth.clamp(Mth.ceil(Math.max(uv[1], uv[1] + uv[3]) * sy - 0.01F), y0 + 1, image.getHeight());
            int empty = 0, bright = 0, clear = 0, solid = 0;
            for (int y = y0; y < y1; y++) {
                for (int x = x0; x < x1; x++) {
                    int alpha = image.getPixelRGBA(x, y) >>> 24;
                    if (alpha < INVISIBLE) { empty++; continue; }
                    if (alpha < SEE_THROUGH) clear++; else solid++;
                    if (glow != null && glow.getPixelRGBA(x, y) >>> 24 > INVISIBLE) bright++;
                }
            }
            if (clear > solid) return new Paint(false, false, true, false);
            // 한 면에 빛나는 픽셀과 아닌 픽셀이 섞여 있으면 많은 쪽을 따릅니다
            boolean glows = bright * 2 > solid;
            return new Paint(solid > 0 && !glows, solid > 0 && glows, false, empty == 0);
        }
    }

    private static Map<String, float[]> faces(JsonElement uv, float[] size) {
        Map<String, float[]> faces = new HashMap<>();
        if (uv.isJsonArray()) {
            float u = uv.getAsJsonArray().get(0).getAsFloat();
            float v = uv.getAsJsonArray().get(1).getAsFloat();
            float x = size[0], y = size[1], z = size[2];
            faces.put("east", new float[]{u, v + z, z, y});
            faces.put("north", new float[]{u + z, v + z, x, y});
            faces.put("west", new float[]{u + z + x, v + z, z, y});
            faces.put("south", new float[]{u + 2 * z + x, v + z, x, y});
            faces.put("up", new float[]{u + z, v, x, z});
            faces.put("down", new float[]{u + z + x, v + z, x, -z});
        } else {
            for (Map.Entry<String, JsonElement> face : uv.getAsJsonObject().entrySet()) {
                JsonObject json = face.getValue().getAsJsonObject();
                JsonArray at = json.getAsJsonArray("uv");
                JsonArray span = json.getAsJsonArray("uv_size");
                faces.put(face.getKey(), new float[]{at.get(0).getAsFloat(), at.get(1).getAsFloat(), span.get(0).getAsFloat(), span.get(1).getAsFloat()});
            }
        }
        return faces;
    }

    private static float[] quad(String face, float[] a, float[] b, float[] uv, float width, float height,
                                float[] hinge, float[] turn, float[] pivot) {
        float[][] corners = switch (face) {
            case "east" -> new float[][]{{b[0], b[1], b[2]}, {b[0], b[1], a[2]}, {b[0], a[1], a[2]}, {b[0], a[1], b[2]}, {1, 0, 0}};
            case "north" -> new float[][]{{b[0], b[1], a[2]}, {a[0], b[1], a[2]}, {a[0], a[1], a[2]}, {b[0], a[1], a[2]}, {0, 0, -1}};
            case "west" -> new float[][]{{a[0], b[1], a[2]}, {a[0], b[1], b[2]}, {a[0], a[1], b[2]}, {a[0], a[1], a[2]}, {-1, 0, 0}};
            case "south" -> new float[][]{{a[0], b[1], b[2]}, {b[0], b[1], b[2]}, {b[0], a[1], b[2]}, {a[0], a[1], b[2]}, {0, 0, 1}};
            case "up" -> new float[][]{{b[0], b[1], b[2]}, {a[0], b[1], b[2]}, {a[0], b[1], a[2]}, {b[0], b[1], a[2]}, {0, 1, 0}};
            case "down" -> new float[][]{{b[0], a[1], a[2]}, {a[0], a[1], a[2]}, {a[0], a[1], b[2]}, {b[0], a[1], b[2]}, {0, -1, 0}};
            default -> throw new IllegalArgumentException("모르는 면: " + face);
        };
        float u0 = uv[0] / width, v0 = uv[1] / height, u1 = (uv[0] + uv[2]) / width, v1 = (uv[1] + uv[3]) / height;
        float[][] texture = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
        float[] out = new float[FACE_FLOATS];
        for (int i = 0; i < 4; i++) {
            float[] p = {corners[i][0] - hinge[0], corners[i][1] - hinge[1], corners[i][2] - hinge[2]};
            for (int k = 0; k < 3; k++) {
                out[i * 5 + k] = turn[k * 3] * p[0] + turn[k * 3 + 1] * p[1] + turn[k * 3 + 2] * p[2] + hinge[k] - pivot[k];
            }
            out[i * 5 + 3] = texture[i][0];
            out[i * 5 + 4] = texture[i][1];
        }
        float[] n = corners[4];
        for (int k = 0; k < 3; k++) out[20 + k] = turn[k * 3] * n[0] + turn[k * 3 + 1] * n[1] + turn[k * 3 + 2] * n[2];
        return out;
    }

    private static float[] flat(List<float[]> faces) {
        float[] all = new float[faces.size() * FACE_FLOATS];
        for (int i = 0; i < faces.size(); i++) System.arraycopy(faces.get(i), 0, all, i * FACE_FLOATS, FACE_FLOATS);
        return all;
    }

    private static float[] vector(JsonArray json) {
        return new float[]{json.get(0).getAsFloat(), json.get(1).getAsFloat(), json.get(2).getAsFloat()};
    }

    /** 파일 속 X는 게임과 좌우가 반대입니다. */
    private static float[] mirrored(JsonArray json) {
        float[] v = vector(json);
        v[0] = -v[0];
        return v;
    }

    private void readTakes(JsonObject root, Map<String, Integer> index) {
        for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("animations").entrySet()) {
            JsonObject json = entry.getValue().getAsJsonObject();
            Take take = new Take();
            take.length = json.get("animation_length").getAsFloat();
            take.loop = json.has("loop") && json.get("loop").getAsJsonPrimitive().isBoolean() && json.get("loop").getAsBoolean();
            for (Map.Entry<String, JsonElement> bone : json.getAsJsonObject("bones").entrySet()) {
                Integer at = index.get(bone.getKey());
                if (at == null) continue;
                for (Map.Entry<String, JsonElement> channel : bone.getValue().getAsJsonObject().entrySet()) {
                    int kind = switch (channel.getKey()) { case "rotation" -> 0; case "position" -> 1; default -> 2; };
                    take.tracks.add(track(at, kind, channel.getValue().getAsJsonObject()));
                }
            }
            this.takes.put(entry.getKey(), take);
        }
    }

    private static Track track(int bone, int channel, JsonObject keys) {
        List<float[]> list = new ArrayList<>();
        for (Map.Entry<String, JsonElement> key : keys.entrySet()) {
            float[] v = vector(key.getValue().getAsJsonObject().getAsJsonArray("vector"));
            list.add(new float[]{Float.parseFloat(key.getKey()), v[0], v[1], v[2]});
        }
        list.sort((a, b) -> Float.compare(a[0], b[0]));
        float[] times = new float[list.size()];
        float[] values = new float[list.size() * 3];
        for (int i = 0; i < times.length; i++) {
            times[i] = list.get(i)[0];
            System.arraycopy(list.get(i), 1, values, i * 3, 3);
        }
        return new Track(bone, channel, times, values);
    }

    // ───────────────────── 자세 ─────────────────────

    float length(String take) {
        Take t = this.takes.get(take);
        return t == null ? 0.0F : t.length;
    }

    /** 이름이 이 모양으로 시작하는 뼈를 다음에 바꿀 때까지 감춥니다. null이면 모두 보입니다. */
    void hide(@Nullable Pattern names) {
        if (this.without == names) return;
        this.without = names;
        this.off = new boolean[this.bones.size()];
        if (names != null) for (int i = 0; i < this.off.length; i++) this.off[i] = names.matcher(this.bones.get(i).name).find();
    }

    /** 뼈마다의 행렬과 숨김을 셈합니다. 단위는 1/16블록 */
    void pose(String name, float time) {
        Take take = this.takes.get(name);
        int count = this.bones.size();
        Arrays.fill(this.pose, 0.0F);
        for (int i = 0; i < count; i++) Arrays.fill(this.pose, i * 9 + 6, i * 9 + 9, 1.0F);
        if (take != null) {
            float t = take.loop ? time % take.length : Mth.clamp(time, 0.0F, take.length);
            for (Track track : take.tracks) sample(track, t);
        }
        for (int i = 0; i < count; i++) {
            Bone bone = this.bones.get(i);
            int p = i * 9;
            float sx = this.pose[p + 6], sy = this.pose[p + 7], sz = this.pose[p + 8];
            this.hidden[i] = this.off[i] || bone.parent >= 0 && this.hidden[bone.parent] || Math.abs(sx * sy * sz) < 1.0E-7F;
            if (this.hidden[i]) continue;
            float[] turn = rotation(bone.rest[0] + this.pose[p], bone.rest[1] + this.pose[p + 1], bone.rest[2] + this.pose[p + 2]);
            float x = bone.home[0] - this.pose[p + 3], y = bone.home[1] + this.pose[p + 4], z = bone.home[2] + this.pose[p + 5];
            float[] m = this.matrices[i];
            if (bone.parent < 0) {
                for (int r = 0; r < 3; r++) {
                    m[r * 4] = turn[r * 3] * sx;
                    m[r * 4 + 1] = turn[r * 3 + 1] * sy;
                    m[r * 4 + 2] = turn[r * 3 + 2] * sz;
                }
                m[3] = x;
                m[7] = y;
                m[11] = z;
            } else {
                float[] up = this.matrices[bone.parent];
                for (int r = 0; r < 12; r += 4) {
                    float a = up[r], b = up[r + 1], c = up[r + 2];
                    m[r] = (a * turn[0] + b * turn[3] + c * turn[6]) * sx;
                    m[r + 1] = (a * turn[1] + b * turn[4] + c * turn[7]) * sy;
                    m[r + 2] = (a * turn[2] + b * turn[5] + c * turn[8]) * sz;
                    m[r + 3] = a * x + b * y + c * z + up[r + 3];
                }
            }
        }
    }

    private void sample(Track track, float t) {
        float[] times = track.times;
        int at = Arrays.binarySearch(times, t);
        int next = at >= 0 ? at : -at - 1;
        int from = Mth.clamp(at >= 0 ? at : next - 1, 0, times.length - 1);
        int to = Math.min(next, times.length - 1);
        float k = to > from ? (t - times[from]) / (times[to] - times[from]) : 0.0F;
        int out = track.bone * 9 + track.channel * 3;
        for (int i = 0; i < 3; i++) {
            float a = track.values[from * 3 + i];
            this.pose[out + i] = a + (track.values[to * 3 + i] - a) * k;
        }
    }

    private static float[] rotation(float[] degrees) {
        return rotation(degrees[0], degrees[1], degrees[2]);
    }

    /** Z, Y, X 순서로 겹친 회전. X와 Y는 파일과 게임의 방향이 반대입니다. */
    private static float[] rotation(float dx, float dy, float dz) {
        if (dx == 0.0F && dy == 0.0F && dz == 0.0F) return new float[]{1, 0, 0, 0, 1, 0, 0, 0, 1};
        double x = -Math.toRadians(dx), y = -Math.toRadians(dy), z = Math.toRadians(dz);
        float cx = (float) Math.cos(x), sx = (float) Math.sin(x), cy = (float) Math.cos(y), sy = (float) Math.sin(y),
                cz = (float) Math.cos(z), sz = (float) Math.sin(z);
        return new float[]{
                cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx,
                sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx,
                -sy, cy * sx, cy * cx};
    }
}
