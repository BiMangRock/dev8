package changmin.changmin_villager_turret.seolya;

import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;

import java.util.Arrays;
import java.util.List;

/** 설야이 한 번씩 하는 동작과, 그 동작에서 일이 벌어지는 때(초). 때는 도안의 동작에서 잰 값입니다. */
enum SeolyaMove {
    HURT("hurt", 0.8D),
    /** 고드름 던지기: 왼손, 오른손. 손을 떠나는 때 */
    THROW1("attack1", 0.95D, 0.35D),
    THROW2("attack2", 0.95D, 0.35D),
    /** 서리 물결: 퍼지는 때 */
    FROST("frost", 1.3D, 0.47D),
    /** 검은 얼음 손: 땅에서 솟는 때 */
    HAND("hand", 2.0D, 0.5D),
    /** 첫눈: 얼음 조각이 하늘에 닿는 때 */
    SNOW("snow", 2.0D, 0.95D),
    /** 동백 겨울잠: 꽃이 돋는 때, 닫히는 때, 피어나는 때 */
    BUD("bud", 3.3D, 0.35D, 1.1D, 2.35D),
    /** 온 세상 겨울: 겨울이 번지는 때 */
    WINTER("winter", 3.0D, 0.55D),
    /** 끝 자세로 잠시 멈췄다가 부서집니다. */
    DEATH("death", 4.0D);

    static final UnitAnimationSet SET = new UnitAnimationSet(List.of(), Arrays.stream(values()).map(move -> move.action).toList());

    final UnitAction action;
    private final int[] beats;

    SeolyaMove(String animation, double seconds, double... beats) {
        this.action = new UnitAction(animation, seconds);
        this.beats = Arrays.stream(beats).mapToInt(SeolyaMove::tick).toArray();
    }

    static int tick(double seconds) {
        return UnitAnimator.TRANSITION_TICKS + (int) Math.round(seconds * 20.0D);
    }

    int ticks() { return tick(this.action.seconds()); }

    boolean isThrow() { return this == THROW1 || this == THROW2; }

    int beatAt(int index) { return this.beats[index]; }

    /** 이 틱에 벌어지는 일의 번호. 없으면 -1 */
    int beat(int tick) {
        for (int i = 0; i < this.beats.length; i++) if (this.beats[i] == tick) return i;
        return -1;
    }
}
