package changmin.changmin_villager_turret.dawn;

import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;

import java.util.Arrays;
import java.util.List;

/** 여명이 한 번씩 하는 동작과, 그 동작에서 일이 벌어지는 때(초). 때는 도안의 동작에서 잰 값입니다. */
enum DawnMove {
    HURT("hurt", 0.8D),
    /** 햇살 던지기: 휘두르고, 되치고, 큰 해를 밀어냅니다. 앞 동작의 끝과 다음 동작의 처음이 같은 자세입니다. */
    THROW1("attack1", 0.6D, 0.26D),
    THROW2("attack2", 0.6D, 0.26D),
    THROW3("attack3", 1.2D, 0.52D),
    /** 해시계: 지팡이를 찍는 때 */
    DIAL("dial", 1.55D, 0.34D),
    /** 아침 장막: 솟는 때, 되돌려 보내는 때 */
    VEIL("veil", 2.1D, 0.24D, 1.52D),
    /** 해돋이 도약: 뛰는 때, 햇살을 쏟는 때, 내려서는 때 */
    LEAP("leap", 1.8D, 0.2D, 0.86D, 1.2D),
    /** 하루해: 한낮, 해가 기울기 시작하는 때, 떨어지는 때 */
    DAY("day", 4.1D, 1.3D, 2.35D, 2.98D),
    /** 동작은 1.6초이고 끝 자세로 잠시 멈춥니다. */
    DEATH("death", 2.5D);

    static final UnitAnimationSet SET = new UnitAnimationSet(List.of(), Arrays.stream(values()).map(move -> move.action).toList());

    final UnitAction action;
    private final int[] beats;

    DawnMove(String animation, double seconds, double... beats) {
        this.action = new UnitAction(animation, seconds);
        this.beats = Arrays.stream(beats).mapToInt(DawnMove::tick).toArray();
    }

    static int tick(double seconds) {
        return UnitAnimator.TRANSITION_TICKS + (int) Math.round(seconds * 20.0D);
    }

    int ticks() { return tick(this.action.seconds()); }

    boolean isThrow() { return this == THROW1 || this == THROW2 || this == THROW3; }

    int beatAt(int index) { return this.beats[index]; }

    /** 이 틱에 벌어지는 일의 번호. 없으면 -1 */
    int beat(int tick) {
        for (int i = 0; i < this.beats.length; i++) if (this.beats[i] == tick) return i;
        return -1;
    }
}
