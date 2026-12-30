package changmin.changmin_villager_turret.util;

import net.minecraft.world.entity.WalkAnimationState;

/** 걷는 자세 옮기기. 1.20의 걸음 상태는 값을 바로 넣을 수 없어서, 한 걸음씩 밀어 원하는 값에 맞춥니다. */
public final class WalkPose {

    private WalkPose() {}

    public static void set(WalkAnimationState walk, float speedBefore, float speed, float position) {
        walk.update(position - speed - walk.position(), 1.0F);
        walk.setSpeed(speedBefore);
        walk.update(speed, 1.0F);
    }

    public static void copy(WalkAnimationState from, WalkAnimationState to) {
        set(to, from.speed(0.0F), from.speed(), from.position());
    }

    public static void stop(WalkAnimationState walk) {
        set(walk, 0.0F, 0.0F, walk.position());
    }
}
