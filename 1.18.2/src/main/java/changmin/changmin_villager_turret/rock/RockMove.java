package changmin.changmin_villager_turret.rock;

import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;

import java.util.Arrays;
import java.util.List;

/** 바우가 한 번씩 하는 동작과, 그 동작에서 일이 벌어지는 때(초). 때는 도안의 동작에서 잰 값입니다. */
enum RockMove {
    HURT("hurt", 0.8D),
    /** 돌팔매: 돌 다섯이 손을 떠나는 때 */
    THROW("attack", 2.0D, 0.3D, 0.5D, 0.7D, 0.9D, 1.14D),
    /** 주먹이 땅에 닿는 때, 앞쪽 땅이 솟는 때 */
    SLAM("slam", 1.7D, 0.56D, 0.68D),
    /** 돌탑이 쌓이기 시작하는 때 */
    BUILD("build", 1.7D, 0.12D),
    /** 바위가 올라오기 시작하는 때, 주먹에 맞는 때 */
    ROLL("roll", 1.9D, 0.26D, 0.98D),
    /** 산이 솟기 시작하는 때 */
    RIDGE("ridge", 3.0D, 0.62D),
    DEATH("death", 2.6D);

    static final UnitAnimationSet SET = new UnitAnimationSet(List.of(), Arrays.stream(values()).map(move -> move.action).toList());

    final UnitAction action;
    private final int[] beats;

    RockMove(String animation, double seconds, double... beats) {
        this.action = new UnitAction(animation, seconds);
        this.beats = Arrays.stream(beats).mapToInt(RockMove::tick).toArray();
    }

    static int tick(double seconds) {
        return UnitAnimator.TRANSITION_TICKS + (int) Math.round(seconds * 20.0D);
    }

    int ticks() { return tick(this.action.seconds()); }

    int beatAt(int index) { return this.beats[index]; }

    /** 이 틱에 벌어지는 일의 번호. 없으면 -1 */
    int beat(int tick) {
        for (int i = 0; i < this.beats.length; i++) if (this.beats[i] == tick) return i;
        return -1;
    }
}
