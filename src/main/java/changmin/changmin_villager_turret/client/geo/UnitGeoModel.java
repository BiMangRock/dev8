package changmin.changmin_villager_turret.client.geo;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.processor.IBone;
import software.bernie.geckolib3.model.AnimatedGeoModel;
import software.bernie.geckolib3.model.provider.data.EntityModelData;

/** 파일 이름 하나로 geo·animations·textures를 찾는 모델. head 뼈가 있으면 바라보는 쪽으로 고개를 돌립니다. */
public class UnitGeoModel<T extends LivingEntity & AnimatedUnit> extends AnimatedGeoModel<T> {

    private static final float MAX_YAW = 70.0F;
    private static final float MAX_PITCH = 35.0F;

    private final ResourceLocation geo;
    private final ResourceLocation animation;
    private final ResourceLocation texture;

    public UnitGeoModel(String name) {
        this.geo = new ResourceLocation(changmin_villager_turret.MODID, "geo/" + name + ".geo.json");
        this.animation = new ResourceLocation(changmin_villager_turret.MODID, "animations/" + name + ".animation.json");
        this.texture = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/" + name + ".png");
    }

    @Override public ResourceLocation getModelLocation(T entity) { return this.geo; }
    @Override public ResourceLocation getAnimationFileLocation(T entity) { return this.animation; }
    @Override public ResourceLocation getTextureLocation(T entity) { return this.texture; }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void setCustomAnimations(T entity, int instanceId, AnimationEvent event) {
        super.setCustomAnimations(entity, instanceId, event);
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
