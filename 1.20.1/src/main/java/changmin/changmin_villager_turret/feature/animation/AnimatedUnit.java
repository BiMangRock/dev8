package changmin.changmin_villager_turret.feature.animation;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;

/** 새 모습으로 움직이는 터렛과 소환수. 실제 재생은 {@link UnitAnimator}가 맡습니다. */
public interface AnimatedUnit extends GeoEntity {

    UnitAnimator getAnimator();

    UnitAnimationSet animationSet();

    /** 다른 동작이 없을 때 계속 도는 동작 */
    default String baseAnimation() {
        return "idle";
    }

    /** 기본 동작을 돌리는 빠르기 */
    default double baseSpeed() {
        return 1.0D;
    }

    /** 쓰러지는 동작이 도안에 있는지 */
    default boolean hasDeathAnimation() {
        return true;
    }

    @Override
    default void registerControllers(AnimatableManager.ControllerRegistrar data) {
        data.add(new AnimationController<>(this, "main", UnitAnimator.TRANSITION_TICKS,
                event -> this.getAnimator().animate(event.getController())));
    }

    @Override
    default AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.getAnimator().factory();
    }
}
