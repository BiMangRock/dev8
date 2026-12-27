package changmin.changmin_villager_turret.combat.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 조합 공격을 그립니다. 두 순간 사이를 이어 자리를 셈하고, 색은 도안의 셰이더와 같은 식을 꼭짓점마다 셈합니다.
 * 뜯겨 사라지는 모양과 얼룩, 불꽃의 결은 combo_paint.png에 미리 그려 둔 것을 입힙니다. 셰이더 묶음을 켜도 똑같이 보입니다.
 */
final class ComboRenderer {

    static final String PREFIX = "combo/";

    static final ResourceLocation PAINT = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/combo_paint.png");
    private static final float WIDTH = 640.0F;
    private static final float HEIGHT = 1024.0F;
    /** 무늬 칸: 64픽셀 무늬를 두 번씩 이어 붙인 것 */
    private static final int CELL = 128;
    private static final float[] CONTRAST = {1.0F, 0.82F, 0.64F, 0.46F};
    private static final int RIGHT = 512;
    private static final int LUMPS = 128;
    private static final int PAINTS = 256;
    private static final int WHITE = 400;

    /** 0.1초에 이보다 멀리(픽셀) 움직였으면 다른 것으로 보고 잇지 않습니다. */
    private static final float JUMP = 26.0F;
    private static final double FAR_DISTANCE = 24.0D;
    private static final float FAR_SMALL = 2.6F;

    private static final int BROKEN = 1;
    private static final int BACK = 2;
    /** 스스로 빛나는 불꽃 색: 불, 독, 치유, 쇳물, 금 */
    private static final int LIT_FLAMES = 0b101111;

    private ComboRenderer() {}

    /** 반투명한 면을 모아 두었다가 나중에 그립니다. */
    private static final class Stash {
        private static final int STRIDE = 10;
        private float[] data = new float[STRIDE * 256];
        private int size;

        void add(float x, float y, float z, float r, float g, float b, float a, float u, float v, int light) {
            if (this.size + STRIDE > this.data.length) this.data = Arrays.copyOf(this.data, this.data.length * 2);
            float[] d = this.data;
            int i = this.size;
            d[i] = x; d[i + 1] = y; d[i + 2] = z;
            d[i + 3] = r; d[i + 4] = g; d[i + 5] = b; d[i + 6] = a;
            d[i + 7] = u; d[i + 8] = v;
            d[i + 9] = light;
            this.size += STRIDE;
        }
    }

    private static final Map<ResourceLocation, Stash> GLASS = new LinkedHashMap<>();
    /** 게임이 음영을 덧칠하지 않게 모든 면에 넘기는 위쪽 방향 */
    private static float ux, uy, uz;

    // 한 번 그리는 동안 함께 쓰는 값
    private static float[] world;
    private static float eyeX, eyeY, eyeZ;
    private static int daylight;

