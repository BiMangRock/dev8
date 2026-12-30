package changmin.changmin_villager_turret.prism.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.prism.PrismFrame;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix4f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/**
 * 프리즘 마법사의 빛과 유리를 입체로 쌓는 곳. 둥근 빛줄기, 빛 덩이, 고리, 상자를 모아 두었다가 정해진 차례대로 한 번에 그립니다.
 * 받는 자리와 길이는 지금 자리표({@link PrismFrame})의 칸(16칸 = 1블록)이고, 안에서는 눈을 원점으로 한 블록 단위로 셈합니다.
 */
final class PrismInk {

    /** 그리는 차례대로 */
    private enum Layer {
        SOLID("dot", Blend.SOLID), GLASS("dot", Blend.CLEAR), HALO("dot", Blend.LIGHT), FLOW("flow", Blend.CLEAR), CORE("dot", Blend.CLEAR), SHINE("dot", Blend.LIGHT);

        final RenderType type;

        Layer(String texture, Blend blend) {
            this.type = Type.of(texture, blend);
        }
    }

    private enum Blend { SOLID, CLEAR, LIGHT }

    static final int WHITE = 0xFFFFFF;
    static final int[] RAINBOW = {0xFF6A7A, 0xFFA24C, 0xFFE45C, 0x7CF08C, 0x5CC8FF, 0xB48CFF};
    static final int[] GLASS = {0xCCF4FF, 0xFFFFFF, 0x86DCF8};
    private static final double TAU = Math.PI * 2.0D;
    /** 빛의 결 그림(flow.png)에 색이 놓인 차례 */
    private static final int[] FLOW = {0xFF6A7A, 0xFFA24C, 0xFFE45C, 0x7CF08C, 0x5CC8FF, 0xB48CFF, 0xBFF0FF, 0xFFFFFF};
    private static final double[] CAP = {-1.0D, -0.8D, -0.4D, 0.0D};
    /** 상자에 비치는 빛의 방향 */
    private static final Vec3 SUN = new Vec3(0.36D, 0.84D, 0.4D);

    /** 꼭짓점 하나: x y z u v r g b a */
    private static final int CORNER = 9;

    private static final class Quads {
        float[] data = new float[CORNER * 4 * 256];
        int size;

        void put(double x, double y, double z, double u, double v, float r, float g, float b, double a) {
            if (this.size + CORNER > this.data.length) this.data = Arrays.copyOf(this.data, this.data.length * 2);
            float[] d = this.data;
            int i = this.size;
            d[i] = (float) x;
            d[i + 1] = (float) y;
            d[i + 2] = (float) z;
            d[i + 3] = (float) u;
            d[i + 4] = (float) v;
            d[i + 5] = r;
            d[i + 6] = g;
            d[i + 7] = b;
            d[i + 8] = (float) clamp(a);
            this.size += CORNER;
        }
    }

    private final Map<Layer, Quads> layers = new EnumMap<>(Layer.class);
    private final Vec3 camera;
    /** 결이 흐르는 시각(초) */
    private final double time;
    private PrismFrame frame = new PrismFrame(Vec3.ZERO, 0.0D);

    PrismInk(Vec3 camera, double time) {
        this.camera = camera;
        this.time = time;
    }

    void frame(PrismFrame frame) { this.frame = frame; }

    private Vec3 place(Vec3 at) { return this.frame.world(at).subtract(this.camera); }

    private Quads on(Layer layer) { return this.layers.computeIfAbsent(layer, key -> new Quads()); }

