package changmin.changmin_villager_turret.client.geo;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

import java.util.function.Function;
import software.bernie.geckolib.cache.object.BakedGeoModel;

/** 투사체와 잠깐 보이는 효과의 모델. 엔티티마다 쓸 파일 이름을 정할 수 있습니다. */
public class FlyingGeoModel<T extends Entity & GeoAnimatable> extends PoseModel<T> {

    /** 동작이 잡은 자세를 손보는 곳 */
    interface Arranger<T> {
        void arrange(BakedGeoModel model, T entity, float partialTick);
    }

    private final Function<T, String> name;
    Arranger<T> arranger = (model, entity, partialTick) -> {};

    public FlyingGeoModel(Function<T, String> name) {
        this.name = name;
    }

    private ResourceLocation file(T entity, String folder, String suffix) {
        return new ResourceLocation(changmin_villager_turret.MODID, folder + this.name.apply(entity) + suffix);
    }

    @Override public ResourceLocation getModelResource(T entity) { return file(entity, "geo/", ".geo.json"); }
    @Override public ResourceLocation getAnimationResource(T entity) { return file(entity, "animations/", ".animation.json"); }
    @Override public ResourceLocation getTextureResource(T entity) { return file(entity, "textures/entity/", ".png"); }

    @Override
    public void setCustomAnimations(T entity, long instanceId, AnimationState<T> state) {
        super.setCustomAnimations(entity, instanceId, state);
        this.arranger.arrange(this.getBakedModel(this.getModelResource(entity)), entity, state.getPartialTick());
    }
}
