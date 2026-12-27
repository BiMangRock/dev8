package changmin.changmin_villager_turret.tide;

import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;

import java.util.Arrays;
import java.util.List;

/** 너울이 한 번씩 하는 동작과, 그 동작에서 일이 벌어지는 때(초). 때는 도안의 동작에서 잰 값입니다. */
enum TideMove {
    HURT("hurt", 0.8D),
    /** 휩쓰는 때, 내리찍는 때 */
    ATTACK("attack", 2.0D, 0.52D, 1.2D),
    STOMP("stomp", 1.6D, 0.47D),
    /** 큰 촉수가 솟는 때 */
    CALL("call", 1.8D, 0.16D),
    /** 뛰는 때, 내리치는 때 */
    LEAP("leap", 1.6D, 0.26D, 0.72D),
    /** 촉수를 던지는 때, 영혼을 잡아채는 때 */
    SOUL("soul", 2.0D, 0.36D, 0.62D),
    /** 뛰는 때, 닻을 꽂는 때 */
    WAVE("wave", 2.9D, 0.36D, 1.2D),
    DEATH("death", 2.8D);

    static final UnitAnimationSet SET = new UnitAnimationSet(List.of(), Arrays.stream(values()).map(move -> move.action).toList());

    final UnitAction action;
    private final int[] beats;

    TideMove(String animation, double seconds, double... beats) {
        this.action = new UnitAction(animation, seconds);
        this.beats = Arrays.stream(beats).mapToInt(TideMove::tick).toArray();
    }

    static int tick(double seconds) {
        return UnitAnimator.TRANSITION_TICKS + (int) Math.round(seconds * 20.0D);
    }

    int ticks() { return tick(this.action.seconds()); }

    int beatTick(int index) { return this.beats[index]; }

    /** 이 틱에 벌어지는 일의 번호. 없으면 -1 */
    int beat(int tick) {
        for (int i = 0; i < this.beats.length; i++) if (this.beats[i] == tick) return i;
        return -1;
    }
}