    void flush(PoseStack pose, MultiBufferSource.BufferSource buffers) {
        Matrix4f at = pose.last().pose();
        this.layers.forEach((layer, quads) -> {
            if (quads.size == 0) return;
            VertexConsumer out = buffers.getBuffer(layer.type);
            float[] d = quads.data;
            for (int i = 0; i < quads.size; i += CORNER) {
                out.vertex(at, d[i], d[i + 1], d[i + 2]).color(d[i + 5], d[i + 6], d[i + 7], d[i + 8]).uv(d[i + 3], d[i + 4])
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0.0F, 1.0F, 0.0F).endVertex();
            }
            buffers.endBatch(layer.type);
        });
    }

    // ── 빛줄기: 흰 속, 결이 흐르는 겉, 부드러운 번짐 ──

    /** a에서 b로 뻗는 둥근 빛줄기. 양 끝은 둥글게 좁아집니다. */
    void beam(Vec3 a, Vec3 b, double width, int colour, double alpha) {
        Vec3 from = place(a), to = place(b);
        double length = from.distanceTo(to), w = width / 16.0D;
        if (alpha < 0.02D || length < 0.0125D || width < 0.05D) return;
        w = Math.min(w, length * 0.22D) * (1.0D + 0.07D * Math.sin(this.time * 52.0D + from.x * 7.0D));
        Vec3 way = to.subtract(from).scale(1.0D / length), x = side(way), y = way.cross(x);
        boolean fine = width > 3.0D && length > 1.5D;
        double[][] rings = rings(length, w, fine);
        tube(Layer.HALO, rings, from, way, x, y, w * 1.75D, length, w, colour, alpha, fine ? 14 : 8);
        tube(Layer.FLOW, rings, from, way, x, y, w * 0.72D, length, w, colour, alpha, fine ? 12 : 6);
        tube(Layer.CORE, rings, from, way, x, y, w * 0.27D, length, w, colour, alpha, fine ? 8 : 6);
    }

    /** 고리마다 {거리, 굵기}. 굵은 가운데는 가까이에서 봐도 매끄럽게 나눕니다. */
    private static double[][] rings(double length, double w, boolean fine) {
        double head = Math.min(w * 0.7D, length * 0.3D), tip = Math.min(w * 2.6D, length * 0.35D);
        int middle = fine ? (int) Math.max(2.0D, Math.min(10.0D, length)) : 1;
        double[][] rings = new double[CAP.length * 2 + middle - 1][];
        int n = 0;
        for (double z : CAP) rings[n++] = new double[]{(z + 1.0D) * head, Math.sqrt(1.0D - z * z)};
        for (int i = 1; i < middle; i++) rings[n++] = new double[]{head + (length - head - tip) * i / middle, 1.0D};
        for (int i = CAP.length - 1; i >= 0; i--) rings[n++] = new double[]{length - tip * (1.0D - tip(i)), Math.sqrt(1.0D - tip(i))};
        return rings;
    }

    /** 앞 끝에서의 위치(0 시작, 1 끝) */
    private static double tip(int i) { return -CAP[i]; }

    private void tube(Layer layer, double[][] rings, Vec3 from, Vec3 way, Vec3 x, Vec3 y, double radius, double length, double w, int colour, double alpha, int sides) {
        Quads out = on(layer);
        float r = red(colour), g = green(colour), b = blue(colour);
        int palette = layer == Layer.FLOW ? palette(colour) : 0;
        double cell = Math.max(0.45D, w * 16.0D * 0.13D) / 16.0D * 128.0D;
        for (int s = 0; s < sides; s++) {
            double[] c = {Math.cos(s * TAU / sides), Math.cos((s + 1) * TAU / sides)}, k = {Math.sin(s * TAU / sides), Math.sin((s + 1) * TAU / sides)};
            Vec3[] normal = {x.scale(c[0]).add(y.scale(k[0])), x.scale(c[1]).add(y.scale(k[1]))};
            int strip = s * 16 / sides;
            double u0 = (palette * 16 + strip + 0.02D) / 128.0D, u1 = (palette * 16 + strip + 0.98D) / 128.0D, flow = this.time * (150.0D + (strip * 37 % 16) * 6.9D) / 16.0D;
            for (int i = 0; i + 1 < rings.length; i++) {
                Vec3 middle = from.add(way.scale((rings[i][0] + rings[i + 1][0]) * 0.5D)), face = normal[0].add(normal[1]);
                if (middle.add(face.scale(radius * 0.5D)).dot(face) > 0.0D) continue; // 뒷면
                for (int v = 0; v < 4; v++) {
                    double[] ring = rings[v == 0 || v == 3 ? i : i + 1];
                    int edge = v < 2 ? 0 : 1;
                    Vec3 at = from.add(way.scale(ring[0])).add(normal[edge].scale(radius * ring[1]));
                    double facing = Math.max(0.0D, -normal[edge].dot(at) / Math.max(1.0E-6D, at.length()));
                    switch (layer) {
                        case HALO -> out.put(at.x, at.y, at.z, 0.5D, 0.5D, r, g, b, alpha * 0.5D * Math.pow(facing, 2.4D) * smooth(0.0D, w * 1.6D, ring[0]) * smooth(0.0D, w * 2.0D, length - ring[0]));
                        case FLOW -> out.put(at.x, at.y, at.z, edge == 0 ? u0 : u1, (ring[0] - flow) / cell, 1.0F, 1.0F, 1.0F, alpha * smooth(0.02D, 0.5D, facing));
                        default -> {
                            float white = (float) (0.45D + 0.5D * smooth(0.3D, 0.8D, facing));
                            out.put(at.x, at.y, at.z, 0.5D, 0.5D, r + (1.0F - r) * white, g + (1.0F - g) * white, b + (1.0F - b) * white, alpha * smooth(0.0D, 0.35D, facing));
                        }
                    }
                }
            }
        }
    }

    private static int palette(int colour) {
        int best = 0, least = Integer.MAX_VALUE;
        for (int i = 0; i < FLOW.length; i++) {
            int off = 0;
            for (int n = 0; n < 24; n += 8) off += Math.abs((FLOW[i] >> n & 255) - (colour >> n & 255));
            if (off < least) {
                least = off;
                best = i;
            }
        }
        return best;
    }

    // ── 빛 덩이와 고리 ──

    /** 속이 하얗고 가장자리로 갈수록 옅어지는 둥근 빛 */
    void ball(Vec3 centre, double radius, int colour, double alpha) {
        if (radius < 0.1D || alpha < 0.02D) return;
        Vec3 at = place(centre), back = at.normalize(), x = side(back), y = back.cross(x);
        double r = radius / 16.0D;
        double[] steps = {0.0D, 0.3D, 0.5D, 0.7D, 0.87D, 1.0D};
        Quads out = on(Layer.SHINE);
        for (int i = 0; i + 1 < steps.length; i++) for (int s = 0; s < 14; s++) for (int v = 0; v < 4; v++) {
            double far = steps[v == 0 || v == 3 ? i : i + 1], a = (s + (v < 2 ? 0 : 1)) * TAU / 14.0D, f = Math.sqrt(1.0D - far * far), white = smooth(0.8D, 0.96D, f) * 0.8D;
            // 둥근 앞면을 따라 부풀려 땅이나 몸에 닿아도 납작하게 잘리지 않게 합니다
            Vec3 p = at.add(x.scale(Math.cos(a) * far * r)).add(y.scale(Math.sin(a) * far * r)).subtract(back.scale(f * r));
            out.put(p.x, p.y, p.z, 0.5D, 0.5D, mix(red(colour), white), mix(green(colour), white), mix(blue(colour), white), clamp(alpha) * (f * f * f * 0.5D + smooth(0.8D, 0.93D, f) * 0.3D));
        }
    }

    /** to 쪽을 보는 도톰한 고리. fat만큼 앞뒤로 두꺼워집니다. */
    void hoop(Vec3 centre, Vec3 to, double radius, int colour, double alpha, double fat) {
        if (radius < 0.1D || alpha < 0.02D) return;
        Vec3 at = place(centre), way = place(to).subtract(at);
        way = way.lengthSqr() < 1.0E-8D ? new Vec3(0.0D, 1.0D, 0.0D) : way.normalize();
        Vec3 x = side(way), y = way.cross(x);
        double r = radius / 16.0D, thin = r * (radius > 18.0D ? 0.022D : 0.075D);
        int sides = radius > 18.0D ? 32 : 20;
        Quads out = on(Layer.SHINE);
        for (int s = 0; s < sides; s++) {
            Vec3[] out2 = new Vec3[2];
            for (int e = 0; e < 2; e++) out2[e] = x.scale(Math.cos((s + e) * TAU / sides)).add(y.scale(Math.sin((s + e) * TAU / sides)));
            for (int q = 0; q < 4; q++) {
                double[] c = {Math.cos(q * TAU / 4.0D), Math.cos((q + 1) * TAU / 4.0D)}, k = {Math.sin(q * TAU / 4.0D), Math.sin((q + 1) * TAU / 4.0D)};
                Vec3 face = out2[0].scale(c[0] + c[1]).add(way.scale(k[0] + k[1]));
                if (at.add(out2[0].scale(r)).dot(face) > 0.0D) continue;
                for (int v = 0; v < 4; v++) {
                    int e = v < 2 ? 0 : 1, n = v == 0 || v == 3 ? 0 : 1;
                    Vec3 p = at.add(out2[e].scale(r + thin * c[n])).add(way.scale(thin * k[n] * fat));
                    out.put(p.x, p.y, p.z, 0.5D, 0.5D, red(colour), green(colour), blue(colour), alpha);
                }
            }
        }
    }

    // ── 상자 ──

    /** 빛나는 알갱이 하나. x, y, z는 세 모서리의 방향과 길이(칸) */
    void spark(Vec3 centre, Vec3 x, Vec3 y, Vec3 z, int colour) {
        box(Layer.SOLID, centre, x, y, z, colour, 1.0D, 1.0D);
    }

    /** 면마다 밝기가 다른 단단한 상자. glow는 스스로 빛나는 정도(0~1) */
    void solid(Vec3 centre, Vec3 x, Vec3 y, Vec3 z, int colour, double glow) {
        box(Layer.SOLID, centre, x, y, z, colour, 1.0D, glow);
    }

    /** 비치는 유리 상자 */
    void glass(Vec3 centre, Vec3 x, Vec3 y, Vec3 z, int colour, double alpha, double glow) {
        box(Layer.GLASS, centre, x, y, z, colour, alpha, glow);
    }

    private void box(Layer layer, Vec3 centre, Vec3 x, Vec3 y, Vec3 z, int colour, double alpha, double glow) {
        Vec3 at = place(centre);
        Vec3[] half = {this.frame.way(x).scale(0.5D), this.frame.way(y).scale(0.5D), this.frame.way(z).scale(0.5D)};
        Quads out = on(layer);
        for (int axis = 0; axis < 3; axis++) for (int side = -1; side <= 1; side += 2) {
            Vec3 face = half[axis].scale(side), u = half[(axis + 1) % 3], w = half[(axis + 2) % 3], normal = face.normalize();
            if (at.add(face).dot(normal) > 0.0D) continue; // 뒷면
            double shade = glow + (1.0D - glow) * (0.62D + 0.38D * Math.max(-0.4D, normal.dot(SUN)));
            float r = (float) (red(colour) * shade), g = (float) (green(colour) * shade), b = (float) (blue(colour) * shade);
            for (int v = 0; v < 4; v++) {
                Vec3 p = at.add(face).add(u.scale(v == 0 || v == 3 ? -1.0D : 1.0D)).add(w.scale(v < 2 ? -1.0D : 1.0D));
                out.put(p.x, p.y, p.z, 0.5D, 0.5D, r, g, b, alpha);
            }
        }
    }

    // ── 식 ──

    static double clamp(double x) { return Math.min(1.0D, Math.max(0.0D, x)); }
    static double ease(double k) { k = clamp(k); return k * k * (3.0D - 2.0D * k); }
    static double out(double k) { k = 1.0D - clamp(k); return 1.0D - k * k * k; }
    private static double smooth(double a, double b, double x) { return ease((x - a) / (b - a)); }
    private static float mix(float a, double k) { return (float) (a + (1.0D - a) * k); }
    private static float red(int c) { return (c >> 16 & 255) / 255.0F; }
    private static float green(int c) { return (c >> 8 & 255) / 255.0F; }
    private static float blue(int c) { return (c & 255) / 255.0F; }

    /** way에 수직인 옆 방향 */
    static Vec3 side(Vec3 way) {
        Vec3 x = new Vec3(way.z, 0.0D, -way.x);
        return x.lengthSqr() < 1.0E-8D ? new Vec3(1.0D, 0.0D, 0.0D) : x.normalize();
    }

    private static final class Type extends RenderType {

        private Type(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }

        static RenderType of(String name, Blend blend) {
            ResourceLocation texture = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/prism/" + name + ".png");
            return create("changmin_villager_turret_prism_ink", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 65536, false, false,
                    CompositeState.builder()
                            .setShaderState(RENDERTYPE_EYES_SHADER)
                            .setTextureState(new TextureStateShard(texture, false, false))
                            .setTransparencyState(blend == Blend.SOLID ? NO_TRANSPARENCY : blend == Blend.CLEAR ? TRANSLUCENT_TRANSPARENCY : LIGHTNING_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(blend == Blend.SOLID ? COLOR_DEPTH_WRITE : COLOR_WRITE)
                            .createCompositeState(false));
        }
    }
}
