package changmin.changmin_villager_turret.allies.client;

import net.minecraft.util.RandomSource;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 조각상이 깨져 튀는 조각들. 본뜬 면을 잘게 나눈 뒤 가까운 것끼리 한 덩어리로 묶으므로 어떤 몹이든 제 모습 그대로 깨집니다.
 * 튀어 오르는 빠르기와 사라지는 때는 도안의 golden_break(2.6초)와 맞췄습니다.
 */
final class StatueShards {

    private static final float GRAVITY = 13.4F;
    private static final float FADE_FROM = 1.3F;
    private static final float FADE_TO = 2.3F;
    /** 보통 크기 몹의 조각 하나 크기(블록) */
    private static final float SHARD = 0.4F;

    /** 나눈 면 하나 */
    private record Face(ResourceLocation texture, float[] vertices) {}

    private record Shard(Map<ResourceLocation, List<float[]>> faces, Vector3f center, Vector3f velocity, Vector3f axis,
                         float spin, float half, float landing, float fade) {}

    private final List<Shard> shards = new ArrayList<>();

    StatueShards(StatueMesh mesh, float height) {
        float cell = Math.max(SHARD, height * 0.2F);
        Map<Long, List<Face>> cells = new LinkedHashMap<>();
        for (StatueMesh.Part part : mesh.parts) {
            float[] v = part.vertices();
            for (int quad = 0; quad < part.quads(); quad++) split(part.texture(), v, quad * StatueMesh.STRIDE * 4, cell, cells);
        }
        RandomSource random = RandomSource.create(4);
        for (List<Face> found : cells.values()) add(found, random, height);
    }

    /** 큰 면을 조각 크기만큼 나누어 가까운 칸에 담습니다. */
    private static void split(ResourceLocation texture, float[] v, int a, float cell, Map<Long, List<Face>> cells) {
        int s = StatueMesh.STRIDE, across = parts(v, a, a + s, cell), down = parts(v, a, a + s * 3, cell);
        for (int i = 0; i < across; i++) {
            for (int j = 0; j < down; j++) {
                float[] face = new float[s * 4];
                float[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                float mx = 0, my = 0, mz = 0;
                for (int k = 0; k < 4; k++) {
                    float p = corners[k][0] / across, q = corners[k][1] / down;
                    for (int e = 0; e < s; e++) {
                        float top = Mth.lerp(p, v[a + e], v[a + s + e]), bottom = Mth.lerp(p, v[a + s * 3 + e], v[a + s * 2 + e]);
                        face[k * s + e] = Mth.lerp(q, top, bottom);
                    }
                    mx += face[k * s] / 4;
                    my += face[k * s + 1] / 4;
                    mz += face[k * s + 2] / 4;
                }
                // 면을 살짝 안쪽으로 밀어 넣은 자리로 묶어야 맞붙은 면들이 한 조각이 됩니다.
                long key = BlockPos.asLong(Mth.floor((mx - face[5] * 0.02F) / cell),
                        Mth.floor((my - face[6] * 0.02F) / cell), Mth.floor((mz - face[7] * 0.02F) / cell));
                cells.computeIfAbsent(key, unused -> new ArrayList<>()).add(new Face(texture, face));
            }
        }
    }

    private static int parts(float[] v, int a, int b, float cell) {
        float x = v[b] - v[a], y = v[b + 1] - v[a + 1], z = v[b + 2] - v[a + 2];
        return Mth.clamp(Math.round(Mth.sqrt(x * x + y * y + z * z) / cell), 1, 12);
    }

    private void add(List<Face> found, RandomSource random, float height) {
        float[] low = {9999, 9999, 9999}, high = {-9999, -9999, -9999};
        Map<ResourceLocation, List<float[]>> faces = new HashMap<>();
        for (Face entry : found) {
            float[] face = entry.vertices;
            faces.computeIfAbsent(entry.texture, key -> new ArrayList<>()).add(face);
            for (int k = 0; k < 4; k++) {
                for (int e = 0; e < 3; e++) {
                    low[e] = Math.min(low[e], face[k * StatueMesh.STRIDE + e]);
                    high[e] = Math.max(high[e], face[k * StatueMesh.STRIDE + e]);
                }
            }
        }
        Vector3f center = new Vector3f((low[0] + high[0]) / 2, (low[1] + high[1]) / 2, (low[2] + high[2]) / 2);
        float away = Mth.sqrt(center.x() * center.x() + center.z() * center.z());
        double angle = away > 0.05F ? Math.atan2(center.z(), center.x()) : random.nextDouble() * Math.PI * 2.0D;
        float out = 1.1F + random.nextFloat() * 1.5F;
        Vector3f velocity = new Vector3f((float) Math.cos(angle) * out + random.nextFloat() - 0.5F,
                (1.5F + random.nextFloat() * 3.1F) * (0.5F + center.y() / height * 0.9F), (float) Math.sin(angle) * out + random.nextFloat() - 0.5F);
        Vector3f axis = new Vector3f(random.nextFloat() - 0.5F, random.nextFloat() - 0.5F, random.nextFloat() - 0.49F);
        axis.normalize();
        float half = Math.min(high[0] - low[0], Math.min(high[1] - low[1], high[2] - low[2])) / 2 + 0.02F;
        float drop = Math.max(0.0F, center.y() - half);
        float landing = (velocity.y() + Mth.sqrt(velocity.y() * velocity.y() + 2 * GRAVITY * drop)) / GRAVITY;
        this.shards.add(new Shard(faces, center, velocity, axis, 3.0F + random.nextFloat() * 6.0F, half, landing, random.nextFloat() * 0.35F));
    }

    /** @param skins 원래 그림에서 깨진 금 그림을 찾는 함수 */
    void draw(float ticks, PoseStack poseStack, MultiBufferSource buffer, int light, Function<ResourceLocation, ResourceLocation> skins) {
        float seconds = ticks / 20.0F;
        for (Shard shard : this.shards) {
            float size = 1.0F - Mth.clamp((seconds - FADE_FROM - shard.fade) / (FADE_TO - FADE_FROM), 0.0F, 1.0F);
            if (size <= 0.01F) continue;
            float flying = Math.min(seconds, shard.landing), after = Math.min(0.35F, Math.max(0.0F, seconds - shard.landing));
            float slide = flying + after * (1.0F - after / 0.7F) * 0.6F;
            float y = seconds < shard.landing ? shard.center.y() + shard.velocity.y() * seconds - GRAVITY / 2 * seconds * seconds
                    : shard.half + Math.max(0.0F, Mth.sin(after / 0.35F * Mth.PI) * 0.08F);
            poseStack.pushPose();
            poseStack.translate(shard.center.x() + shard.velocity.x() * slide, Math.max(shard.half * size, y), shard.center.z() + shard.velocity.z() * slide);
            poseStack.mulPose(new Quaternionf().rotationAxis(shard.spin * (flying + after * 0.5F), shard.axis));
            poseStack.scale(size, size, size);
            poseStack.translate(-shard.center.x(), -shard.center.y(), -shard.center.z());
            shard.faces.forEach((texture, faces) -> {
                ResourceLocation skin = skins.apply(texture);
                VertexConsumer out = buffer.getBuffer(RenderType.entityCutoutNoCull(skin));
                boolean tinted = skin.equals(texture);
                for (float[] face : faces) StatueMesh.draw(face, poseStack.last(), out, light, 1.0F, tinted ? 0.78F : 1.0F, tinted ? 0.25F : 1.0F);
            });
            poseStack.popPose();
        }
    }
}
