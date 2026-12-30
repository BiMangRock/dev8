package changmin.changmin_villager_turret.swallow;

import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;

import java.util.Arrays;
import java.util.List;

/** 밤제비가 한 번씩 하는 동작과, 그 동작에서 일이 벌어지는 때(초). 때는 도안의 동작에서 잰 값입니다. */
enum SwallowMove {
    HURT("hurt", 0.8D),
    KNIVES("attack", 1.5D, 0.46D),
    DASH("dash", 1.0D, 0.36D),
    FLIP("flip", 1.45D, 0.30D, 0.96D),
    SPIN("spin", 1.25D, 0.28D, 0.55D),
    /** 연속 사냥에서 이어지는 돌진 셋: 낮게 파고들기, 몸을 틀어 꿰뚫기, 뛰어올라 내리찍기 */
    RUSH1("rush1", 0.62D, 0.28D),
    RUSH2("rush2", 0.60D, 0.24D),
    RUSH3("rush3", 0.80D, 0.30D),
    HUNT("hunt", 1.0D, 0.54D),
    /** 밤사냥에서 스쳐 지나가며 베기. 돌진 셋의 가운데 토막 */
    PASS1("pass1", 0.32D, 0.10D),
    PASS2("pass2", 0.32D, 0.10D),
    PASS3("pass3", 0.32D, 0.10D),
    FINALE("hunt_end", 2.0D, 0.95D),
    DEATH("death", 2.6D);

    static final UnitAnimationSet SET = new UnitAnimationSet(List.of(), Arrays.stream(values()).map(move -> move.action).toList());

    final UnitAction action;
    private final int[] beats;

    SwallowMove(String animation, double seconds, double... beats) {
        this.action = new UnitAction(animation, seconds);
        this.beats = Arrays.stream(beats).mapToInt(SwallowMove::tick).toArray();
    }

    static int tick(double seconds) {
        return UnitAnimator.TRANSITION_TICKS + (int) Math.round(seconds * 20.0D);
    }

    int ticks() { return tick(this.action.seconds()); }

    int firstBeat() { return this.beats[0]; }

    /** 이 틱에 벌어지는 일의 번호. 없으면 -1 */
    int beat(int tick) {
        for (int i = 0; i < this.beats.length; i++) if (this.beats[i] == tick) return i;
        return -1;
    }
}
