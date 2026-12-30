package changmin.changmin_villager_turret.crane;

import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;

import java.util.Arrays;
import java.util.List;

/** 구름학이 한 번씩 하는 동작과, 그 동작에서 일이 벌어지는 때(초). 때는 도안의 동작에서 잰 값입니다. */
enum CraneMove {
    HURT("hurt", 0.8D),
    /** 부리 찌르기: 곧게, 올려, 돌아서 깊게. 앞 동작의 끝과 다음 동작의 처음이 같은 자세입니다. */
    THRUST1("attack1", 0.6D, 0.28D),
    THRUST2("attack2", 0.6D, 0.28D),
    THRUST3("attack3", 1.4D, 0.475D),
    DASH("dash", 1.15D, 0.18D),
    /** 막는 때, 되찌르는 때 */
    RIPOSTE("riposte", 1.4D, 0.1D, 0.62D),
    /** 떠오르는 때, 내리꽂는 때 */
    FALL("fall", 2.1D, 0.2D, 0.98D),
    EVADE("evade", 2.05D, 0.24D, 0.4D, 0.57D, 1.62D),
    /** 네 방향 약점: 드러내기, 번갈아 네 번 찌르기, 등을 돌리고 꽃 피우기 */
    MARK("mark", 1.1D, 0.3D),
    PIERCE1("pierce1", 0.44D, 0.17D),
    PIERCE2("pierce2", 0.44D, 0.17D),
    FINISH("finish", 2.4D, 0.66D),
    DEATH("death", 2.6D);

    static final UnitAnimationSet SET = new UnitAnimationSet(List.of(), Arrays.stream(values()).map(move -> move.action).toList());

    final UnitAction action;
    private final int[] beats;

    CraneMove(String animation, double seconds, double... beats) {
        this.action = new UnitAction(animation, seconds);
        this.beats = Arrays.stream(beats).mapToInt(CraneMove::tick).toArray();
    }

    static int tick(double seconds) {
        return UnitAnimator.TRANSITION_TICKS + (int) Math.round(seconds * 20.0D);
    }

    int ticks() { return tick(this.action.seconds()); }

    int firstBeat() { return this.beats[0]; }

    boolean isThrust() { return this == THRUST1 || this == THRUST2 || this == THRUST3; }

    boolean isPierce() { return this == PIERCE1 || this == PIERCE2; }

    /** 이 틱에 벌어지는 일의 번호. 없으면 -1 */
    int beat(int tick) {
        for (int i = 0; i < this.beats.length; i++) if (this.beats[i] == tick) return i;
        return -1;
    }
}
