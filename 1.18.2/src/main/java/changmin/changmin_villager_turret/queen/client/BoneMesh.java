package changmin.changmin_villager_turret.queen.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix3f;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import org.lwjgl.system.MemoryStack;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoCube;
import software.bernie.geckolib3.geo.render.built.GeoQuad;
import software.bernie.geckolib3.geo.render.built.GeoVertex;
import software.bernie.geckolib3.util.RenderUtils;

import java.nio.FloatBuffer;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 뼈 하나에 붙은 상자들을 꼭짓점 목록으로 미리 펴 둔 것.
 * 여왕과 마차는 상자가 6천 개라서, 상자마다 행렬을 새로 만드는 기본 방식보다 훨씬 가볍게 그립니다.
 */
public final class BoneMesh {

    /** x y z u v nx ny nz */
    private static final int STRIDE = 8;
    private static final Map<GeoBone, BoneMesh> MESHES = new WeakHashMap<>();

    private final float[] data;

    private BoneMesh(GeoBone bone) {
        int quads = 0;
        for (GeoCube cube : bone.childCubes) for (GeoQuad quad : cube.quads) if (quad != null) quads++;
        this.data = new float[quads * 4 * STRIDE];
        int at = 0;
        PoseStack pose = new PoseStack();
        for (GeoCube cube : bone.childCubes) {
            pose.pushPose();
            RenderUtils.translateToPivotPoint(pose, cube);
            RenderUtils.rotateMatrixAroundCube(pose, cube);
            RenderUtils.translateAwayFromPivotPoint(pose, cube);
            Matrix4f place = pose.last().pose();
            Matrix3f turn = pose.last().normal();
            for (GeoQuad quad : cube.quads) {
                if (quad == null) continue;
                Vector3f normal = quad.normal.copy();
                normal.transform(turn);
                for (GeoVertex vertex : quad.vertices) {
                    Vector4f spot = new Vector4f(vertex.position.x(), vertex.position.y(), vertex.position.z(), 1.0F);
                    spot.transform(place);
                    this.data[at++] = spot.x();
                    this.data[at++] = spot.y();
                    this.data[at++] = spot.z();
                    this.data[at++] = vertex.textureU;
                    this.data[at++] = vertex.textureV;
                    this.data[at++] = normal.x();
                    this.data[at++] = normal.y();
                    this.data[at++] = normal.z();
                }
            }
            pose.popPose();
        }
    }

    public static void clear() {
        MESHES.clear();
    }

    /** 지금 자세(pose)로 이 뼈의 상자들을 그립니다. */
    public static void draw(GeoBone bone, PoseStack pose, VertexConsumer out, int light, int overlay, float red, float green, float blue, float alpha) {
        if (bone.childCubes.isEmpty()) return;
        float[] data = MESHES.computeIfAbsent(bone, BoneMesh::new).data;
        float a, b, c, d, e, f, g, h, i, j, k, l;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer m = stack.mallocFloat(16);
            pose.last().pose().store(m); // 세로줄 차례
            a = m.get(0); e = m.get(1); i = m.get(2);
            b = m.get(4); f = m.get(5); j = m.get(6);
            c = m.get(8); g = m.get(9); k = m.get(10);
            d = m.get(12); h = m.get(13); l = m.get(14);
        }
        Vector3f x = axis(pose, 1.0F, 0.0F, 0.0F), y = axis(pose, 0.0F, 1.0F, 0.0F), z = axis(pose, 0.0F, 0.0F, 1.0F);
        for (int at = 0; at < data.length; at += STRIDE) {
            float px = data[at], py = data[at + 1], pz = data[at + 2], nx = data[at + 5], ny = data[at + 6], nz = data[at + 7];
            out.vertex(a * px + b * py + c * pz + d, e * px + f * py + g * pz + h, i * px + j * py + k * pz + l,
                    red, green, blue, alpha, data[at + 3], data[at + 4], overlay, light,
                    x.x() * nx + y.x() * ny + z.x() * nz, x.y() * nx + y.y() * ny + z.y() * nz, x.z() * nx + y.z() * ny + z.z() * nz);
        }
    }

    private static Vector3f axis(PoseStack pose, float x, float y, float z) {
        Vector3f way = new Vector3f(x, y, z);
        way.transform(pose.last().normal());
        way.normalize();
        return way;
    }
}
