package changmin.changmin_villager_turret.client.geo;

import changmin.changmin_villager_turret.api.TurretLook;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.roulette.client.ClientLooks;
import changmin.changmin_villager_turret.seolya.client.SeolyaTumble;
import changmin.changmin_villager_turret.screens.client.RisingGround;
import changmin.changmin_villager_turret.signs.client.LandingArt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;

import java.util.Objects;
import java.util.function.Function;

/**
 * 새 모습의 터렛·소환수 공통 렌더러. 이름표가 필요한 터렛은 이 클래스를 상속해 renderNameTag만 채웁니다.
 */
public class UnitGeoRenderer<T extends LivingEntity & AnimatedUnit> extends GeoEntityRenderer<T> {

    /** 도안은 바닐라보다 두 배 촘촘하게 그려져 있어 절반으로 줄여 그립니다. */
    private static final float MODEL_SCALE = 0.5F;

    private final Function<T, String> name;

    public UnitGeoRenderer(EntityRendererProvider.Context context, String name, float shadowRadius) {
        this(context, entity -> name, shadowRadius);
    }

    /** 한 몹이 여러 모습 가운데 하나를 고를 때 */
    public UnitGeoRenderer(EntityRendererProvider.Context context, Function<T, String> name, float shadowRadius) {
        super(context, new UnitGeoModel<>(name));
        this.name = name;
        this.shadowRadius = shadowRadius;
        this.widthScale = MODEL_SCALE;
        this.heightScale = MODEL_SCALE;
        this.addLayer(new UnitGlowLayer<>(this, this.modelProvider));
        this.addLayer(new changmin.changmin_villager_turret.potions.client.BottleLayer<>(this, this.modelProvider));
    }

    /** 악마의 룰렛에 걸려 커지거나 작아진 몹 */
    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        RisingGround.sink(entity, partialTick, pose);
        LandingArt.fall(entity, partialTick, pose);
        ClientLooks.scale(entity, pose);
        super.render(entity, yaw, partialTick, pose, buffers, light);
        pose.popPose();
    }

    /** 설야의 빙판에서 넘어진 몹은 몸만 눕힙니다. 이름표는 그대로 섭니다. */
    @Override
    protected void applyRotations(T entity, PoseStack pose, float age, float yaw, float partialTick) {
        SeolyaTumble.tilt(entity, partialTick, pose);
        super.applyRotations(entity, pose, age, yaw, partialTick);
    }

    @Override
    public RenderType getRenderType(T entity, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                                    VertexConsumer consumer, int packedLight, ResourceLocation texture) {
        return RenderType.entityCutoutNoCull(texture);
    }

    /**
     * 모습이 바뀌면 뼈가 달라지므로 동작 기록도 모습마다 따로 둡니다.
     * 함께 쓰면 자세를 잇는 도중에 모습이 바뀔 때 GeckoLib이 없는 뼈를 찾다가 게임이 꺼집니다.
     */
    @Override
    public Integer getUniqueID(T entity) {
        return Objects.hash(entity.getId(), this.name.apply(entity), TurretLook.stage(entity));
    }

    @Override
    public int getInstanceId(T entity) {
        return this.getUniqueID(entity);
    }

    /** 레벨에 따라 커진 몸집과 높은 장식까지 더한 키(블록) */
    public float modelHeight(T entity) {
        return entity.getBbHeight() * TurretLook.scale(entity) + StageScales.headgear(this.name.apply(entity), entity);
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
