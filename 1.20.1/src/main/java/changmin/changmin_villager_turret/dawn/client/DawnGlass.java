package changmin.changmin_villager_turret.dawn.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.crane.client.CraneShape;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** 비치는 빛 덩어리. 모아 두었다가 몹과 물이 모두 그려진 뒤에, 먼 면부터 한 번에 그립니다. 그래야 안에 있는 적이 비쳐 보입니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class DawnGlass {

    private record Pane(CraneShape shape, Matrix4f at, float alpha) {}

    private static final List<Pane> PANES = new ArrayList<>();

    private DawnGlass() {}

    static void add(CraneShape shape, PoseStack pose, double alpha) {
        if (alpha > 0.01D) PANES.add(new Pane(shape, new Matrix4f(pose.last().pose()), (float) Math.min(1.0D, alpha)));
    }

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || PANES.isEmpty()) return;
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(Type.GLASS);
        for (Pane pane : PANES) pane.shape.glass(pane.at, out, pane.alpha);
        buffers.endBatch(Type.GLASS);
        PANES.clear();
    }

    private static final class Type extends RenderType {

        static final RenderType GLASS = create("changmin_villager_turret_dawn_glass", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 65536, false, true,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_EYES_SHADER)
                        .setTextureState(new TextureStateShard(new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/swallow/dot.png"), false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));

        private Type(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }
}
