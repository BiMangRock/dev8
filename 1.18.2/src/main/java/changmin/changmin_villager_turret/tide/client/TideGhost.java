package changmin.changmin_villager_turret.tide.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * 끌려 나온 영혼: 그 적을 비치는 초록빛으로 한 번 더 그립니다.
 * 몸을 그리는 첫 그림만 받고 갑옷, 빛, 이름표처럼 뒤에 겹치는 그림은 버립니다.
 */
final class TideGhost implements MultiBufferSource, VertexConsumer {

    private final VertexConsumer out;
    private final int alpha;
    @Nullable
    private RenderType body;

    private TideGhost(VertexConsumer out, int alpha) {
        this.out = out;
        this.alpha = alpha;
    }

    static <T extends LivingEntity> void draw(EntityRenderer<? super T> renderer, T foe, float partialTick, PoseStack pose, MultiBufferSource buffer, float alpha) {
        TideGhost ghost = new TideGhost(buffer.getBuffer(RenderType.entityTranslucent(renderer.getTextureLocation(foe))), (int) (alpha * 255.0F));
        renderer.render(foe, foe.getViewYRot(partialTick), partialTick, pose, ghost, LightTexture.FULL_BRIGHT);
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        if (this.body == null) this.body = type;
        return type == this.body ? this : Nothing.INSTANCE;
    }

    @Override
    public VertexConsumer vertex(double x, double y, double z) {
        this.out.vertex(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer color(int red, int green, int blue, int alpha) {
        this.out.color(130, 255, 196, this.alpha);
        return this;
    }

    @Override
    public VertexConsumer uv(float u, float v) {
        this.out.uv(u, v);
        return this;
    }

    @Override
    public VertexConsumer overlayCoords(int u, int v) {
        this.out.overlayCoords(OverlayTexture.NO_OVERLAY);
        return this;
    }

    @Override
    public VertexConsumer uv2(int u, int v) {
        this.out.uv2(LightTexture.FULL_BRIGHT);
        return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z) {
        this.out.normal(x, y, z);
        return this;
    }

    @Override public void endVertex() { this.out.endVertex(); }
    @Override public void defaultColor(int red, int green, int blue, int alpha) {}
    @Override public void unsetDefaultColor() {}

    /** 아무것도 그리지 않습니다. */
    private enum Nothing implements VertexConsumer {
        INSTANCE;

        @Override public VertexConsumer vertex(double x, double y, double z) { return this; }
        @Override public VertexConsumer color(int red, int green, int blue, int alpha) { return this; }
        @Override public VertexConsumer uv(float u, float v) { return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
        @Override public VertexConsumer uv2(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
        @Override public void endVertex() {}
        @Override public void defaultColor(int red, int green, int blue, int alpha) {}
        @Override public void unsetDefaultColor() {}
    }
}