    static void render(String name, float seconds, boolean far, PoseStack stack, MultiBufferSource buffers, int light) {
        ComboFilm film = ComboFilm.get(name);
        if (film == null) return;
        float time = Math.max(0.0F, seconds * film.fps);
        int index = (int) time;
        if (index >= film.frames.length) return;
        ComboFilm.Frame now = film.frames[index];
        ComboFilm.Frame next = index + 1 < film.frames.length ? film.frames[index + 1] : now;
        float k = time - index;

        begin(stack.last().pose(), light);
        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(PAINT));
        for (ComboFilm.Sheet sheet : now.sheets.values()) sheet(film, sheet, next.sheets.get(sheet.id), k, far, solid);
        for (ComboFilm.Flame flame : now.flames.values()) flame(flame, next.flames.get(flame.id), k, far, solid);
        for (ComboFilm.Shard shard : now.shards.values()) shard(film, shard, next.shards.get(shard.id), k, buffers);
        for (ComboFilm.Prop prop : now.props.values()) prop(film, prop, next.props.get(prop.id), k, stack, buffers, light);
    }

    static boolean isFar(double distanceSqr) {
        return distanceSqr > FAR_DISTANCE * FAR_DISTANCE;
    }

    private static void begin(Matrix4f at, int light) {
        world = FxRenderer.affine(at);
        float[] m = world;
        daylight = light;
        float scale = m[1] * m[1] + m[5] * m[5] + m[9] * m[9];
        float length = Mth.sqrt(scale);
        ux = m[1] / length;
        uy = m[5] / length;
        uz = m[9] / length;
        // 카메라가 원점이므로, 도안 쪽에서 본 카메라 자리는 거꾸로 돌려 구합니다
        eyeX = -(m[0] * m[3] + m[4] * m[7] + m[8] * m[11]) / scale;
        eyeY = -(m[1] * m[3] + m[5] * m[7] + m[9] * m[11]) / scale;
        eyeZ = -(m[2] * m[3] + m[6] * m[7] + m[10] * m[11]) / scale;
    }

    private static void vertex(VertexConsumer out, @Nullable Stash glass, float x, float y, float z,
                               float r, float g, float b, float a, float u, float v, int light) {
        float[] m = world;
        float px = m[0] * x + m[1] * y + m[2] * z + m[3];
        float py = m[4] * x + m[5] * y + m[6] * z + m[7];
        float pz = m[8] * x + m[9] * y + m[10] * z + m[11];
        if (glass != null) glass.add(px, py, pz, r, g, b, a, u, v, light);
        else out.vertex(px, py, pz, r, g, b, a, u, v, OverlayTexture.NO_OVERLAY, light, ux, uy, uz);
    }

    /** 0.1초 사이에 너무 멀리 갔으면 잇지 않습니다. */
    private static boolean jumped(int[] a, int[] b) {
        float x = (b[0] - a[0]) * ComboFilm.UNIT, y = (b[1] - a[1]) * ComboFilm.UNIT, z = (b[2] - a[2]) * ComboFilm.UNIT;
        return x * x + y * y + z * z > JUMP * JUMP;
    }

    // ───────────────────── 휘는 면 ─────────────────────

    private static float[] points = new float[0];
    private static float[] normals = new float[0];
    private static float[] colors = new float[0];
    private static float[] extras = new float[0];

    private static void sheet(ComboFilm film, ComboFilm.Sheet sheet, @Nullable ComboFilm.Sheet to, float k, boolean far, VertexConsumer solid) {
        ComboFilm.Style style = film.styles[sheet.style];
        int skipU = far && sheet.nu >= 6 && sheet.nu % 2 == 0 ? 2 : 1;
        int skipV = far && sheet.nv >= 4 && sheet.nv % 2 == 0 ? 2 : 1;
        int nu = sheet.nu / skipU, nv = sheet.nv / skipV, w = nu + 1, count = w * (nv + 1);
        if (points.length < count * 3) {
            points = new float[count * 3];
            normals = new float[count * 3];
            colors = new float[count * 3];
            extras = new float[count * 2];
        }
        int[] a = sheet.at;
        boolean joined = to != null && to.at.length == a.length && to.nu == sheet.nu && !jumped(a, to.at);
        int[] b = joined ? to.at : a;
        int columns = style.loop ? sheet.nu : sheet.nu + 1;
        float[] p = points;
        for (int j = 0, q = 0; j <= nv; j++) {
            for (int i = 0; i <= nu; i++) {
                int from = 3 * (j * skipV * columns + (i * skipU) % columns);
                for (int c = 0; c < 3; c++, q++) p[q] = (a[from + c] + (b[from + c] - a[from + c]) * k) * ComboFilm.UNIT;
            }
        }
        float gone = (joined ? sheet.gone + (to.gone - sheet.gone) * k : sheet.gone) / 200.0F;
        smooth(p, nu, nv, style.loop);
        Stash glass = style.alpha < 1.0F ? GLASS.computeIfAbsent(PAINT, key -> new Stash()) : null;
        cull(style, nu, nv);
        int light = style.bright ? LightTexture.FULL_BRIGHT : daylight;
        if (style.liquid >= 0) liquid(style, nu, nv, glass, solid, light);
        else ramp(style, nu, nv, gone, glass, solid, light);
    }

    /** 이웃한 점으로 꼭짓점마다의 법선을 구합니다. */
    private static void smooth(float[] p, int nu, int nv, boolean loop) {
        int w = nu + 1;
        float[] n = normals;
        for (int j = 0, k = 0; j <= nv; j++) {
            for (int i = 0; i <= nu; i++, k += 3) {
                int l = 3 * (j * w + (i > 0 ? i - 1 : loop ? nu - 1 : 0)), r = 3 * (j * w + (i < nu ? i + 1 : loop ? 1 : nu));
                int d = 3 * (Math.max(0, j - 1) * w + i), e = 3 * (Math.min(nv, j + 1) * w + i);
                float ax = p[r] - p[l], ay = p[r + 1] - p[l + 1], az = p[r + 2] - p[l + 2];
                float bx = p[e] - p[d], by = p[e + 1] - p[d + 1], bz = p[e + 2] - p[d + 2];
                unit(n, k, ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx);
            }
        }
        // 공의 꼭대기처럼 한 줄이 한 점에 모인 곳은 옆줄의 평균을 씁니다
        for (int end = 0; end < 2; end++) {
            int row = end == 0 ? 0 : nv, beside = end == 0 ? 1 : nv - 1, o = 3 * row * w, half = o + 3 * (nu / 2);
            if (Math.abs(p[o] - p[half]) + Math.abs(p[o + 1] - p[half + 1]) + Math.abs(p[o + 2] - p[half + 2]) > 0.02F) continue;
            float x = 0, y = 0, z = 0;
            for (int i = 0; i < nu; i++) {
                int c = 3 * (beside * w + i);
                x += n[c];
                y += n[c + 1];
                z += n[c + 2];
            }
            for (int i = 0; i <= nu; i++) unit(n, o + 3 * i, x, y, z);
        }
    }

    private static void unit(float[] out, int at, float x, float y, float z) {
        float length = Mth.sqrt(x * x + y * y + z * z);
        if (length < 1.0E-6F) {
            out[at] = 0;
            out[at + 1] = 1;
            out[at + 2] = 0;
        } else {
            out[at] = x / length;
            out[at + 1] = y / length;
            out[at + 2] = z / length;
        }
    }

    private static final float[] face = new float[4];

    /** 카메라를 보는 쪽으로 뒤집은 법선과, 시선과의 각도(1이면 정면) */
    private static float[] facing(float x, float y, float z, float nx, float ny, float nz) {
        float vx = eyeX - x, vy = eyeY - y, vz = eyeZ - z;
        float length = Mth.sqrt(vx * vx + vy * vy + vz * vz);
        float dot = (nx * vx + ny * vy + nz * vz) / Math.max(1.0E-4F, length);
        float flip = dot < 0 ? -1 : 1;
        face[0] = nx * flip;
        face[1] = ny * flip;
        face[2] = nz * flip;
        face[3] = dot * flip;
        return face;
    }

    private static boolean[] unseen = new boolean[0];

    /** 한쪽 면만 그리기로 한 면에서 반대쪽을 보이는 네모를 뺍니다. 번개의 푸른 테두리가 이렇게 그려집니다. */
    private static void cull(ComboFilm.Style style, int nu, int nv) {
        if (unseen.length < nu * nv) unseen = new boolean[nu * nv];
        if (style.side == 0) {
            Arrays.fill(unseen, 0, nu * nv, false);
            return;
        }
        float[] p = points;
        int w = nu + 1;
        for (int j = 0, q = 0; j < nv; j++) {
            for (int i = 0; i < nu; i++, q++) {
                int a = 3 * (j * w + i), b = a + 3, c = a + 3 * w + 3, d = a + 3 * w;
                // 두 대각선의 곱이 네모의 앞쪽입니다
                float ax = p[c] - p[a], ay = p[c + 1] - p[a + 1], az = p[c + 2] - p[a + 2], bx = p[d] - p[b], by = p[d + 1] - p[b + 1], bz = p[d + 2] - p[b + 2];
                float dot = (ay * bz - az * by) * (eyeX - p[a]) + (az * bx - ax * bz) * (eyeY - p[a + 1]) + (ax * by - ay * bx) * (eyeZ - p[a + 2]);
                unseen[q] = style.side == 1 ? dot < 0 : dot > 0;
            }
        }
    }

    /** 물, 젤리 같은 매끈한 것 */
    private static void liquid(ComboFilm.Style style, int nu, int nv, @Nullable Stash glass, VertexConsumer solid, int light) {
        float[] deep = style.liquidColor[0], shallow = style.liquidColor[1], p = points, n = normals, c = colors, e = extras;
        int count = (nu + 1) * (nv + 1);
        for (int i = 0; i < count; i++) {
            int o = i * 3;
            float[] f = facing(p[o], p[o + 1], p[o + 2], n[o], n[o + 1], n[o + 2]);
            float lit = f[0] * -0.35F + f[1] * 0.8F + f[2] * 0.48F;
            if (style.matte) {
                // 그림에 7단계 띠가 있어서 자리만 고르면 색이 또렷하게 끊깁니다
                e[i * 2] = Mth.clamp(0.46F + 0.6F * lit, 0.0F, 0.99F);
                e[i * 2 + 1] = style.alpha;
                continue;
            }
            float vx = eyeX - p[o], vy = eyeY - p[o + 1], vz = eyeZ - p[o + 2];
            float length = Math.max(1.0E-4F, Mth.sqrt(vx * vx + vy * vy + vz * vz));
            float rx = 2.0F * f[3] * f[0] - vx / length, ry = 2.0F * f[3] * f[1] - vy / length, rz = 2.0F * f[3] * f[2] - vz / length;
            float edge = (float) Math.pow(1.0F - Mth.clamp(f[3], 0.0F, 1.0F), 2.6D);
            float sky = ry > 0 ? step(ry / 0.75F) : step(-ry / 0.5F);
            float shine = Math.max(rx * -0.427F + ry * 0.794F + rz * 0.468F, rx * 0.62F + ry * 0.723F + rz * 0.392F - 0.03F);
            shine = Mth.clamp((shine - 0.9F) / 0.075F, 0.0F, 1.0F);
            float mix = Mth.clamp(0.5F + 0.62F * lit, 0.0F, 1.0F), reflect = Math.min(1.0F, 0.14F + 0.7F * edge);
            for (int j = 0; j < 3; j++) {
                float base = deep[j] + (shallow[j] - deep[j]) * mix;
                float high = j == 0 ? 0.86F : j == 1 ? 0.95F : 1.0F, top = j == 0 ? 0.36F : j == 1 ? 0.66F : 0.96F, low = j == 0 ? 0.6F : j == 1 ? 0.8F : 0.9F;
                float s = ry > 0 ? high + (top - high) * sky : low + (deep[j] - low) * sky;
                s *= 0.75F + 0.25F * 1.3F * shallow[j];
                float color = base + (s - base) * reflect;
                c[o + j] = Mth.clamp(color + (1.0F - color) * shine, 0.0F, 1.0F);
            }
            e[i * 2] = 0.0F;
            e[i * 2 + 1] = glass == null ? 1.0F : Mth.clamp(style.alpha + 0.45F * edge + shine, 0.0F, 1.0F);
        }
        float row = (PAINTS + style.liquid * 4 + 2) / HEIGHT, white = (WHITE + 8) / HEIGHT;
        int w = nu + 1;
        for (int j = 0; j < nv; j++) {
            for (int i = 0; i < nu; i++) {
                if (unseen[j * nu + i]) continue;
                int q = j * w + i;
                if (style.matte) {
                    float shade = 0;
                    if (style.facet) shade = (e[q * 2] + e[(q + 1) * 2] + e[(q + w) * 2] + e[(q + w + 1) * 2]) / 4.0F;
                    for (int s = 0; s < 4; s++) {
                        int v = corner(q, w, s), o = v * 3;
                        float u = (RIGHT + 1 + (style.facet ? shade : e[v * 2]) * 110.0F) / WIDTH;
                        vertex(solid, glass, p[o], p[o + 1], p[o + 2], 1, 1, 1, style.alpha, u, row, light);
                    }
                } else {
                    for (int s = 0; s < 4; s++) {
                        int v = corner(q, w, s), o = v * 3;
                        vertex(solid, glass, p[o], p[o + 1], p[o + 2], c[o], c[o + 1], c[o + 2], e[v * 2 + 1], (RIGHT + 8) / WIDTH, white, light);
                    }
                }
                FxRenderer.quads++;
            }
        }
    }

    private static int corner(int q, int w, int s) {
        return s == 0 ? q : s == 1 ? q + 1 : s == 2 ? q + w + 1 : q + w;
    }

    private static float step(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    private static float side(float x, float fade) {
        return fade <= 0.0F ? 1.0F : Mth.clamp(x / fade, 0.0F, 1.0F);
    }

    /** 연기, 김, 번개처럼 무늬대로 뜯겨 나가는 것 */
    private static void ramp(ComboFilm.Style style, int nu, int nv, float gone, @Nullable Stash glass, VertexConsumer solid, int light) {
        float[] p = points, n = normals, c = colors, e = extras, tone = style.tone, fade = style.fade;
        int w = nu + 1;
        float spread = Math.abs(tone[2]) * 0.5F;
        boolean folded = style.loop && style.dotsU < 48;
        for (int j = 0; j <= nv; j++) {
            for (int i = 0; i <= nu; i++) {
                int v = j * w + i, o = v * 3;
                float cu = i / (float) nu, cv = j / (float) nv;
                float[] f = facing(p[o], p[o + 1], p[o + 2], n[o], n[o + 1], n[o + 2]);
                float light01 = (f[0] * 0.25F + f[1] * 0.86F + f[2] * 0.44F) * 0.5F + 0.5F;
                float t = tone[0] + tone[1] * light01 + tone[3] * cv;
                e[v * 2] = t;
                float edge = 1.0F - f[3];
                float left = Math.min(Math.min(side(cu, fade[0]), side(1.0F - cu, fade[1])), Math.min(side(cv, fade[2]), side(1.0F - cv, fade[3])));
                e[v * 2 + 1] = (1.0F + style.solid) * (left - gone) - style.feather * edge * edge;
                pick(style.ramp, t + spread, c, o);
            }
        }
        // 무늬의 점 하나가 도안에서 정한 크기가 되게 합니다. 둥근 것은 이음매가 안 보이게 접습니다
        float du = Math.min(style.dotsU, 64 * nu) / (float) nu * (folded ? 2.0F : 1.0F), dv = Math.min(style.dotsV, 64 * nv) / (float) nv;
        for (int j = 0; j < nv; j++) {
            for (int i = 0; i < nu; i++) {
                if (unseen[j * nu + i]) continue;
                int q = j * w + i;
                int[] at = corners;
                float t = 0;
                for (int s = 0; s < 4; s++) {
                    at[s] = corner(q, w, s);
                    t += e[at[s] * 2] / 4.0F;
                }
                float left = (e[at[0] * 2 + 1] + e[at[1] * 2 + 1] + e[at[2] * 2 + 1] + e[at[3] * 2 + 1]) / 4.0F;
                int level = Mth.ceil(left * 8.0F) - 1;
                if (level < 0) continue;
                level = Math.min(7, level);
                float bright = lum(style.ramp, t + spread), dark = lum(style.ramp, t - spread);
                float ratio = bright <= 0 ? 1 : dark / bright;
                int contrast = ratio > 0.91F ? 0 : ratio > 0.73F ? 1 : ratio > 0.55F ? 2 : 3;
                float u0, u1;
                if (folded) {
                    u0 = fold(i, nu) * du;
                    u1 = fold(i + 1, nu) * du;
                } else {
                    u0 = i * du;
                    u1 = u0 + du;
                }
                float base = (float) Math.floor(Math.min(u0, u1) / 64.0F) * 64.0F;
                u0 -= base;
                u1 -= base;
                float v0 = j * dv % 64.0F, v1 = v0 + dv;
                float cell = contrast * CELL, row = level * CELL;
                for (int s = 0; s < 4; s++) {
                    int o = at[s] * 3;
                    int color = style.facet ? at[0] * 3 : o;
                    vertex(solid, glass, p[o], p[o + 1], p[o + 2], c[color], c[color + 1], c[color + 2], style.alpha,
                            (cell + (s == 1 || s == 2 ? u1 : u0)) / WIDTH, (row + (s >= 2 ? v1 : v0)) / HEIGHT, light);
                }
                FxRenderer.quads++;
            }
        }
    }

    private static final int[] corners = new int[4];

    private static float fold(int i, int nu) {
        return Math.abs(i - nu * 0.5F);
    }

    private static void pick(float[][] ramp, float t, float[] out, int at) {
        float x = Mth.clamp(t - 0.5F, 0.0F, ramp.length - 1);
        int i = Math.min((int) x, ramp.length - 1), j = Math.min(i + 1, ramp.length - 1);
        for (int c = 0; c < 3; c++) out[at + c] = ramp[i][c] + (ramp[j][c] - ramp[i][c]) * (x - i);
    }

    private static final float[] tint = new float[3];

    private static float lum(float[][] ramp, float t) {
        pick(ramp, t, tint, 0);
        return tint[0] * 0.3F + tint[1] * 0.55F + tint[2] * 0.15F;
    }

    // ───────────────────── 불꽃 상자 ─────────────────────

    /** 여섯 면: 바라보는 축과 방향 */
    private static final int[][] FACES = {{0, 1}, {0, -1}, {1, 1}, {1, -1}, {2, 1}, {2, -1}};

    private static void flame(ComboFilm.Flame flame, @Nullable ComboFilm.Flame to, float k, boolean far, VertexConsumer out) {
        float[] m = new float[10];
        boolean joined = to != null && to.kind == flame.kind && !jumped(flame.at, to.at);
        for (int i = 0; i < 10; i++) m[i] = (joined ? flame.at[i] + (to.at[i] - flame.at[i]) * k : flame.at[i]) * ComboFilm.UNIT;
        float lx = Mth.sqrt(m[3] * m[3] + m[4] * m[4] + m[5] * m[5]), ly = Mth.sqrt(m[6] * m[6] + m[7] * m[7] + m[8] * m[8]), lz = m[9];
        if (lx < 0.05F || ly < 0.05F || lz < 0.05F || far && Math.max(lx, Math.max(ly, lz)) < FAR_SMALL) return;
        float[] axis = {m[3] / lx, m[4] / lx, m[5] / lx, m[6] / ly, m[7] / ly, m[8] / ly, 0, 0, 0};
        axis[6] = axis[1] * axis[5] - axis[2] * axis[4];
        axis[7] = axis[2] * axis[3] - axis[0] * axis[5];
        axis[8] = axis[0] * axis[4] - axis[1] * axis[3];
        float[] size = {lx, ly, lz};
        int palette = flame.kind & 15;
        boolean flowing = (flame.kind & 16) != 0;
        int light = (LIT_FLAMES >> palette & 1) != 0 ? LightTexture.FULL_BRIGHT : daylight;
        float from = flame.from / 16.0F, to16 = flame.to / 16.0F, wide = Math.max(ly, lz);
        for (int[] f : FACES) {
            int a = f[0], b = (a + 1) % 3, c = (a + 2) % 3;
            float half = size[a] * 0.5F * f[1];
            float nx = axis[a * 3] * f[1], ny = axis[a * 3 + 1] * f[1], nz = axis[a * 3 + 2] * f[1];
            float x = m[0] + axis[a * 3] * half, y = m[1] + axis[a * 3 + 1] * half, z = m[2] + axis[a * 3 + 2] * half;
            if ((eyeX - x) * nx + (eyeY - y) * ny + (eyeZ - z) * nz <= 0.0F) continue;
            float level = 0;
            if (!flowing) level = Mth.clamp((float) Math.floor(from + 1.25F * ny + 0.55F * nx + 0.3F * nz), 0.0F, 6.0F);
            for (int s = 0; s < 4; s++) {
                float sb = s == 1 || s == 2 ? 0.5F : -0.5F, sc = s >= 2 ? 0.5F : -0.5F;
                float pb = sb * size[b], pc = sc * size[c];
                float u, v;
                if (flowing) {
                    float along = b == 0 ? sb + 0.5F : c == 0 ? sc + 0.5F : f[1] > 0 ? 1.0F : 0.0F;
                    float across = b == 0 ? pc : pb; // 길이 축과 직각인 쪽
                    float heat = from + (to16 - from) * along - (f[1] < 0 && a != 0 ? 0.5F : 0.0F);
                    u = RIGHT + Mth.clamp((8.0F - heat) * 12.8F, 0.5F, 127.5F);
                    v = palette * 16 + 8 + Mth.clamp(across / wide, -0.5F, 0.5F) * 15.0F;
                } else {
                    float detail = flame.to / 16.0F;
                    u = RIGHT + level * 16 + 8 + Mth.clamp(pb * detail, -7.9F, 7.9F);
                    v = LUMPS + palette * 16 + 8 + Mth.clamp(pc * detail, -7.9F, 7.9F);
                }
                vertex(out, null, x + axis[b * 3] * pb + axis[c * 3] * pc, y + axis[b * 3 + 1] * pb + axis[c * 3 + 1] * pc,
                        z + axis[b * 3 + 2] * pb + axis[c * 3 + 2] * pc, 1, 1, 1, 1, u / WIDTH, v / HEIGHT, light);
            }
            FxRenderer.quads++;
        }
    }

    // ───────────────────── 얼음 조각 ─────────────────────

    private static void shard(ComboFilm film, ComboFilm.Shard shard, @Nullable ComboFilm.Shard to, float k, MultiBufferSource buffers) {
        ComboFilm.Mesh mesh = film.meshes[shard.mesh];
        int[] a = shard.at;
        float[] m = new float[10];
        boolean joined = to != null && to.mesh == shard.mesh && !jumped(a, to.at);
        float same = joined && (long) a[3] * to.at[3] + (long) a[4] * to.at[4] + (long) a[5] * to.at[5] + (long) a[6] * to.at[6] < 0 ? -1 : 1;
        for (int i = 0; i < 10; i++) {
            float b = joined ? to.at[i] * (i > 2 && i < 7 ? same : 1) : a[i];
            m[i] = (a[i] + (b - a[i]) * k) / (i < 3 ? 16.0F : i < 7 ? 1000.0F : 200.0F);
        }
        float length = Mth.sqrt(m[3] * m[3] + m[4] * m[4] + m[5] * m[5] + m[6] * m[6]);
        if (length < 1.0E-3F || m[7] * m[8] * m[9] < 1.0E-6F) return;
        float x = m[3] / length, y = m[4] / length, z = m[5] / length, w = m[6] / length;
        float[] r = {
                1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w),
                2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w),
                2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)};
        boolean broken = (shard.flags & BROKEN) != 0, back = (shard.flags & BACK) != 0;
        Stash glass = broken ? null : GLASS.computeIfAbsent(mesh.texture(), key -> new Stash());
        VertexConsumer out = broken ? buffers.getBuffer(RenderType.entityCutoutNoCull(mesh.texture())) : null;
        float[] v = mesh.points(), p = new float[9];
        for (int i = 0; i < v.length; i += 15) {
            for (int s = 0; s < 3; s++) {
                float px = v[i + s * 5] * m[7], py = v[i + s * 5 + 1] * m[8], pz = v[i + s * 5 + 2] * m[9];
                p[s * 3] = r[0] * px + r[1] * py + r[2] * pz + m[0];
                p[s * 3 + 1] = r[3] * px + r[4] * py + r[5] * pz + m[1];
                p[s * 3 + 2] = r[6] * px + r[7] * py + r[8] * pz + m[2];
            }
            float ax = p[3] - p[0], ay = p[4] - p[1], az = p[5] - p[2], bx = p[6] - p[0], by = p[7] - p[1], bz = p[8] - p[2];
            float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
            boolean seen = nx * (eyeX - p[0]) + ny * (eyeY - p[1]) + nz * (eyeZ - p[2]) > 0.0F;
            if (seen == back) continue;
            float n = Math.max(1.0E-6F, Mth.sqrt(nx * nx + ny * ny + nz * nz));
            float shade = Mth.clamp((0.74F + 0.4F * (nx * -0.35F + ny * 0.8F + nz * 0.48F) / n) * shard.shade / 100.0F, 0.0F, 1.0F);
            for (int s = 0; s < 4; s++) {
                int c = Math.min(s, 2);
                vertex(out, glass, p[c * 3], p[c * 3 + 1], p[c * 3 + 2], shade, shade, shade, 1.0F, v[i + c * 5 + 3], v[i + c * 5 + 4], daylight);
            }
            FxRenderer.quads++;
        }
    }

    // ───────────────────── 상자 모델 ─────────────────────

    private static void prop(ComboFilm film, ComboFilm.Prop prop, @Nullable ComboFilm.Prop to, float k, PoseStack stack, MultiBufferSource buffers, int light) {
        BoxModel model = BoxModel.get(film.models[prop.model]);
        if (model.takes.isEmpty()) return;
        String clip = film.clips[prop.clip];
        if (!model.takes.containsKey(clip)) clip = model.takes.containsKey("play") ? "play" : model.takes.keySet().iterator().next();
        int[] a = prop.at;
        float[] m = new float[9];
        boolean joined = to != null && to.model == prop.model && !jumped(a, to.at);
        for (int i = 0; i < 9; i++) {
            float per = i < 3 ? 16.0F : i < 6 ? 500.0F : i < 8 ? 200.0F : 100.0F;
            float value = a[i] / per, step = joined ? to.at[i] / per - value : 0.0F;
            if (i > 2 && i < 6) step -= Math.round(step / Mth.TWO_PI) * Mth.TWO_PI;
            // 되돌아간 시각은 동작이 되풀이된 것입니다
            if (i == 8 && (step < 0 || step > 0.5F)) step = joined ? 0.1F : 0.0F;
            m[i] = value + step * k;
        }
        if (m[6] < 0.002F) return;
        stack.pushPose();
        stack.translate(m[0], m[1], m[2]);
        stack.mulPose(new Quaternion(Vector3f.YP, m[3], false));
        stack.mulPose(new Quaternion(Vector3f.XP, m[5], false));
        stack.mulPose(new Quaternion(Vector3f.ZP, m[4], false));
        stack.scale(m[7] > 0 ? m[7] : m[6], m[6], m[6]);
        model.hide(null);
        FxRenderer.draw(model, clip, Math.max(0.0F, m[8]), stack.last().pose(), buffers, light);
        stack.popPose();
    }

    // ───────────────────── 반투명 ─────────────────────

    static void drawGlass(MultiBufferSource.BufferSource buffers) {
        if (GLASS.isEmpty()) return;
        for (Map.Entry<ResourceLocation, Stash> entry : GLASS.entrySet()) {
            Stash stash = entry.getValue();
            if (stash.size == 0) continue;
            RenderType type = FxRenderer.glass(entry.getKey());
            VertexConsumer out = buffers.getBuffer(type);
            float[] d = stash.data;
            for (int i = 0; i < stash.size; i += Stash.STRIDE) {
                out.vertex(d[i], d[i + 1], d[i + 2], d[i + 3], d[i + 4], d[i + 5], d[i + 6], d[i + 7], d[i + 8],
                        OverlayTexture.NO_OVERLAY, (int) d[i + 9], ux, uy, uz);
            }
            buffers.endBatch(type);
            stash.size = 0;
        }
    }
}
