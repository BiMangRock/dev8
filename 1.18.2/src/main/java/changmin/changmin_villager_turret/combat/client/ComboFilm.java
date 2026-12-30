package changmin.changmin_villager_turret.combat.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.zip.GZIPInputStream;

/**
 * 조합 공격 하나의 움직임. 도안을 1초에 10번 찍어 둔 파일(assets/.../combo/이름.bin)입니다.
 * 한 순간에는 휘는 면, 불꽃 상자, 얼음 조각, 상자 모델이 있고, 같은 번호끼리 이어 그리면 움직임이 됩니다.
 * 파일의 수는 모두 앞 순간과의 차이를 zigzag varint로 적은 것이고, 길이의 단위는 1/16픽셀입니다.
 */
final class ComboFilm {

    static final float UNIT = 1.0F / 16.0F;

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int KEEP = 8;
    /** 최근에 쓴 것만 기억해 둡니다. 화면 스레드에서만 씁니다. */
    private static final Map<String, CompletableFuture<ComboFilm>> CACHE = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, CompletableFuture<ComboFilm>> eldest) {
            return this.size() > KEEP;
        }
    };
    @Nullable
    private static Map<String, float[][]> ramps;
    @Nullable
    private static List<String> liquids;
    @Nullable
    private static List<float[][]> liquidColors;

    /** 휘는 면의 색과 결 */
    static final class Style {
        /** 물감 줄 번호. 음수면 램프 색 */
        int liquid = -1;
        float[][] liquidColor;
        float[][] ramp;
        boolean matte, bright, facet, loop;
        float alpha, solid, feather;
        float[] tone, fade;
        int dotsU, dotsV;
        /** 0 양쪽, 1 앞쪽만, 2 뒤쪽만 */
        int side;
    }

    static final class Sheet {
        int id, style, nu, nv, gone;
        int[] at;
    }

    /** 불꽃 상자. at: 가운데 3, 길이 축 3, 폭 축 3, 깊이 1 */
    static final class Flame {
        int id, kind, from, to;
        int[] at;
    }

    /** at: 자리 3, 쿼터니언 4, 크기 3 */
    static final class Shard {
        int id, mesh, flags, shade;
        int[] at;
    }

    /** at: 자리 3, yaw, roll, tilt, 크기, 늘임, 시각 */
    static final class Prop {
        int id, model, clip;
        int[] at;
    }

    static final class Frame {
        final Map<Integer, Sheet> sheets = new LinkedHashMap<>();
        final Map<Integer, Flame> flames = new LinkedHashMap<>();
        final Map<Integer, Shard> shards = new LinkedHashMap<>();
        final Map<Integer, Prop> props = new LinkedHashMap<>();
    }

    /** 얼음 모양: 꼭짓점마다 x, y, z, u, v. 셋씩 세모 */
    record Mesh(ResourceLocation texture, float[] points) {}

    final float fps;
    final Frame[] frames;
    final Style[] styles;
    final Mesh[] meshes;
    final String[] models;
    final String[] clips;

    static void clear() {
        CACHE.clear();
        ramps = null;
    }

    /** 다 읽을 때까지는 null */
    @Nullable
    static ComboFilm get(String name) {
        if (ramps == null) loadColors();
        CompletableFuture<ComboFilm> film = CACHE.computeIfAbsent(name, key -> CompletableFuture.supplyAsync(() -> read(key), Util.backgroundExecutor()));
        return film.getNow(null);
    }

    private static ResourceLocation file(String path) {
        return new ResourceLocation(changmin_villager_turret.MODID, path);
    }

    private static void loadColors() {
        ramps = new HashMap<>();
        liquids = new ArrayList<>();
        liquidColors = new ArrayList<>();
        try (Resource resource = Minecraft.getInstance().getResourceManager().getResource(file("combo/colors.json"));
             InputStreamReader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("ramp").entrySet()) {
                JsonArray list = entry.getValue().getAsJsonArray();
                float[][] ramp = new float[list.size()][];
                for (int i = 0; i < ramp.length; i++) {
                    int rgb = Integer.parseInt(list.get(i).getAsString(), 16);
                    ramp[i] = new float[]{(rgb >> 16) / 255.0F, (rgb >> 8 & 255) / 255.0F, (rgb & 255) / 255.0F};
                }
                ramps.put(entry.getKey(), ramp);
            }
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("liquid").entrySet()) {
                float[] c = floats(entry.getValue().getAsJsonArray());
                liquids.add(entry.getKey());
                liquidColors.add(new float[][]{{c[0], c[1], c[2]}, {c[3], c[4], c[5]}});
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.error("조합 공격의 색을 읽지 못했습니다", e);
        }
    }

    @Nullable
    private static ComboFilm read(String name) {
        ResourceManager manager = Minecraft.getInstance().getResourceManager();
        try (Resource resource = manager.getResource(file("combo/" + name + ".bin"));
             DataInputStream in = new DataInputStream(new GZIPInputStream(resource.getInputStream(), 1 << 15))) {
            byte[] head = in.readNBytes(in.readInt());
            return new ComboFilm(JsonParser.parseString(new String(head, StandardCharsets.UTF_8)).getAsJsonObject(), in.readAllBytes());
        } catch (IOException | RuntimeException e) {
            LOGGER.error("조합 공격을 읽지 못했습니다: {}", name, e);
            return null;
        }
    }

    private static float[] floats(JsonArray array) {
        float[] values = new float[array.size()];
        for (int i = 0; i < values.length; i++) values[i] = array.get(i).getAsFloat();
        return values;
    }

    private static String[] strings(JsonArray array) {
        String[] values = new String[array.size()];
        for (int i = 0; i < values.length; i++) values[i] = array.get(i).getAsString();
        return values;
    }

    private byte[] data;
    private int cursor;

    private ComboFilm(JsonObject head, byte[] data) {
        this.fps = head.get("fps").getAsFloat();
        this.models = strings(head.getAsJsonArray("models"));
        this.clips = strings(head.getAsJsonArray("clips"));
        JsonArray styles = head.getAsJsonArray("styles");
        this.styles = new Style[styles.size()];
        for (int i = 0; i < this.styles.length; i++) this.styles[i] = style(styles.get(i).getAsJsonObject());
        String[] textures = strings(head.getAsJsonArray("textures"));
        JsonArray meshes = head.getAsJsonArray("geos");
        this.meshes = new Mesh[meshes.size()];
        for (int i = 0; i < this.meshes.length; i++) {
            JsonObject mesh = meshes.get(i).getAsJsonObject();
            this.meshes[i] = new Mesh(file("textures/entity/" + textures[mesh.get("map").getAsInt()] + ".png"), floats(mesh.getAsJsonArray("v")));
        }
        this.frames = new Frame[head.get("frames").getAsInt()];
        this.data = data;
        for (int i = 0; i < this.frames.length; i++) this.frames[i] = this.frame(i > 0 ? this.frames[i - 1] : new Frame());
        this.data = null;
    }

    private static Style style(JsonObject json) {
        Style style = new Style();
        if (json.has("l")) {
            style.liquid = liquids.indexOf(json.get("l").getAsString());
            style.liquidColor = liquidColors.get(style.liquid);
        } else {
            style.ramp = ramps.get(json.get("r").getAsString());
            style.tone = floats(json.getAsJsonArray("t"));
        }
        style.matte = json.get("m").getAsInt() == 1;
        style.bright = json.get("f").getAsInt() == 1;
        style.facet = json.get("c").getAsInt() == 1;
        style.loop = json.get("o").getAsInt() == 1;
        style.side = json.get("i").getAsInt();
        style.alpha = json.get("a").getAsFloat();
        style.solid = json.get("s").getAsFloat();
        style.feather = json.get("w").getAsFloat();
        style.fade = json.has("b") ? floats(json.getAsJsonArray("b")) : new float[4];
        if (json.has("d")) {
            style.dotsU = json.getAsJsonArray("d").get(0).getAsInt();
            style.dotsV = json.getAsJsonArray("d").get(1).getAsInt();
        }
        return style;
    }

    private int next() {
        int value = 0;
        for (int shift = 0; ; shift += 7) {
            byte b = this.data[this.cursor++];
            value |= (b & 127) << shift;
            if (b >= 0) return value >>> 1 ^ -(value & 1);
        }
    }

    /** 앞 순간에 같은 것이 있으면 그 값과의 차이, 없으면 앞 점과의 차이로 적혀 있습니다. */
    private int[] values(int count, @Nullable int[] before) {
        int[] values = new int[count];
        boolean same = before != null && before.length == count;
        for (int i = 0; i < count; i++) values[i] = this.next() + (same ? before[i] : i > 2 ? values[i - 3] : 0);
        return values;
    }

    private Frame frame(Frame before) {
        Frame frame = new Frame();
        for (int n = this.next(); n > 0; n--) {
            Sheet sheet = new Sheet();
            sheet.id = this.next();
            sheet.style = this.next();
            sheet.nu = this.next();
            sheet.nv = this.next();
            sheet.gone = this.next();
            Sheet old = before.sheets.get(sheet.id);
            int columns = sheet.nu + (this.styles[sheet.style].loop ? 0 : 1);
            sheet.at = this.values(columns * (sheet.nv + 1) * 3,
                    old == null || old.nu != sheet.nu || old.nv != sheet.nv ? null : old.at);
            frame.sheets.put(sheet.id, sheet);
        }
        for (int n = this.next(); n > 0; n--) {
            Flame flame = new Flame();
            flame.id = this.next();
            flame.kind = this.next();
            flame.from = this.next();
            flame.to = this.next();
            Flame old = before.flames.get(flame.id);
            flame.at = this.values(10, old == null ? null : old.at);
            frame.flames.put(flame.id, flame);
        }
        for (int n = this.next(); n > 0; n--) {
            Shard shard = new Shard();
            shard.id = this.next();
            shard.mesh = this.next();
            shard.flags = this.next();
            shard.shade = this.next();
            Shard old = before.shards.get(shard.id);
            shard.at = this.values(10, old == null ? null : old.at);
            frame.shards.put(shard.id, shard);
        }
        for (int n = this.next(); n > 0; n--) {
            Prop prop = new Prop();
            prop.id = this.next();
            prop.model = this.next();
            prop.clip = this.next();
            this.next(); // 감출 뼈 번호. 지금은 쓰는 장면이 없습니다
            Prop old = before.props.get(prop.id);
            prop.at = this.values(9, old == null ? null : old.at);
            frame.props.put(prop.id, prop);
        }
        return frame;
    }
}
