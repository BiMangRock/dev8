package changmin.changmin_villager_turret.allies.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix3f;
import com.mojang.math.Matrix4f;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 몹이 지금 그려지는 모습을 그대로 본뜬 면들. 몹의 렌더러를 한 번 불러 나온 점을 받아 적으므로
 * 바닐라 몹과 GeckoLib 몹, 갑옷까지 종류를 가리지 않고 됩니다. 이름표, 그림자, 빛나는 겹은 받지 않습니다.
 */
final class StatueMesh {

    /** 점 하나 = x y z u v nx ny nz */
    static final int STRIDE = 8;
    private static final Pattern TEXTURE = Pattern.compile("texture\\[Optional\\[([a-z0-9_.-]+:[a-z0-9_./-]+)]");

    /** 그림 하나를 쓰는 면들. 네 점씩 한 면입니다. */
    record Part(ResourceLocation texture, float[] vertices) {
        /** 들고 있는 블록과 아이템. 그림이 모음판에 있어서 따로 물들이지 않고 금빛만 곱합니다. */
        boolean isAtlas() { return this.texture.equals(TextureAtlas.LOCATION_BLOCKS); }
        int quads() { return this.vertices.length / (STRIDE * 4); }
    }

    final List<Part> parts;

    private StatueMesh(List<Part> parts) { this.parts = parts; }

    /** 그리지 못했거나 면이 없으면 null */
    static <T extends Entity> StatueMesh capture(T entity) {
        Recorder recorder = new Recorder();
        EntityRenderer<? super T> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        renderer.render(entity, entity.getYRot(), 1.0F, new PoseStack(), recorder, LightTexture.FULL_BRIGHT);
        List<Part> parts = new ArrayList<>();
        recorder.sheets.forEach((texture, sheet) -> {
            int whole = sheet.data.size() / (STRIDE * 4) * STRIDE * 4;
            if (whole > 0) parts.add(new Part(texture, sheet.data.subList(0, whole).toFloatArray()));
        });
        return parts.isEmpty() ? null : new StatueMesh(parts);
    }

    static void draw(float[] v, PoseStack.Pose pose, VertexConsumer out, int light, float red, float green, float blue) {
        Matrix4f place = pose.pose();
        Matrix3f turn = pose.normal();
        for (int i = 0; i < v.length; i += STRIDE) {
            out.vertex(place, v[i], v[i + 1], v[i + 2]).color(red, green, blue, 1.0F).uv(v[i + 3], v[i + 4])
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(turn, v[i + 5], v[i + 6], v[i + 7]).endVertex();
        }
    }

    private static final class Recorder implements MultiBufferSource {

        private final Map<ResourceLocation, Sheet> sheets = new LinkedHashMap<>();
        private final Sheet ignored = new Sheet();

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            // 이름과 그림은 "RenderType[entity_cutout_no_cull:CompositeState[texture[Optional[minecraft:...png](...)" 꼴로 적혀 있습니다.
            String text = type.toString();
            boolean solid = type.mode() == VertexFormat.Mode.QUADS
                    && (text.startsWith("RenderType[entity_") || text.startsWith("RenderType[armor_cutout"));
            if (solid && !text.contains("glint") && !text.startsWith("RenderType[entity_shadow")) {
                Matcher found = TEXTURE.matcher(text);
                if (found.find()) return this.sheets.computeIfAbsent(new ResourceLocation(found.group(1)), key -> new Sheet());
            }
            this.ignored.data.clear();
            return this.ignored;
        }
    }

    private static final class Sheet implements VertexConsumer {

        private final FloatArrayList data = new FloatArrayList();
        private final float[] vertex = new float[STRIDE];

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            this.vertex[0] = (float) x;
            this.vertex[1] = (float) y;
            this.vertex[2] = (float) z;
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            this.vertex[3] = u;
            this.vertex[4] = v;
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            this.vertex[5] = x;
            this.vertex[6] = y;
            this.vertex[7] = z;
            return this;
        }

        @Override
        public void endVertex() {
            this.data.addElements(this.data.size(), this.vertex);
        }

        @Override public VertexConsumer color(int red, int green, int blue, int alpha) { return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
        @Override public VertexConsumer uv2(int u, int v) { return this; }
        @Override public void defaultColor(int red, int green, int blue, int alpha) {}
        @Override public void unsetDefaultColor() {}
    }
}
