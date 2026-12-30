package changmin.changmin_villager_turret.crane.client;

import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 작은 정육면체(칸)로 쌓은 덩어리 하나. 다른 영웅도 함께 씁니다. 겉면만 남기고, 이어진 같은 색 면은 하나로 합쳐 가볍게 그립니다. */
public final class CraneShape {

    private static final Vector3f UP = new Vector3f(0.0F, 1.0F, 0.0F);

    private record Cell(int x, int y, int z) {}

    /** 칸을 쌓는 곳. 같은 자리에 다시 놓으면 색이 바뀝니다. */
    public static final class Cells {

        private final Map<Cell, Integer> at = new HashMap<>();

        public void put(long x, long y, long z, int colour) { this.at.put(new Cell((int) x, (int) y, (int) z), colour); }

        public CraneShape build(double size) { return new CraneShape(this.at, (float) size); }
    }

    /** x y z nx ny nz r g b */
    private static final int STRIDE = 9;
    private final float[] data;

    private CraneShape(Map<Cell, Integer> cells, float size) {
        List<float[]> quads = new ArrayList<>();
        for (int axis = 0; axis < 3; axis++) for (int side = -1; side <= 1; side += 2) faces(cells, axis, side, size, quads);
        this.data = new float[quads.size() * STRIDE * 4];
        for (int i = 0; i < quads.size(); i++) System.arraycopy(quads.get(i), 0, this.data, i * STRIDE * 4, STRIDE * 4);
    }

    private static int[] parts(Cell cell) { return new int[]{cell.x, cell.y, cell.z}; }

    private static void faces(Map<Cell, Integer> cells, int axis, int side, float size, List<float[]> quads) {
        int u = (axis + 1) % 3, v = (axis + 2) % 3;
        Map<Integer, Map<Long, Integer>> layers = new HashMap<>();
        cells.forEach((cell, colour) -> {
            int[] at = parts(cell);
            at[axis] += side;
            if (!cells.containsKey(new Cell(at[0], at[1], at[2]))) layers.computeIfAbsent(at[axis] - side, key -> new HashMap<>()).put(key(at[u], at[v]), colour);
        });
        layers.forEach((depth, faces) -> {
            for (long start : faces.keySet().stream().sorted().toList()) {
                Integer colour = faces.get(start);
                if (colour == null) continue;
                int a = (int) (start >> 32), b = (int) start, wide = 1, tall = 1;
                while (colour.equals(faces.get(key(a, b + tall)))) tall++;
                while (column(faces, a + wide, b, tall, colour)) wide++;
                for (int i = 0; i < wide; i++) for (int j = 0; j < tall; j++) faces.remove(key(a + i, b + j));
                quads.add(quad(axis, side, depth, a, b, wide, tall, colour, size));
            }
        });
    }

    private static long key(int a, int b) { return (long) a << 32 | b & 0xFFFFFFFFL; }

    private static boolean column(Map<Long, Integer> faces, int a, int b, int tall, Integer colour) {
        for (int j = 0; j < tall; j++) if (!colour.equals(faces.get(key(a, b + j)))) return false;
        return true;
    }

    private static float[] quad(int axis, int side, int depth, int a, int b, int wide, int tall, int colour, float size) {
        float[] q = new float[STRIDE * 4];
        for (int n = 0; n < 4; n++) {
            int i = n * STRIDE;
            q[i + axis] = (depth + side * 0.5F) * size;
            q[i + (axis + 1) % 3] = (a - 0.5F + (n == 1 || n == 2 ? wide : 0)) * size;
            q[i + (axis + 2) % 3] = (b - 0.5F + (n > 1 ? tall : 0)) * size;
            q[i + 3 + axis] = side;
            for (int c = 0; c < 3; c++) q[i + 6 + c] = (colour >> 16 - 8 * c & 255) / 255.0F;
        }
        return q;
    }

    /** 지금 자리(pose)에 그립니다. lit이면 면마다 밝기가 달라 덩어리로 보이고, 아니면 고르게 빛납니다. */
    public void draw(PoseStack pose, VertexConsumer out, boolean lit) {
        draw(pose, out, lit, 1.0F, 1.0F, 1.0F);
    }

