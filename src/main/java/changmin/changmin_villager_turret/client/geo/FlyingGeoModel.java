package changmin.changmin_villager_turret.client.geo;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.model.AnimatedGeoModel;
import software.bernie.geckolib3.resource.GeckoLibCache;

import java.util.Collections;
import java.util.function.Function;

/** 투사체와 잠깐 보이는 효과의 모델. 엔티티마다 쓸 파일 이름을 정할 수 있습니다. */
public class FlyingGeoModel<T extends Entity & IAnimatable> extends AnimatedGeoModel<T> {

    private final Function<T, String> name;

    public FlyingGeoModel(Function<T, String> name) {
        this.name = name;
    }

    private ResourceLocation file(T entity, String folder, String suffix) {
        return new ResourceLocation(changmin_villager_turret.MODID, folder + this.name.apply(entity) + suffix);
    }

    @Override public ResourceLocation getModelLocation(T entity) { return file(entity, "geo/", ".geo.json"); }
    @Override public ResourceLocation getAnimationFileLocation(T entity) { return file(entity, "animations/", ".animation.json"); }
    @Override public ResourceLocation getTextureLocation(T entity) { return file(entity, "textures/entity/", ".png"); }

    /**
     * GeckoLib은 생물이 아닌 엔티티의 동작을 1틱(0.05초) 단위로만 움직여서 뚝뚝 끊기고,
     * 번개처럼 0.05초마다 번쩍이는 모델은 거의 보이지 않습니다. 틱 사이의 시간까지 넣어 부드럽게 움직입니다.
     */
    @Override
    public void setCustomAnimations(T entity, int instanceId, AnimationEvent event) {
        AnimationData data = entity.getFactory().getOrCreateAnimationData(instanceId);
        double now = entity.tickCount + Minecraft.getInstance().getFrameTime();
        if (data.startTick == -1) data.startTick = now;
        data.tick = now - data.startTick;

        AnimationEvent<T> state = event == null
                ? new AnimationEvent<>(entity, 0.0F, 0.0F, 0.0F, false, Collections.emptyList()) : event;
        state.animationTick = data.tick;
        this.getAnimationProcessor().preAnimationSetup(entity, data.tick);
        if (!this.getAnimationProcessor().getModelRendererList().isEmpty()) {
            this.getAnimationProcessor().tickAnimation(entity, instanceId, data.tick, state,
                    GeckoLibCache.getInstance().parser, this.shouldCrashOnMissing);
        }
    }
}
