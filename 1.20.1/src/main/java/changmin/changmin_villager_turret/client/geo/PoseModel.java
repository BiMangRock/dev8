package changmin.changmin_villager_turret.client.geo;

import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/** 동작 위에 직접 뼈를 더 움직여도 자세가 쌓이지 않는 모델. 엔티티에 묶이지 않은 모델의 자세도 잡습니다. */
public abstract class PoseModel<T extends GeoAnimatable> extends GeoModel<T> {

    /** 직접 움직인 뼈는 GeckoLib이 제자리로 되돌리지 않으므로, 자세를 새로 잡기 전에 그 표시를 지웁니다. */
    private void forget() {
        this.getAnimationProcessor().getRegisteredBones().forEach(CoreGeoBone::resetStateChanges);
    }

    @Override
    public void handleAnimations(T entity, long instanceId, AnimationState<T> state) {
        this.forget();
        super.handleAnimations(entity, instanceId, state);
    }

    /** 동작을 시작한 지 ticks가 지난 자세를 잡습니다. ticks는 줄어들지 않아야 합니다. */
    public void pose(T piece, double ticks) {
        this.getBakedModel(this.getModelResource(piece));
        if (this.getAnimationProcessor().getRegisteredBones().isEmpty()) return;
        this.forget();
        AnimatableManager<T> manager = piece.getAnimatableInstanceCache().getManagerForId(0L);
        if (manager.getFirstTickTime() == -1.0D) manager.startedAt(0.0D);
        manager.updatedAt(ticks);
        AnimationState<T> state = new AnimationState<>(piece, 0.0F, 0.0F, 0.0F, false);
        state.animationTick = ticks;
        state.setData(DataTickets.TICK, ticks);
        this.getAnimationProcessor().preAnimationSetup(piece, ticks);
        this.getAnimationProcessor().tickAnimation(piece, this, manager, ticks, state, this.crashIfBoneMissing());
    }
}
