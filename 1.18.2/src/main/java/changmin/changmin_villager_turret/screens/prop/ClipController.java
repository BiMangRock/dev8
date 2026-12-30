package changmin.changmin_villager_turret.screens.prop;

import net.minecraft.client.Minecraft;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;

/** 동작의 재생 위치를 GeckoLib에 맡기지 않고 {@link ClipEntity}의 시계로 정합니다. */
final class ClipController extends AnimationController<ClipEntity> {

    private final ClipEntity entity;
    private int serial = -1;

    ClipController(ClipEntity entity) {
        super(entity, "clip", 0.0F, ClipController::choose);
        this.entity = entity;
    }

    private static PlayState choose(AnimationEvent<ClipEntity> event) {
        ClipController controller = (ClipController) event.getController();
        if (controller.serial != controller.entity.clipSerial()) {
            controller.serial = controller.entity.clipSerial();
            controller.markNeedsReload();
        }
        controller.setAnimation(new AnimationBuilder().addAnimation(controller.entity.clip(), ILoopType.EDefaultLoopTypes.LOOP));
        return PlayState.CONTINUE;
    }

    @Override
    protected double adjustTick(double tick) {
        if (this.shouldResetTick) {
            this.shouldResetTick = false;
            return 0.0D;
        }
        double position = this.entity.clipPosition(Minecraft.getInstance().getFrameTime());
        if (this.currentAnimation == null) return position;
        double length = this.currentAnimation.animationLength;
        return this.entity.isLooping() ? position % length : Math.min(position, length - 0.001D);
    }
}
