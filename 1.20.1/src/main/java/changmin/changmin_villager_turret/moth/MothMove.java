package changmin.changmin_villager_turret.moth;

import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;

import java.util.Arrays;
import java.util.List;

/** 나방 마녀가 한 번씩 하는 동작과, 그 동작에서 일이 벌어지는 때(초). 때는 도안의 동작에서 잰 값입니다. */
enum MothMove {
    HURT("hurt", 0.9D),
    MOTHS("attack", 2.2D, 0.52D, 0.60D, 0.68D, 1.30D),
    LANTERN("lantern", 2.4D, 0.86D),
    POWDER("powder", 2.4D, 0.72D, 1.16D),
    COCOON("cocoon", 2.0D, 0.95D),
    CHAIN("throw", 1.7D, 0.62D),
    PULL("tug", 1.6D),
    MOON("moon", 5.0D, 0.95D),
    TAKEOFF("takeoff", 1.3D, 0.9D),
    LAND("land", 1.2D, 0.5D),
    DEATH("death", 2.2D);

    static final UnitAnimationSet SET = new UnitAnimationSet(List.of(), Arrays.stream(values()).map(move -> move.action).toList());

    final UnitAction action;
    private final int[] beats;

    MothMove(String animation, double seconds, double... beats) {
        this.action = new UnitAction(animation, seconds);
        this.beats = Arrays.stream(beats).mapToInt(MothMove::tick).toArray();
    }

    private static int tick(double seconds) {
        return UnitAnimator.TRANSITION_TICKS + (int) Math.round(seconds * 20.0D);
    }

    /** 당기는 동작에서 사슬이 팽팽해지는 틱 */
    static final int PULL_BEAT = tick(0.45D);

    int ticks() { return tick(this.action.seconds()); }

    /** 이 틱에 벌어지는 일의 번호. 없으면 -1 */
    int beat(int tick) {
        for (int i = 0; i < this.beats.length; i++) if (this.beats[i] == tick) return i;
        return -1;
    }
}
