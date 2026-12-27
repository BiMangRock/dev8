package changmin.changmin_villager_turret.client.geo;

import changmin.changmin_villager_turret.api.TurretLook;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib3.model.AnimatedGeoModel;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;

/**
 * 새 모습의 터렛·소환수 공통 렌더러. 이름표가 필요한 터렛은 이 클래스를 상속해 renderNameTag만 채웁니다.
 */
public class UnitGeoRenderer<T extends LivingEntity & AnimatedUnit> extends GeoEntityRenderer<T> {

    /** 도안은 바닐라보다 두 배 촘촘하게 그려져 있어 절반으로 줄여 그립니다. */
    private static final float MODEL_SCALE = 0.5F;

    private final String name;

    public UnitGeoRenderer(EntityRendererProvider.Context context, String name, float shadowRadius) {
        this(context, name, new UnitGeoModel<>(name), shadowRadius);
    }

    private UnitGeoRenderer(EntityRendererProvider.Context context, String name, AnimatedGeoModel<T> model, float shadowRadius) {
        super(context, model);
        this.name = name;
        this.shadowRadius = shadowRadius;
        this.widthScale = MODEL_SCALE;
        this.heightScale = MODEL_SCALE;
        this.addLayer(new UnitGlowLayer<>(this, model));
    }

    @Override
    public RenderType getRenderType(T entity, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                                    VertexConsumer consumer, int packedLight, ResourceLocation texture) {
        return RenderType.entityCutoutNoCull(texture);
    }

    /** 레벨에 따라 커진 몸집과 높은 장식까지 더한 키(블록) */
    public float modelHeight(T entity) {
        return entity.getBbHeight() * TurretLook.scale(entity) + StageScales.headgear(this.name, entity);
    }

    protected float nameTagHeight(T entity) {
        return this.modelHeight(entity) + 0.5F;
    }

    /** 쓰러지는 동작이 따로 있으니 바닐라처럼 옆으로 눕히지 않습니다. */
    @Override
    protected float getDeathMaxRotation(T entity) {
        return 0.0F;
    }

    /** 맞은 순간에만 붉게. 쓰러지는 내내 붉어지지는 않게 합니다. */
    @Override
    public int getOverlay(T entity, float u) {
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(entity.hurtTime > 0));
    }
}
