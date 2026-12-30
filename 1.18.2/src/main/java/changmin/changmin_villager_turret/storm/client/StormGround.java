package changmin.changmin_villager_turret.storm.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 낙뢰와 철골렘의 주먹에 파이고 들린 땅. 진짜 블록은 그대로 두고 화면에서만 바꿉니다.
 * 파인 칸은 땅의 깊이를 지워 구멍을 내고, 그 안에 흙벽과 바닥을 1/8블록 기둥으로 그립니다. 무늬는 밟고 있는 블록에서 가져옵니다.
 */
final class StormGround {

    private static final int CELLS = Crater.CELLS;
    private static final float CELL = 1.0F / CELLS;
    /** 한 번에 다루는 땅의 폭(칸). 이보다 멀리 떨어진 구덩이는 따로 그립니다. */
    private static final int MOST = 288;
    private static final float[] FACE = {0.84F, 0.56F, 0.62F, 0.78F};
    /** 땅이 살짝 출렁일 때의 낮은 턱. 어두우면 줄무늬로 보입니다. */
    private static final float[] SOFT = {0.95F, 0.82F, 0.84F, 0.92F};

    /** 구덩이를 낼 수 있는 블록 기둥. same은 이웃 블록과 높이가 같은지(+z, -z, +x, -x) */
    private record Surface(int y, TextureAtlasSprite top, int topColor, TextureAtlasSprite inner, TextureAtlasSprite deep, int light, boolean[] same) {}

    /** 구덩이 하나. x z는 칸 번호 */
    private record Pit(Crater shape, int x, int z, int y, double age) {}

    private final Map<Long, Surface> surfaces = new HashMap<>();
    private final List<Pit> pits = new ArrayList<>();
    private float[] high = new float[0], dug = new float[0], burnt = new float[0], hot = new float[0];
    private boolean[] seen = new boolean[0];
    private int x0, z0, w, d;

    void clear() {
        this.pits.clear();
        this.w = this.d = 0;
    }

    /** 블록이 바뀌었을 수 있으므로 가끔 다시 봅니다. */
    void forget() {
        this.surfaces.clear();
    }

    void add(Crater shape, Vec3 at, double age) {
        this.pits.add(new Pit(shape, (int) Math.floor(at.x * CELLS), (int) Math.floor(at.z * CELLS), Mth.floor(at.y - 0.01D), age));
    }

    /** 이 자리의 땅이 얼마나 솟거나 꺼졌는지(블록) */
    float height(double x, double z) {
        int cx = (int) Math.floor(x * CELLS) - this.x0, cz = (int) Math.floor(z * CELLS) - this.z0;
        return cx < 0 || cz < 0 || cx >= this.w || cz >= this.d ? 0.0F : this.high[cz * this.w + cx];
    }