    public void draw(PoseStack pose, VertexConsumer out, boolean lit, float red, float green, float blue) {
        draw(pose, out, lit, red, green, blue, LightTexture.FULL_BRIGHT);
    }

    /** @param light 둘레의 밝기. 스스로 빛나는 조각이면 FULL_BRIGHT */
    public void draw(PoseStack pose, VertexConsumer out, boolean lit, float red, float green, float blue, int light) {
        float a, b, c, d, e, f, g, h, i, j, k, l;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer m = stack.mallocFloat(16);
            pose.last().pose().get(m); // 세로줄 차례
            a = m.get(0); e = m.get(1); i = m.get(2);
            b = m.get(4); f = m.get(5); j = m.get(6);
            c = m.get(8); g = m.get(9); k = m.get(10);
            d = m.get(12); h = m.get(13); l = m.get(14);
        }
        Vector3f[] turned = new Vector3f[6];
        for (int n = 0; n < 6; n++) {
            float s = n % 2 == 0 ? -1.0F : 1.0F;
            turned[n] = new Vector3f(n / 2 == 0 ? s : 0.0F, n / 2 == 1 ? s : 0.0F, n / 2 == 2 ? s : 0.0F);
            turned[n].mul(pose.last().normal());
            turned[n].normalize();
        }
        for (int at = 0; at < this.data.length; at += STRIDE) {
            float x = this.data[at], y = this.data[at + 1], z = this.data[at + 2];
            Vector3f normal = !lit ? UP : turned[this.data[at + 3] != 0.0F ? this.data[at + 3] > 0.0F ? 1 : 0 : this.data[at + 4] != 0.0F ? this.data[at + 4] > 0.0F ? 3 : 2 : this.data[at + 5] > 0.0F ? 5 : 4];
            out.vertex(a * x + b * y + c * z + d, e * x + f * y + g * z + h, i * x + j * y + k * z + l,
                    this.data[at + 6] * red, this.data[at + 7] * green, this.data[at + 8] * blue, 1.0F, 0.5F, 0.5F,
                    OverlayTexture.NO_OVERLAY, light, normal.x(), normal.y(), normal.z());
        }
    }

    /** 비치는 덩어리로 그립니다. 보는 눈 쪽을 향한 면만 그려서 뒷면이 겹쳐 비치지 않습니다. at은 눈이 원점인 자리로 옮기는 행렬입니다. */
    public void glass(Matrix4f at, VertexConsumer out, float alpha) {
        float a, b, c, d, e, f, g, h, i, j, k, l;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer m = stack.mallocFloat(16);
            at.get(m); // 세로줄 차례
            a = m.get(0); e = m.get(1); i = m.get(2);
            b = m.get(4); f = m.get(5); j = m.get(6);
            c = m.get(8); g = m.get(9); k = m.get(10);
            d = m.get(12); h = m.get(13); l = m.get(14);
        }
        for (int quad = 0; quad < this.data.length; quad += STRIDE * 4) {
            float x = this.data[quad], y = this.data[quad + 1], z = this.data[quad + 2], nx = this.data[quad + 3], ny = this.data[quad + 4], nz = this.data[quad + 5];
            float toward = (a * nx + b * ny + c * nz) * (a * x + b * y + c * z + d) + (e * nx + f * ny + g * nz) * (e * x + f * y + g * z + h) + (i * nx + j * ny + k * nz) * (i * x + j * y + k * z + l);
            if (toward >= 0.0F) continue;
            for (int n = quad; n < quad + STRIDE * 4; n += STRIDE) {
                x = this.data[n];
                y = this.data[n + 1];
                z = this.data[n + 2];
                out.vertex(a * x + b * y + c * z + d, e * x + f * y + g * z + h, i * x + j * y + k * z + l, this.data[n + 6], this.data[n + 7], this.data[n + 8], alpha,
                        0.5F, 0.5F, OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, 0.0F, 1.0F, 0.0F);
            }
        }
    }
}
