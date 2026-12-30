package changmin.changmin_villager_turret.rewards.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraftforge.client.event.RegisterShadersEvent;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.function.Function;

/** 금과 다이아 위를 3초마다 훑고 지나가는 빛줄기 (_shine.png) */
final class ShineRenderType extends RenderType {

    @Nullable
    private static ShaderInstance shader;

    private static final Function<ResourceLocation, RenderType> SHINE = Util.memoize(texture -> create(
            "changmin_villager_turret_shine", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, true,
            CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> shader))
                    .setTextureState(new TextureStateShard(texture, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false)));

    private ShineRenderType(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling,
                            boolean sort, Runnable setup, Runnable clear) {
        super(name, format, mode, size, crumbling, sort, setup, clear);
    }

    static void register(RegisterShadersEvent event) throws IOException {
        ResourceProvider resources = event.getResourceProvider();
        event.registerShader(new ShaderInstance(resources, new ResourceLocation(changmin_villager_turret.MODID, "rewards_shine"),
                DefaultVertexFormat.NEW_ENTITY), instance -> shader = instance);
    }

    static RenderType shine(ResourceLocation texture) {
        return SHINE.apply(texture);
    }

    /** 지금 빛이 지나가는 중인지. 아닐 때는 그릴 필요가 없습니다. */
    static boolean isSweeping() {
        float seconds = RenderSystem.getShaderGameTime() * 1200.0F % 3.0F;
        return shader != null && seconds > 0.3F && seconds < 1.8F;
    }
}
