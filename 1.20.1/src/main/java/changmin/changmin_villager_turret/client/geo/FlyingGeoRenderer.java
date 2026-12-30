package changmin.changmin_villager_turret.client.geo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;

import java.util.function.Function;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.RenderUtils;
import javax.annotation.Nullable;

/** 투사체 공통 렌더러: 날아가는 쪽을 향하고, 빛나는 픽셀을 덧그립니다. */
public class FlyingGeoRenderer<T extends Entity & GeoAnimatable> extends GeoEntityRenderer<T> {

    private final float size;

    public FlyingGeoRenderer(EntityRendererProvider.Context context, String name, float scale) {
        this(context, entity -> name, scale);
    }

    public FlyingGeoRenderer(EntityRendererProvider.Context context, Function<T, String> name, float scale) {
        super(context, new FlyingGeoModel<>(name));
        ((FlyingGeoModel<T>) this.model).arranger = this::arrange;
        this.size = scale;
        this.shadowRadius = 0.0F;
        this.addRenderLayer(new UnitGlowLayer<>(this));
    }

    public float getWidthScale(T entity) {
        return this.size;
    }

    public float getHeightScale(T entity) {
        return this.size;
    }

    /** 동작이 자세를 잡은 뒤, 그리기 전에 뼈를 더 움직이거나 숨깁니다. */
    protected void arrange(BakedGeoModel model, T entity, float partialTick) {}

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        this.withScale(this.getWidthScale(entity), this.getHeightScale(entity));
        super.render(entity, yaw, partialTick, pose, buffer, light);
    }

    @Override
    protected void applyRotations(T entity, PoseStack pose, float age, float yaw, float partialTick) {
        RenderUtils.faceRotation(pose, entity, partialTick);
    }

    @Override
    public RenderType getRenderType(T entity, ResourceLocation texture, @Nullable MultiBufferSource buffer, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public final void renderRecursively(PoseStack pose, T entity, GeoBone bone, RenderType type, MultiBufferSource buffer, VertexConsumer consumer,
                                        boolean isReRender, float partialTick, int light, int overlay, float red, float green, float blue, float alpha) {
        this.renderRecursively(bone, pose, consumer, light, overlay, red, green, blue, alpha);
    }

    /** 뼈 하나와 그 아래에 달린 뼈를 그립니다. */
    public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha) {
        pose.pushPose();
        RenderUtils.prepMatrixForBone(pose, bone);
        this.renderCubesOfBone(pose, bone, consumer, light, overlay, red, green, blue, alpha);
        if (!bone.isHidingChildren()) {
            for (GeoBone child : bone.getChildBones()) this.renderRecursively(child, pose, consumer, light, overlay, red, green, blue, alpha);
        }
        pose.popPose();
    }
}
