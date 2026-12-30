package changmin.changmin_villager_turret.feature.animation;

import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;

/** 새 모습으로 움직이는 터렛과 소환수. 실제 재생은 {@link UnitAnimator}가 맡습니다. */
public interface AnimatedUnit extends IAnimatable {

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
    default void registerControllers(AnimationData data) {
        data.addAnimationController(new AnimationController<>(this, "main", UnitAnimator.TRANSITION_TICKS,
                event -> this.getAnimator().animate(event.getController())));
    }

    @Override
    default AnimationFactory getFactory() {
        return this.getAnimator().factory();
    }
}
