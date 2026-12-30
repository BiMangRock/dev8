package changmin.changmin_villager_turret.client.geo;

import changmin.changmin_villager_turret.api.TurretLook;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.processor.IBone;
import software.bernie.geckolib3.model.AnimatedGeoModel;
import software.bernie.geckolib3.model.provider.data.EntityModelData;

import java.util.function.Function;

/**
 * 파일 이름 하나로 geo·animations·textures를 찾는 모델. head 뼈가 있으면 바라보는 쪽으로 고개를 돌립니다.
 * 터렛은 레벨 단계에 따라 geo/이름_2 ~ 이름_4를 씁니다. 텍스처와 동작은 네 단계가 함께 씁니다.
 */
public class UnitGeoModel<T extends LivingEntity & AnimatedUnit> extends AnimatedGeoModel<T> {

    private static final float MAX_YAW = 70.0F;
    private static final float MAX_PITCH = 35.0F;

    private final Function<T, String> name;

    public UnitGeoModel(String name) {
        this(entity -> name);
    }

    /** 한 몹이 여러 모습 가운데 하나를 고를 때 */
    public UnitGeoModel(Function<T, String> name) {
        this.name = name;
    }

    private ResourceLocation file(T entity, String folder, String suffix) {
        return new ResourceLocation(changmin_villager_turret.MODID, folder + this.name.apply(entity) + suffix);
    }

    @Override public ResourceLocation getModelLocation(T entity) {
        int stage = TurretLook.stage(entity);
        return file(entity, "geo/", stage == 1 ? ".geo.json" : "_" + stage + ".geo.json");
    }
    @Override public ResourceLocation getAnimationFileLocation(T entity) { return file(entity, "animations/", ".animation.json"); }
    @Override public ResourceLocation getTextureLocation(T entity) { return file(entity, "textures/entity/", ".png"); }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void setCustomAnimations(T entity, int instanceId, AnimationEvent event) {
        super.setCustomAnimations(entity, instanceId, event);
        StageScales.apply(this.name.apply(entity), entity, this.getAnimationProcessor());
        if (entity.isDeadOrDying()) return;
        IBone head = this.getAnimationProcessor().getBone("head");
        if (head == null) return;
        EntityModelData look = (EntityModelData) event.getExtraDataOfType(EntityModelData.class).get(0);
        float yaw = Mth.clamp(Mth.wrapDegrees(look.netHeadYaw), -MAX_YAW, MAX_YAW);
        float pitch = Mth.clamp(look.headPitch, -MAX_PITCH, MAX_PITCH);
        head.setRotationX(head.getRotationX() + pitch * Mth.DEG_TO_RAD);
        head.setRotationY(head.getRotationY() + yaw * Mth.DEG_TO_RAD);
        changmin.changmin_villager_turret.potions.client.DrinkPose.apply(entity, this.getAnimationProcessor(), event.getPartialTick());
    }
}
