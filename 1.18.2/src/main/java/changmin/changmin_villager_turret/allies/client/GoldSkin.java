package changmin.changmin_villager_turret.allies.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 몹 그림 하나의 황금 그림들. 같은 종류의 몹은 한 번만 만들어 함께 씁니다.
 * textures/entity/gilded/(원래 그림 경로)_gild_1~6.png, _gold_crack_1~2.png 를 넣어 두면 그 그림을 대신 씁니다.
 */
final class GoldSkin {

    private static final int MAX_SKINS = 48;
    private static final int MAX_SIZE = 1024;
    private static final LinkedHashMap<String, GoldSkin> CACHE = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, GoldSkin> eldest) {
            if (this.size() <= MAX_SKINS) return false;
            eldest.getValue().release();
            return true;
        }
    };
    private static int made = 0;

    final ResourceLocation[] frames = new ResourceLocation[GoldPaint.FRAMES];
    final ResourceLocation shine;

    static GoldSkin of(String mob, StatueMesh.Part part, float tall, float bodyYaw) {
        return CACHE.computeIfAbsent(mob + "|" + part.texture(), key -> new GoldSkin(part, tall, bodyYaw));
    }

    static void clear() {
        CACHE.values().forEach(GoldSkin::release);
        CACHE.clear();
    }

    private GoldSkin(StatueMesh.Part part, float tall, float bodyYaw) {
        try (NativeImage original = read(part.texture())) {
            int sourceWidth = original == null ? 64 : original.getWidth();
            int sourceHeight = original == null ? 64 : original.getHeight();
            int scale = scaleFor(part, sourceWidth, sourceHeight);
            int width = sourceWidth * scale, height = sourceHeight * scale;
            try (NativeImage source = enlarge(original, width, height, scale)) {
                GoldPaint paint = new GoldPaint(width, height);
                for (int quad = 0; quad < part.quads(); quad++) paintQuad(paint, source, part.vertices(), quad * StatueMesh.STRIDE * 4, scale, tall, bodyYaw);
                String id = "gilded/" + made++;
                for (int i = 0; i < this.frames.length; i++) {
                    ResourceLocation drawn = override(part.texture(), i);
                    this.frames[i] = drawn != null ? drawn : register(id + "_" + i, paint.frame(i, source));
                }
                this.shine = register(id + "_shine", paint.shine());
            }
        }
    }

    private static ResourceLocation register(String name, NativeImage image) {
        ResourceLocation id = new ResourceLocation(changmin_villager_turret.MODID, name);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
        return id;
    }

    private void release() {
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        for (ResourceLocation frame : this.frames) if (frame.getPath().startsWith("gilded/")) textures.release(frame);
        textures.release(this.shine);
    }

    @Nullable
    private static ResourceLocation override(ResourceLocation texture, int frame) {
        String path = texture.getPath().replaceFirst("^textures/", "").replaceFirst("\\.png$", "");
        String suffix = frame < GoldPaint.GILD_STEPS ? "_gild_" + (frame + 1) : "_gold_crack_" + (frame - GoldPaint.GILD_STEPS + 1);
        ResourceLocation drawn = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/gilded/" + path + suffix + ".png");
        return Minecraft.getInstance().getResourceManager().hasResource(drawn) ? drawn : null;
    }

    @Nullable
    private static NativeImage read(ResourceLocation texture) {
        try (Resource resource = Minecraft.getInstance().getResourceManager().getResource(texture)) {
            return NativeImage.read(resource.getInputStream());
        } catch (IOException missing) {
            return null; // 파일이 아닌 그림(플레이어 머리 등)은 무늬 없이 금색으로만 칠합니다.
        }
    }

    private static NativeImage enlarge(@Nullable NativeImage original, int width, int height, int scale) {
        NativeImage image = new NativeImage(width, height, false);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) image.setPixelRGBA(x, y, original == null ? 0xFF808080 : original.getPixelRGBA(x / scale, y / scale));
        }
        return image;
    }

    /** 금 무늬의 굵기를 도안(32점 = 1블록)에 맞추려고, 성긴 그림은 두 배나 네 배로 키웁니다. */
    private static int scaleFor(StatueMesh.Part part, int width, int height) {
        float[] v = part.vertices();
        float[] sizes = new float[part.quads()];
        for (int quad = 0; quad < sizes.length; quad++) {
            int a = quad * StatueMesh.STRIDE * 4, b = a + StatueMesh.STRIDE;
            double texels = Math.hypot((v[b + 3] - v[a + 3]) * width, (v[b + 4] - v[a + 4]) * height);
            double blocks = Math.sqrt(Mth.square(v[b] - v[a]) + Mth.square(v[b + 1] - v[a + 1]) + Mth.square(v[b + 2] - v[a + 2]));
            sizes[quad] = texels < 0.5D ? 0.0625F : (float) (blocks / texels);
        }
        Arrays.sort(sizes);
        int wanted = Mth.clamp(Math.round(sizes[sizes.length / 2] * 32.0F), 1, 4);
        while (wanted > 1 && Math.max(width, height) * wanted > MAX_SIZE) wanted--;
        return wanted;
    }

    private static void paintQuad(GoldPaint paint, NativeImage source, float[] v, int a, int scale, float tall, float bodyYaw) {
        int b = a + StatueMesh.STRIDE, d = a + StatueMesh.STRIDE * 3;
        int width = source.getWidth(), height = source.getHeight();
        float u0 = v[a + 3] * width, v0 = v[a + 4] * height;
        float ux = v[b + 3] * width - u0, vx = v[b + 4] * height - v0;
        float uy = v[d + 3] * width - u0, vy = v[d + 4] * height - v0;
        float det = ux * vy - uy * vx;
        if (Math.abs(det) < 1.0E-3F) return;
        int left = Math.round(Math.min(Math.min(u0, u0 + ux), Math.min(u0 + uy, u0 + ux + uy)));
        int right = Math.round(Math.max(Math.max(u0, u0 + ux), Math.max(u0 + uy, u0 + ux + uy)));
        int top = Math.round(Math.min(Math.min(v0, v0 + vx), Math.min(v0 + vy, v0 + vx + vy)));
        int bottom = Math.round(Math.max(Math.max(v0, v0 + vx), Math.max(v0 + vy, v0 + vx + vy)));
        float sin = Mth.sin(bodyYaw * Mth.DEG_TO_RAD), cos = Mth.cos(bodyYaw * Mth.DEG_TO_RAD);
        GoldPaint.Side side = side(v[a + 5], v[a + 6], v[a + 7], sin, cos);
        for (int y = Math.max(0, top); y < Math.min(height, bottom); y++) {
            for (int x = Math.max(0, left); x < Math.min(width, right); x++) {
                if (paint.painted(x, y) || (source.getPixelRGBA(x, y) >>> 24) < 128) continue;
                float du = x + .5F - u0, dv = y + .5F - v0;
                float s = (du * vy - dv * uy) / det, t = (dv * ux - du * vx) / det;
                if (s < 0.0F || s > 1.0F || t < 0.0F || t > 1.0F) continue;
                float wx = v[a] + (v[b] - v[a]) * s + (v[d] - v[a]) * t;
                float wy = v[a + 1] + (v[b + 1] - v[a + 1]) * s + (v[d + 1] - v[a + 1]) * t;
                float wz = v[a + 2] + (v[b + 2] - v[a + 2]) * s + (v[d + 2] - v[a + 2]) * t;
                float relief = side == GoldPaint.Side.UP || side == GoldPaint.Side.DOWN ? 0.0F
                        : relief(source, x, y, Math.max(0, left), Math.max(0, top), Math.min(width, right), Math.min(height, bottom), scale);
                // 몸이 앞(-z)을 보도록 돌려놓은 자리
                paint.dot(x, y, side, x - left, y - top, right - left, bottom - top,
                        -(wx * cos + wz * sin) * 32.0F, wy * 32.0F, (wx * sin - wz * cos) * 32.0F, relief, Math.max(8.0F, tall * 32.0F));
            }
        }
    }

    private static GoldPaint.Side side(float nx, float ny, float nz, float sin, float cos) {
        if (ny > .7F) return GoldPaint.Side.UP;
        if (ny < -.7F) return GoldPaint.Side.DOWN;
        float forward = -nx * sin + nz * cos, right = -(nx * cos + nz * sin);
        if (Math.abs(forward) >= Math.abs(right)) return forward > 0.0F ? GoldPaint.Side.NORTH : GoldPaint.Side.SOUTH;
        return right > 0.0F ? GoldPaint.Side.EAST : GoldPaint.Side.WEST;
    }

    /** 이 점이 둘레 평균보다 얼마나 밝은지 */
    private static float relief(NativeImage source, int x, int y, int left, int top, int right, int bottom, int scale) {
        float sum = 0.0F;
        int count = 0;
        for (int j = -3; j <= 3; j++) {
            for (int i = -3; i <= 3; i++) {
                int px = x + i, py = y + j;
                if (px < left || px >= right || py < top || py >= bottom) continue;
                int color = source.getPixelRGBA(px, py);
                if (color >>> 24 < 128) continue;
                sum += brightness(color);
                count++;
            }
        }
        return count == 0 ? 0.0F : brightness(source.getPixelRGBA(x, y)) - sum / count;
    }

    private static float brightness(int abgr) {
        return (abgr & 0xFF) * .35F + (abgr >> 8 & 0xFF) * .5F + (abgr >> 16 & 0xFF) * .15F;
    }
}