    /** 땅 높이가 y인 곳에 선 몸이 내려가야 할 깊이 */
    float sink(double x, double y, double z) {
        if (this.w == 0) return 0.0F;
        Surface surface = this.surfaces.get(BlockPos.asLong(Mth.floor(x), 0, Mth.floor(z)));
        if (surface == null || Math.abs(y - surface.y - 1.0D) > 0.6D) return 0.0F;
        float sum = 0.0F;
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) sum += Math.max(-0.5F, this.height(x + i * 0.2D, z + j * 0.2D));
        return sum / 9.0F;
    }

    // ───────────────────── 재기 ─────────────────────

    void measure(ClientLevel level) {
        this.w = this.d = 0;
        if (this.pits.isEmpty()) return;
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int i = 0; i < this.pits.size(); i++) {
            Pit pit = this.pits.get(i);
            int a = Math.min(minX, pit.x - pit.shape.half - 1), b = Math.min(minZ, pit.z - pit.shape.half - 1), c = Math.max(maxX, pit.x + pit.shape.half + 1), e = Math.max(maxZ, pit.z + pit.shape.half + 1);
            if (c - a > MOST || e - b > MOST) {
                this.pits.remove(i--);
                continue;
            }
            minX = a;
            minZ = b;
            maxX = c;
            maxZ = e;
        }
        this.x0 = minX;
        this.z0 = minZ;
        this.w = maxX - minX;
        this.d = maxZ - minZ;
        int size = this.w * this.d;
        if (this.high.length < size) {
            this.high = new float[size];
            this.dug = new float[size];
            this.burnt = new float[size];
            this.hot = new float[size];
            this.seen = new boolean[size];
        } else {
            Arrays.fill(this.high, 0, size, 0.0F);
            Arrays.fill(this.dug, 0, size, 0.0F);
            Arrays.fill(this.burnt, 0, size, 0.0F);
            Arrays.fill(this.hot, 0, size, 0.0F);
            Arrays.fill(this.seen, 0, size, false);
        }
        for (Pit pit : this.pits) {
            Crater shape = pit.shape;
            for (int k = 0; k < shape.side * shape.side; k++) {
                shape.measure(k, pit.age);
                if (shape.h == 0.0F && shape.burnt < 0.03F) continue;
                int cx = pit.x + k % shape.side - shape.half, cz = pit.z + k / shape.side - shape.half;
                Surface surface = this.surface(level, Math.floorDiv(cx, CELLS), Math.floorDiv(cz, CELLS), pit.y);
                if (surface == null) continue;
                float h = shape.h;
                // 높이가 다른 땅과 맞닿은 칸은 파지 않습니다. 파면 옆 블록의 빈 속이 보입니다.
                if (h < 0.0F && atStep(surface, Math.floorMod(cx, CELLS), Math.floorMod(cz, CELLS))) h = 0.0F;
                int i = (cz - this.z0) * this.w + cx - this.x0;
                float old = this.high[i];
                this.high[i] = !this.seen[i] ? h : old < 0.0F || h < 0.0F ? Math.min(old, h) : Math.max(old, h);
                this.seen[i] = true;
                if (this.high[i] < 0.0F || this.dug[i] == 0.0F) this.dug[i] = Math.max(this.dug[i], h == 0.0F ? 0.0F : shape.dig);
                this.burnt[i] = Math.max(this.burnt[i], shape.burnt);
                this.hot[i] = Math.max(this.hot[i], shape.hot);
            }
        }
    }

    private static boolean atStep(Surface s, int x, int z) {
        return z == CELLS - 1 && !s.same[0] || z == 0 && !s.same[1] || x == CELLS - 1 && !s.same[2] || x == 0 && !s.same[3];
    }

    private Surface surface(ClientLevel level, int x, int z, int near) {
        long key = BlockPos.asLong(x, 0, z);
        if (this.surfaces.containsKey(key)) return this.surfaces.get(key);
        Surface surface = null;
        int y = top(level, x, z, near);
        if (y != Integer.MIN_VALUE) {
            Minecraft minecraft = Minecraft.getInstance();
            BlockPos pos = new BlockPos(x, y, z);
            BlockState state = level.getBlockState(pos);
            BakedModel model = minecraft.getBlockRenderer().getBlockModel(state);
            List<BakedQuad> up = model.getQuads(state, Direction.UP, new Random(0L)), down = model.getQuads(state, Direction.DOWN, new Random(0L));
            if (!up.isEmpty()) {
                BakedQuad quad = up.get(0);
                int color = quad.isTinted() ? minecraft.getBlockColors().getColor(state, level, pos, quad.getTintIndex()) : 0xFFFFFF;
                TextureAtlasSprite inner = down.isEmpty() ? quad.getSprite() : down.get(0).getSprite();
                boolean soil = inner.getName().getPath().equals("block/dirt");
                boolean[] same = {top(level, x, z + 1, y) == y, top(level, x, z - 1, y) == y, top(level, x + 1, z, y) == y, top(level, x - 1, z, y) == y};
                surface = new Surface(y, quad.getSprite(), color, inner, soil ? sprite("block/stone") : inner, LevelRenderer.getLightColor(level, pos.above()), same);
            }
        }
        this.surfaces.put(key, surface);
        return surface;
    }

    /** 위가 트인 온전한 블록의 높이. 없으면 가장 작은 수 */
    private static int top(ClientLevel level, int x, int z, int near) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = near + 1; y >= near - 1; y--) {
            BlockState state = level.getBlockState(pos.set(x, y, z));
            if (state.isAir() || !state.isCollisionShapeFullBlock(level, pos) || state.getRenderShape() != RenderShape.MODEL || !state.canOcclude()) continue;
            BlockState above = level.getBlockState(pos.move(0, 1, 0));
            return above.getCollisionShape(level, pos).isEmpty() && above.getFluidState().isEmpty() ? y : Integer.MIN_VALUE;
        }
        return Integer.MIN_VALUE;
    }

    static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(new ResourceLocation(name));
    }

    // ───────────────────── 구멍 내기 ─────────────────────

    boolean isEmpty() {
        return this.w == 0;
    }

    /** 보이는 땅 위의 파인 칸에만 표시하고, 그 자리의 깊이를 가장 먼 값으로 되돌립니다. */
    void punch(PoseStack stack, Vec3 eye) {
        RenderSystem.clearStencil(0);
        RenderSystem.stencilMask(0xFF);
        RenderSystem.clear(GL11.GL_STENCIL_BUFFER_BIT, Minecraft.ON_OSX);
        GL11.glEnable(GL11.GL_STENCIL_TEST);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.disableTexture();
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.depthMask(false);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.stencilFunc(GL11.GL_ALWAYS, 1, 0xFF);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
        this.mouths(stack, eye);

        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        RenderSystem.stencilFunc(GL11.GL_EQUAL, 1, 0xFF);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        GL11.glDepthRange(1.0D, 1.0D);
        this.mouths(stack, eye);
        GL11.glDepthRange(0.0D, 1.0D);

        GL11.glDisable(GL11.GL_STENCIL_TEST);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.enableTexture();
        RenderSystem.enableCull();
    }

    private void mouths(PoseStack stack, Vec3 eye) {
        RenderSystem.setShader(GameRenderer::getPositionShader);
        BufferBuilder out = Tesselator.getInstance().getBuilder();
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        for (int r = 0; r < this.d; r++) {
            for (int c = 0; c < this.w; c++) {
                if (this.high[r * this.w + c] >= 0.0F) continue;
                int block = Math.floorDiv(c + this.x0, CELLS), end = c + 1;
                while (end < this.w && this.high[r * this.w + end] < 0.0F && Math.floorDiv(end + this.x0, CELLS) == block) end++;
                Surface surface = this.at(c, r);
                if (surface != null) {
                    // 땅의 면과 겹쳐 깜박이지 않을 만큼만 띄웁니다
                    float y = (float) (surface.y + 1.014D - eye.y), a = this.worldX(c, eye), b = this.worldX(end, eye), e = this.worldZ(r, eye), f = this.worldZ(r + 1, eye);
                    out.vertex(stack.last().pose(), a, y, e).endVertex();
                    out.vertex(stack.last().pose(), b, y, e).endVertex();
                    out.vertex(stack.last().pose(), b, y, f).endVertex();
                    out.vertex(stack.last().pose(), a, y, f).endVertex();
                }
                c = end - 1;
            }
        }
        Tesselator.getInstance().end();
    }

    private Surface at(int c, int r) {
        return this.surfaces.get(BlockPos.asLong(Math.floorDiv(c + this.x0, CELLS), 0, Math.floorDiv(r + this.z0, CELLS)));
    }

    private float worldX(int c, Vec3 eye) {
        return (float) ((double) (c + this.x0) / CELLS - eye.x);
    }

    private float worldZ(int r, Vec3 eye) {
        return (float) ((double) (r + this.z0) / CELLS - eye.z);
    }

    // ───────────────────── 기둥 그리기 ─────────────────────

    /** flash는 번개가 비추는 세기. 그 동안은 어두운 곳도 환합니다. */
    void draw(VertexConsumer out, PoseStack stack, Vec3 eye, double flash) {
        PoseStack.Pose at = stack.last();
        for (int r = 1; r < this.d - 1; r++) {
            for (int c = 1; c < this.w - 1; c++) {
                int i = r * this.w + c;
                float h = this.high[i], burnt = this.burnt[i];
                boolean top = h != 0.0F || burnt > 0.03F;
                boolean side = this.high[i + this.w] < h - 0.004F || this.high[i - this.w] < h - 0.004F || this.high[i + 1] < h - 0.004F || this.high[i - 1] < h - 0.004F;
                if (!top && !side) continue;
                Surface surface = this.at(c, r);
                // 이웃한 구덩이에 닿기만 한 칸은 아직 땅을 살펴보지 않았을 수 있습니다
                if (surface == null) surface = this.surface(Minecraft.getInstance().level, Math.floorDiv(c + this.x0, CELLS), Math.floorDiv(r + this.z0, CELLS), this.pits.get(0).y);
                if (surface == null) continue;
                int light = flash > 0.3D ? 0xF000F0 : surface.light;
                float x = this.worldX(c, eye), z = this.worldZ(r, eye), x1 = x + CELL, z1 = z + CELL, floor = (float) (surface.y + 1.0D - eye.y), y = floor + (h == 0.0F ? 0.01F : h);
                float dug = this.dug[i], plate = Bolt.rnd(i * 0.37D, 2) > 0.5D ? 0.62F : 0.5F, black = 1.0F - burnt * 0.62F;
                float px = Math.floorMod(c + this.x0, CELLS) * 2.0F, pz = Math.floorMod(r + this.z0, CELLS) * 2.0F;
                if (top) {
                    TextureAtlasSprite sprite = dug < 0.03F ? surface.top : dug < plate ? surface.inner : surface.deep;
                    float shade = this.lit(c, r, h) * black * (h < 0.0F ? 1.0F + h * 0.2F : 1.0F);
                    quad(out, at, sprite, px, pz, 2.0F, 2.0F, dug < 0.03F ? surface.topColor : 0xFFFFFF, shade, shade, light, x, y, z, x1, y, z, x1, y, z1, x, y, z1);
                }
                if (!side) continue;
                for (int s = 0; s < 4; s++) {
                    float low = this.high[s == 0 ? i + this.w : s == 1 ? i - this.w : s == 2 ? i + 1 : i - 1];
                    if (low >= h - 0.004F) continue;
                    float ax = s == 1 || s == 2 ? x1 : x, az = s == 0 || s == 2 ? z1 : z, bx = s == 0 || s == 2 ? x1 : x, bz = s == 1 || s == 2 ? z : z1;
                    float from = h;
                    for (int guard = 0; from > low + 0.001F && guard < 8; guard++) {
                        float depth = dug + h - from, next = depth < 0.18F ? 0.1875F : depth < plate ? plate : depth + 1.0F, to = Math.max(low, from - Math.max(0.01F, next - depth));
                        boolean skin = depth < 0.18F && dug < 0.03F;
                        TextureAtlasSprite sprite = skin ? surface.top : depth < plate ? surface.inner : surface.deep;
                        float face = (h - low < 0.1F && dug < 0.03F ? SOFT : FACE)[s] * black, over = face * (1.0F - 0.4F * Mth.clamp(-from / 1.3F, 0.0F, 1.0F)), under = face * (1.0F - 0.4F * Mth.clamp(-to / 1.3F, 0.0F, 1.0F)) * (to <= low + 0.01F ? 0.78F : 1.0F);
                        float v = Math.min(13.0F, depth * 16.0F % 16.0F), tall = Math.min(16.0F - v, Math.max(0.5F, (from - to) * 16.0F));
                        quad(out, at, sprite, s < 2 ? px : pz, v, 2.0F, tall, skin ? surface.topColor : 0xFFFFFF, over, under, light,
                                ax, floor + from, az, bx, floor + from, bz, bx, floor + to, bz, ax, floor + to, az);
                        from = to;
                    }
                }
            }
        }
    }

    /** 둘레가 높으면 어둡게, 해 쪽이 높으면 그림자 */
    private float lit(int c, int r, float h) {
        float dark = 0.0F, sun = 1.0F;
        for (int k = 1; k <= 2; k++) {
            if (c < k || r < k || c >= this.w - k || r >= this.d - k) break;
            int i = r * this.w + c;
            dark += Mth.clamp((this.high[i + k] - h) * 1.6F, 0.0F, 1.0F) + Mth.clamp((this.high[i - k] - h) * 1.6F, 0.0F, 1.0F)
                    + Mth.clamp((this.high[i + k * this.w] - h) * 1.6F, 0.0F, 1.0F) + Mth.clamp((this.high[i - k * this.w] - h) * 1.6F, 0.0F, 1.0F);
        }
        for (int n = 1; n <= 5 && sun == 1.0F; n++) {
            int a = c - Math.round(n * 0.83F), b = r + Math.round(n * 0.56F);
            if (a < 0 || b >= this.d) break;
            if (this.high[b * this.w + a] > h + n * CELL * 1.25F + 0.03F) sun = 0.66F;
        }
        return sun * (1.0F - dark / 16.0F);
    }

    static void quad(VertexConsumer out, PoseStack.Pose at, TextureAtlasSprite sprite, float u, float v, float w, float h, int color, float over, float under, int light,
                     float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
        float u0 = sprite.getU(u), u1 = sprite.getU(u + w), v0 = sprite.getV(v), v1 = sprite.getV(v + h);
        vertex(out, at, ax, ay, az, color, over, u0, v0, light);
        vertex(out, at, bx, by, bz, color, over, u1, v0, light);
        vertex(out, at, cx, cy, cz, color, under, u1, v1, light);
        vertex(out, at, dx, dy, dz, color, under, u0, v1, light);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose at, float x, float y, float z, int color, float shade, float u, float v, int light) {
        shade = Mth.clamp(shade, 0.0F, 1.0F);
        out.vertex(at.pose(), x, y, z).color(Paint.red(color) * shade, Paint.green(color) * shade, Paint.blue(color) * shade, 1.0F).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(at.normal(), 0.0F, 1.0F, 0.0F).endVertex();
    }

    /** 구덩이 바닥에서 달아오른 칸 */
    void embers(Paint paint) {
        for (int i = 0; i < this.w * this.d; i++) {
            if (this.hot[i] <= 0.02F) continue;
            int c = i % this.w, r = i / this.w;
            Surface surface = this.at(c, r);
            if (surface == null) continue;
            paint.move((double) (c + this.x0) / CELLS, surface.y + 1.0D + this.high[i] + 0.012D, (double) (r + this.z0) / CELLS);
            float k = Math.min(1.0F, this.hot[i]), u = 224 / 256.0F, v = 32 / 128.0F;
            paint.vertex(0, 0, 0, k, 0.5F * k, 0.16F * k, 1, u, v);
            paint.vertex(CELL, 0, 0, k, 0.5F * k, 0.16F * k, 1, u, v);
            paint.vertex(CELL, 0, CELL, k, 0.5F * k, 0.16F * k, 1, u, v);
            paint.vertex(0, 0, CELL, k, 0.5F * k, 0.16F * k, 1, u, v);
        }
    }

    /** 땅에서 떨어져 나온 조각의 무늬 */
    record Skin(TextureAtlasSprite top, int color, TextureAtlasSprite inner, TextureAtlasSprite deep, int light) {}

    Skin skin(ClientLevel level, Vec3 at) {
        Surface s = this.surface(level, Mth.floor(at.x), Mth.floor(at.z), Mth.floor(at.y - 0.01D));
        if (s != null) return new Skin(s.top, s.topColor, s.inner, s.deep, s.light);
        TextureAtlasSprite stone = sprite("block/stone");
        return new Skin(stone, 0xFFFFFF, stone, stone, LevelRenderer.getLightColor(level, new BlockPos(Mth.floor(at.x), Mth.floor(at.y + 0.5D), Mth.floor(at.z))));
    }
}
