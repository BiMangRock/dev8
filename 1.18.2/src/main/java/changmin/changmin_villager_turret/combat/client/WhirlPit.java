package changmin.changmin_villager_turret.combat.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.fx.FxEntity;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * 거대한 소용돌이 밑의 무너진 땅. 진짜 블록은 그대로 두고 화면에서만 땅을 뚫어 보입니다.
 * 땅이 그려진 직후 구멍 자리의 깊이를 지우고 그 안에 흙벽을 그리면, 뒤에 그려지는 물이 구멍 속에 보입니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class WhirlPit {

    private static final String MODEL = "great_whirl";
    private static final double VIEW = 64.0D;
    private static final float TURN = (float) (Math.PI * 2.0D);
    private static final int NEAR = 72;
    private static final int FAR = 40;
    /** 군데군데 크게 떨어져 나간 자리: 방향, 폭, 깊이(1/16블록) */
    private static final float[][] BITES = {{0.35F, 0.2F, 9}, {1.35F, 0.15F, -6}, {2.15F, 0.26F, 8}, {3.3F, 0.17F, 10}, {4.05F, 0.13F, -7}, {4.75F, 0.24F, 9}, {5.6F, 0.16F, -6}};
    /** 가장자리의 단면: 가장자리에서의 거리, 높이. 풀밭이 꺼지다가 끊기고 그 밑이 패여 들어갑니다. */
    private static final float[][] CUTS = {{15, 0}, {6, -1.1F}, {2.5F, -2.6F}, {0, -4.4F}, {2.2F, -7.5F}, {3.8F, -12}, {0, -18}, {-13, -28}};
    private static final int BED = 4;
    private static final int GRASS_ROWS = 3;

    private static final List<FxEntity> SEEN = new ArrayList<>();

    private WhirlPit() {}

    /** 구멍의 모양이 이 순간 얼마나 벌어지고 깊어졌는지 */
    private record Shape(float open, float deep, float fill) {

        static Shape of(FxEntity fx, float partialTick) {
            float h = (fx.tickCount + partialTick) / 20.0F;
            float dry = Math.max(0.0F, (fx.tickCount + partialTick - fx.endAt()) / 20.0F);
            float fill = soft((dry - 1.7F) / 1.8F);
            return new Shape((float) Math.pow(soft((h - 0.06F) / 0.62F), 0.8D), soft((h - 0.1F) / 0.5F) * (1.0F - fill), fill);
        }

        float edge(float angle) {
            return Mth.lerp(this.open, 5.0F, rim(angle));
        }
    }

    private static float soft(float k) {
        k = Mth.clamp(k, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    private static float rim(float a) {
        float r = 83.0F + 3.2F * Mth.sin(2 * a + 1) + 2.4F * Mth.sin(5 * a + 0.6F) + 1.5F * Mth.sin(9 * a + 2) + 0.9F * Mth.sin(17 * a + 1);
        for (float[] bite : BITES) {
            float turn = (float) Math.IEEEremainder(a - bite[0], TURN) / bite[1];
            r += bite[2] * (float) Math.exp(-turn * turn);
        }
        return r;
    }

    /** 물이 고인 높이(1/16블록). 깔때기처럼 가운데가 낮습니다. */
    private static float water(float r) {
        return -36.0F * (float) Math.pow(1.0F - Math.min(1.0F, r / 84.0F), 1.7D) - 14.0F;
    }

    private static float noise(int a, int b) {
        float s = Mth.sin(a * 127.1F + b * 311.7F + 17.3F) * 43758.547F;
        return s - Mth.floor(s);
    }

    // ───────────────────── 언제 그리는가 ─────────────────────

    /** 구멍을 뚫으려면 화면 버퍼에 스텐실이 있어야 합니다. 버퍼를 새로 만드는 일이라 그리는 도중이 아니라 틱에서 합니다. */
    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        SEEN.clear();
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.gameRenderer == null) return;
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof FxEntity fx && fx.model().equals(MODEL) && fx.distanceToSqr(eye) < VIEW * VIEW) SEEN.add(fx);
        }
        if (SEEN.isEmpty()) return;
        enableStencil(minecraft);
    }

    /** 구멍을 뚫는 효과가 틱에서 부릅니다. 이미 켜져 있으면 아무 일도 하지 않습니다. */
    public static void enableStencil(Minecraft minecraft) {
        // "훌륭하게!" 화질은 깊이를 다른 버퍼로 옮기므로 형식이 모두 같아야 합니다
        LevelRenderer renderer = minecraft.levelRenderer;
        for (RenderTarget target : new RenderTarget[]{minecraft.getMainRenderTarget(), renderer.getTranslucentTarget(), renderer.getItemEntityTarget(),
                renderer.getParticlesTarget(), renderer.getWeatherTarget(), renderer.getCloudsTarget()}) {
            if (target != null && !target.isStencilEnabled()) target.enableStencil();
        }
    }

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS || SEEN.isEmpty()) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !minecraft.getMainRenderTarget().isStencilEnabled()) return;
        PoseStack stack = event.getPoseStack();
        Vec3 eye = event.getCamera().getPosition();
        if (minecraft.level.effects().constantAmbientLight()) Lighting.setupNetherLevel(stack.last().pose());
        else Lighting.setupLevel(stack.last().pose());
        for (FxEntity fx : SEEN) {
            Shape shape = Shape.of(fx, event.getPartialTick());
            if (fx.isRemoved() || shape.open <= 0.02F || shape.fill >= 1.0F || !event.getFrustum().isVisible(fx.getBoundingBox().inflate(7.0D))) continue;
            stack.pushPose();
            stack.translate(fx.getX() - eye.x, fx.getY() - eye.y, fx.getZ() - eye.z);
            stack.scale(fx.size() / 16.0F, fx.size() / 16.0F, fx.size() / 16.0F);
            int segments = fx.distanceToSqr(eye) > 24.0D * 24.0D ? FAR : NEAR;
            punch(stack.last().pose(), shape, segments);
            earth(minecraft, stack, shape, segments, fx.blockPosition());
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            stack.popPose();
        }
    }

    /** 보이는 땅 위의 구멍 자리에만 표시하고, 그 자리의 깊이를 가장 먼 값으로 되돌립니다. 끝나면 표시한 자리에만 그려집니다. */
    private static void punch(Matrix4f at, Shape shape, int segments) {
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
        mouth(at, shape, segments);

        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        RenderSystem.stencilFunc(GL11.GL_EQUAL, 1, 0xFF);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        GL11.glDepthRange(1.0D, 1.0D);
        mouth(at, shape, segments);
        GL11.glDepthRange(0.0D, 1.0D);

        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.enableTexture();
        RenderSystem.enableCull();
    }

    private static void mouth(Matrix4f at, Shape shape, int segments) {
        RenderSystem.setShader(GameRenderer::getPositionShader);
        BufferBuilder out = Tesselator.getInstance().getBuilder();
        out.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION);
        // 땅의 면과 겹쳐 깜박이지 않을 만큼만 띄웁니다
        float y = 0.3F;
        for (int i = 0; i < segments; i++) {
            float a = i * TURN / segments, b = (i + 1) * TURN / segments;
            float p = shape.edge(a) + 15.0F * shape.open, q = shape.edge(b) + 15.0F * shape.open;
            out.vertex(at, 0.0F, y, 0.0F).endVertex();
            out.vertex(at, p * Mth.cos(a), y, p * Mth.sin(a)).endVertex();
            out.vertex(at, q * Mth.cos(b), y, q * Mth.sin(b)).endVertex();
        }
        Tesselator.getInstance().end();
    }

    // ───────────────────── 흙벽 ─────────────────────

    private static void earth(Minecraft minecraft, PoseStack stack, Shape shape, int segments, BlockPos pos) {
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        RenderType type = RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer out = buffers.getBuffer(type);
        PoseStack.Pose at = stack.last();
        int light = LevelRenderer.getLightColor(minecraft.level, pos.above());
        int green = BiomeColors.getAverageGrassColor(minecraft.level, pos);
        TextureAtlasSprite grass = sprite("block/grass_block_top"), dirt = sprite("block/dirt"), coarse = sprite("block/coarse_dirt"), stone = sprite("block/cobblestone");
        int rows = CUTS.length - 1 + BED;
        float[][] here = new float[rows + 1][], next = new float[rows + 1][];
        ring(shape, 0.0F, here);
        for (int i = 0; i < segments; i++) {
            ring(shape, (i + 1) * TURN / segments, next);
            for (int j = 0; j < rows; j++) {
                TextureAtlasSprite sprite = j < GRASS_ROWS ? grass : j < GRASS_ROWS + 3 ? dirt : coarse;
                // 깊은 곳일수록, 물에 젖은 곳일수록 어둡습니다
                float shade = j < GRASS_ROWS ? 1.0F - j * 0.08F : Math.max(0.42F, 0.95F - (j - GRASS_ROWS) * 0.13F) * (0.92F + 0.16F * noise(i, j));
                int color = j < GRASS_ROWS ? green : 0xFFFFFF;
                quad(out, at, sprite, (i % 2) * 8.0F, (j * 5) % 11, 8.0F, 5.0F, color, shade, light, here[j], next[j], next[j + 1], here[j + 1]);
            }
            float[][] swap = here;
            here = next;
            next = swap;
        }
        if (shape.open > 0.5F) {
            sods(out, at, shape, grass, dirt, green, light);
            stones(out, at, shape, stone, light);
        }
        buffers.endBatch(type);
    }

    private static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(new ResourceLocation(name));
    }

    /** 한 방향의 단면 */
    private static void ring(Shape shape, float a, float[][] out) {
        float edge = shape.edge(a);
        for (int j = 0; j < out.length; j++) {
            float r, y;
            if (j < CUTS.length) {
                float h = CUTS[j][1];
                float rough = h < -4.0F ? 1.3F * Mth.sin(a * 19 + h * 0.5F) + 1.8F * Mth.sin(a * 11 - h * 0.33F + 1) : 0.0F;
                r = edge + (CUTS[j][0] + rough) * shape.open;
                y = h * shape.deep * (h > -4.5F && h < 0.0F ? 1.0F + 0.35F * Mth.sin(a * 7 + 2) + 0.25F * Mth.sin(a * 19) : 1.0F);
            } else {
                r = Math.max(0.0F, edge - 13.0F * shape.open) * (1.0F - (j - CUTS.length + 1) / (float) BED);
                y = (Math.min(water(r) - 14.0F, -28.0F) + Mth.sin(a * 9 + r * 0.3F) * 1.2F) * shape.deep;
            }
            y += shape.fill * (1.0F - shape.fill) * 5.0F * Mth.clamp((edge - r) / 14.0F, 0.0F, 1.0F);
            out[j] = new float[]{r * Mth.cos(a), y, r * Mth.sin(a)};
        }
    }

    /** 가장자리에서 뜯겨 늘어진 떼 */
    private static void sods(VertexConsumer out, PoseStack.Pose at, Shape shape, TextureAtlasSprite grass, TextureAtlasSprite dirt, int green, int light) {
        int[] lengths = {6, 14, 4, 9, 17, 5, 11};
        for (int k = 0; k < 19; k++) {
            float a = k / 19.0F * TURN + (noise(k, 0) - 0.5F) * 0.36F;
            float edge = shape.edge(a), cos = Mth.cos(a), sin = Mth.sin(a), half = 2.6F + 5.0F * noise(k, 2);
            float[][] path = {{edge + 5.0F, -0.6F}, {edge - 0.8F, -3.2F}, {edge - 2.4F, -3.5F - lengths[k % 7] * 0.6F}, {edge - 2.0F, -3.5F - lengths[k % 7]}};
            for (int j = 0; j < 3; j++) {
                float w = half * (1.0F - 0.22F * j), n = half * (1.0F - 0.22F * (j + 1));
                float[] p = path[j], q = path[j + 1];
                float[][] c = {side(p, cos, sin, -w, shape.deep, 0), side(p, cos, sin, w, shape.deep, 0), side(q, cos, sin, n, shape.deep, 0), side(q, cos, sin, -n, shape.deep, 0)};
                float[][] d = {side(p, cos, sin, -w, shape.deep, 1.4F), side(p, cos, sin, w, shape.deep, 1.4F), side(q, cos, sin, n, shape.deep, 1.4F), side(q, cos, sin, -n, shape.deep, 1.4F)};
                float wide = Math.min(16.0F, w * 2.0F);
                quad(out, at, grass, 0, j * 5, wide, 5, green, 0.95F - 0.1F * j, light, c[0], c[1], c[2], c[3]);
                quad(out, at, dirt, 0, j * 5, wide, 5, 0xFFFFFF, 0.7F, light, d[0], d[1], d[2], d[3]);
                quad(out, at, dirt, 0, j * 5, 1.4F, 5, 0xFFFFFF, 0.85F, light, c[0], d[0], d[3], c[3]);
                quad(out, at, dirt, 0, j * 5, 1.4F, 5, 0xFFFFFF, 0.85F, light, c[1], d[1], d[2], c[2]);
                if (j == 2) quad(out, at, dirt, 0, 0, wide, 1.4F, 0xFFFFFF, 0.6F, light, c[3], c[2], d[2], d[3]);
            }
        }
    }

    private static float[] side(float[] p, float cos, float sin, float along, float deep, float under) {
        float r = p[0] + under;
        return new float[]{cos * r - sin * along, (p[1] - under * 0.6F) * deep, sin * r + cos * along};
    }

    /** 흙벽에 박힌 돌 */
    private static void stones(VertexConsumer out, PoseStack.Pose at, Shape shape, TextureAtlasSprite stone, int light) {
        float[] sizes = {6.2F, 3.0F, 4.4F, 2.4F, 3.6F}, heights = {-12, -8.5F, -15, -10, -13.5F};
        for (int k = 0; k < 11; k++) {
            float a = k / 11.0F * TURN + (noise(k, 12) - 0.5F) * 0.28F, s = sizes[k % 5] * shape.open * (1.0F - shape.fill) * 0.8F;
            float r = shape.edge(a) + 2.4F, y = heights[k % 5] * shape.deep, turn = a + noise(k, 1);
            float x = r * Mth.cos(a), z = r * Mth.sin(a), c = Mth.cos(turn) * s, d = Mth.sin(turn) * s, h = s * 0.76F;
            float[][] p = new float[8][];
            for (int v = 0; v < 8; v++) {
                float u = v % 4 == 0 || v % 4 == 3 ? -1 : 1, w = v % 4 < 2 ? -1 : 1;
                p[v] = new float[]{x + c * u - d * w, y + (v < 4 ? h : -h), z + d * u + c * w};
            }
            float uv = Math.min(16.0F, s * 2.0F);
            quad(out, at, stone, 0, 0, uv, uv, 0xFFFFFF, 1.0F, light, p[0], p[1], p[2], p[3]);
            for (int v = 0; v < 4; v++) quad(out, at, stone, 0, 0, uv, h * 2.0F, 0xFFFFFF, 0.85F, light, p[v], p[(v + 1) % 4], p[4 + (v + 1) % 4], p[4 + v]);
        }
    }

    private static void quad(VertexConsumer out, PoseStack.Pose at, TextureAtlasSprite sprite, float u, float v, float w, float h,
                             int color, float shade, int light, float[] a, float[] b, float[] c, float[] d) {
        float ax = c[0] - a[0], ay = c[1] - a[1], az = c[2] - a[2], bx = d[0] - b[0], by = d[1] - b[1], bz = d[2] - b[2];
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float length = Mth.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < 1.0E-5F) return;
        // 위에서 내려다보는 구멍이므로 법선은 늘 위쪽으로
        if (ny < 0.0F) length = -length;
        nx /= length;
        ny /= length;
        nz /= length;
        shade = Math.min(1.0F, shade);
        float red = (color >> 16 & 255) / 255.0F * shade, greenPart = (color >> 8 & 255) / 255.0F * shade, blue = (color & 255) / 255.0F * shade;
        float[][] corners = {a, b, c, d};
        for (int i = 0; i < 4; i++) {
            float[] p = corners[i];
            out.vertex(at.pose(), p[0], p[1], p[2]).color(red, greenPart, blue, 1.0F)
                    .uv(sprite.getU(i == 1 || i == 2 ? u + w : u), sprite.getV(i > 1 ? v + h : v))
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(at.normal(), nx, ny, nz).endVertex();
        }
    }

    // ───────────────────── 물에 잠긴 몹 ─────────────────────

    /** 진짜 땅은 파이지 않았으므로, 물에 빠진 몹은 그릴 때만 물높이까지 내립니다. */
    private static float sink(LivingEntity entity, float partialTick) {
        for (FxEntity fx : SEEN) {
            if (fx.isRemoved()) continue;
            float r = (float) Math.hypot(entity.getX() - fx.getX(), entity.getZ() - fx.getZ()) * 16.0F;
            float height = (float) (entity.getY() - fx.getY());
            if (r > 84.0F || height < -1.0F || height > 4.0F) continue;
            Shape shape = Shape.of(fx, partialTick);
            float over = Mth.clamp(1.0F - height / 4.0F, 0.0F, 1.0F);
            return (water(r) - 8.0F) / 16.0F * shape.deep * shape.open * over * soft((84.0F - r) / 10.0F);
        }
        return 0.0F;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeLiving(RenderLivingEvent.Pre<?, ?> event) {
        if (SEEN.isEmpty() || event.getEntity() == Minecraft.getInstance().player) return;
        event.getPoseStack().pushPose();
        event.getPoseStack().translate(0.0D, sink(event.getEntity(), event.getPartialTick()), 0.0D);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void afterLiving(RenderLivingEvent.Post<?, ?> event) {
        if (SEEN.isEmpty() || event.getEntity() == Minecraft.getInstance().player) return;
        event.getPoseStack().popPose();
    }
}
