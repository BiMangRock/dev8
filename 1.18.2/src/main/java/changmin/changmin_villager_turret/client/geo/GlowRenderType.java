package changmin.changmin_villager_turret.client.geo;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.function.Function;

/** 빛나는 픽셀(_glowmask.png)을 주변 밝기와 상관없이 제 색 그대로 덧그립니다. */
public final class GlowRenderType extends RenderType {

    /** 모델을 통째로 한 번 더 그리는 일이라, 이 거리(블록)부터 옅어지다가 사라집니다. */
    private static final double FADE_FROM = 20.0D;
    private static final double FADE_TO = 26.0D;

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

    /** 카메라와의 거리에 따른 빛의 진하기. 0이면 그리지 않아도 됩니다. 메뉴 화면에 세워 둔 몸은 늘 1입니다. */
    static float strength(Entity entity) {
        if (!entity.isAddedToWorld()) return 1.0F;
        double distance = Math.sqrt(Minecraft.getInstance().getEntityRenderDispatcher().distanceToSqr(entity));
        return (float) Mth.clamp((FADE_TO - distance) / (FADE_TO - FADE_FROM), 0.0D, 1.0D);
    }

    /** textures/entity/이름.png → textures/entity/이름_glowmask.png */
    public static ResourceLocation maskOf(ResourceLocation texture) {
        String path = texture.getPath();
        return new ResourceLocation(texture.getNamespace(), path.substring(0, path.length() - ".png".length()) + "_glowmask.png");
    }
}
