package changmin.changmin_villager_turret.client.geo;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Function;

/** 빛나는 픽셀(_glowmask.png)을 주변 밝기와 상관없이 제 색 그대로 덧그립니다. */
public final class GlowRenderType extends RenderType {

    private static final Function<ResourceLocation, RenderType> GLOW = Util.memoize(texture -> create(
            "changmin_villager_turret_glow", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, true,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_EYES_SHADER)
                    .setTextureState(new TextureStateShard(texture, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false)));

    private GlowRenderType(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling,
                           boolean sort, Runnable setup, Runnable clear) {
        super(name, format, mode, size, crumbling, sort, setup, clear);
    }

    public static RenderType glow(ResourceLocation texture) {
        return GLOW.apply(texture);
    }

    /** textures/entity/이름.png → textures/entity/이름_glowmask.png */
    public static ResourceLocation maskOf(ResourceLocation texture) {
        String path = texture.getPath();
        return new ResourceLocation(texture.getNamespace(), path.substring(0, path.length() - ".png".length()) + "_glowmask.png");
    }
}
