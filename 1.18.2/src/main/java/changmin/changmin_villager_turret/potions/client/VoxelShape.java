package changmin.changmin_villager_turret.potions.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 네모 칸으로 만든 물건 하나. 겉에 드러난 면만 potions/shapes.json에 들어 있습니다.
 * 면 하나는 숫자 여덟: 방향(X+ X- Y+ Y- Z+ Z-), 깊이, 가로, 세로, 폭, 높이, 색, 달아오른 색(없으면 -1)
 */
final class VoxelShape {

    private static final ResourceLocation FILE = new ResourceLocation(changmin_villager_turret.MODID, "potions/shapes.json");
    private static final int STRIDE = 8;
    private static final Vector3f[] NORMALS = {
            new Vector3f(1, 0, 0), new Vector3f(-1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, -1, 0), new Vector3f(0, 0, 1), new Vector3f(0, 0, -1)};

    private static Map<String, VoxelShape> all;

    private final int faces;
    /** 면마다 꼭짓점 넷의 x, y, z */
    private final float[] corners;
    private final byte[] side;
    private final int[] color;
    private final int[] hot;
    /** 면이 놓인 줄(아래에서 위로). 달아오르거나 색이 빠지는 높이를 정할 때 씁니다. */
    private final int[] row;

    private VoxelShape(JsonObject json) {
        float size = json.get("size").getAsFloat();
        JsonArray at = json.getAsJsonArray("at");
        JsonArray palette = json.getAsJsonArray("colors");
        int[] colors = new int[palette.size()];
        for (int i = 0; i < colors.length; i++) colors[i] = Integer.parseInt(palette.get(i).getAsString(), 16);
        JsonArray data = json.getAsJsonArray("faces");
        this.faces = data.size() / STRIDE;
        this.corners = new float[this.faces * 12];
        this.side = new byte[this.faces];
        this.color = new int[this.faces];
        this.hot = new int[this.faces];
        this.row = new int[this.faces];
        for (int f = 0; f < this.faces; f++) {
            int[] n = new int[STRIDE];
            for (int i = 0; i < STRIDE; i++) n[i] = data.get(f * STRIDE + i).getAsInt();
            int axis = n[0] / 2, u = (axis + 1) % 3, v = (axis + 2) % 3;
            for (int c = 0; c < 4; c++) {
                int[] p = new int[3];
                p[axis] = n[1] + (n[0] % 2 == 0 ? 1 : 0);
                p[u] = n[2] + (c == 1 || c == 2 ? n[4] : 0);
                p[v] = n[3] + (c >= 2 ? n[5] : 0);
                for (int i = 0; i < 3; i++) this.corners[f * 12 + c * 3 + i] = (p[i] - at.get(i).getAsFloat() - 0.5F) * size;
            }
            this.side[f] = (byte) n[0];
            this.color[f] = colors[n[6]];
            this.hot[f] = n[7] < 0 ? colors[n[6]] : colors[n[7]];
            this.row[f] = axis == 1 ? n[1] : u == 1 ? n[2] : n[3];
        }
    }

    static VoxelShape get(String name) {
        if (all == null) all = load();
        return all.get(name);
    }

    /** 리소스팩을 다시 읽으면 새로 불러옵니다. */
    static void forget() {
        all = null;
    }

    private static Map<String, VoxelShape> load() {
        Map<String, VoxelShape> shapes = new HashMap<>();
        try (Reader reader = new InputStreamReader(Minecraft.getInstance().getResourceManager().getResource(FILE).getInputStream(), StandardCharsets.UTF_8)) {
            JsonParser.parseReader(reader).getAsJsonObject().entrySet().forEach(e -> shapes.put(e.getKey(), new VoxelShape(e.getValue().getAsJsonObject())));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return shapes;
    }

    int faces() {
        return this.faces;
    }

    /** 줄마다 0(원래 색)에서 1(달아오른 색)까지 */
    interface Heat {
        float at(int row);
    }

    /** @param glows 달아오른 만큼 스스로 밝아지는지 */
    void draw(PoseStack.Pose pose, VertexConsumer out, int light, @Nullable Heat heat, boolean glows) {
        this.draw(pose, out, light, heat, glows, -1);
    }

    /** 색 하나로만 칠해서 그립니다. */
    void drawPlain(PoseStack.Pose pose, VertexConsumer out, int light, int rgb) {
        this.draw(pose, out, light, null, false, rgb);
    }

    private void draw(PoseStack.Pose pose, VertexConsumer out, int light, @Nullable Heat heat, boolean glows, int paint) {
        Vector3f[] normals = new Vector3f[6];
        for (int i = 0; i < 6; i++) {
            normals[i] = NORMALS[i].copy();
            normals[i].transform(pose.normal());
            normals[i].normalize();
        }
        Matrix4f m = pose.pose();
        Vector4f p = new Vector4f();
        int block = LightTexture.block(light), sky = LightTexture.sky(light);
        for (int f = 0; f < this.faces; f++) {
            int rgb = paint >= 0 ? paint : this.color[f], lit = light;
            if (heat != null && this.hot[f] != rgb) {
                float k = Mth.clamp(heat.at(this.row[f]), 0.0F, 1.0F);
                rgb = mix(rgb, this.hot[f], k);
                if (glows) lit = LightTexture.pack(Math.max(block, Math.round(15.0F * k)), sky);
            }
            float r = (rgb >> 16 & 255) / 255.0F, g = (rgb >> 8 & 255) / 255.0F, b = (rgb & 255) / 255.0F;
            Vector3f n = normals[this.side[f]];
            for (int c = 0; c < 4; c++) {
                int i = f * 12 + c * 3;
                p.set(this.corners[i], this.corners[i + 1], this.corners[i + 2], 1.0F);
                p.transform(m);
                out.vertex(p.x(), p.y(), p.z(), r, g, b, 1.0F, c == 1 || c == 2 ? 1.0F : 0.0F, c >= 2 ? 1.0F : 0.0F,
                        OverlayTexture.NO_OVERLAY, lit, n.x(), n.y(), n.z());
            }
        }
    }

    static int mix(int from, int to, float k) {
        int r = Math.round(Mth.lerp(k, from >> 16 & 255, to >> 16 & 255));
        int g = Math.round(Mth.lerp(k, from >> 8 & 255, to >> 8 & 255));
        int b = Math.round(Mth.lerp(k, from & 255, to & 255));
        return r << 16 | g << 8 | b;
    }
}
