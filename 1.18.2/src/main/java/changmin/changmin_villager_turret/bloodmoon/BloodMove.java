package changmin.changmin_villager_turret.bloodmoon;

import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;

import java.util.Arrays;
import java.util.List;

/**
 * 적월이 한 번씩 하는 동작. 때(초)는 모두 도안의 동작에서 잰 값입니다.
 * free는 다음 일로 넘어갈 수 있는 때, hold는 몸의 자리와 방향이 풀리는 때, beats는 일이 벌어지는 때입니다.
 */
public enum BloodMove {
    HURT("hurt", 0.85D, 0.85D, 0.0D),
    /** 마검 베기: 후리기, 되돌려 쳐올리기, 내려찍기. 앞 동작의 끝과 다음 동작의 처음이 같은 자세입니다. */
    SLASH1("attack1", 0.7D, 0.62D, 0.5D, 0.37D),
    SLASH2("attack2", 0.66D, 0.58D, 0.46D, 0.33D),
    SLASH3("attack3", 1.4D, 1.05D, 0.8D, 0.49D),
    WAVE("wave", 1.6D, 1.25D, 1.0D, 0.58D),
    /** 던지는 때, 묶는 때, 당기기 시작하는 때, 다 당긴 때, 놓아주는 때 */
    CHAIN("chain", 1.9D, 1.4D, 1.4D, 0.36D, 0.6D, 0.88D, 1.12D, 1.4D),
    /** 날아오르는 때, 내려서는 때 */
    GLIDE("glide", 1.8D, 1.4D, 1.15D, 0.36D, 1.0D),
    /** 떠오르는 때, 포효하는 때, 힘을 빨아들이는 처음과 끝, 내리꽂는 때 */
    ECLIPSE("eclipse", 4.7D, 4.25D, 4.0D, 0.7D, 1.5D, 1.75D, 2.75D, 3.2D),
    /** 동작은 2.8초이고, 몸이 재로 바뀔 때까지 마지막 자세로 있도록 더 길게 잡습니다. */
    DEATH("death", 3.5D, 3.5D, 3.5D);

    static final UnitAnimationSet SET = new UnitAnimationSet(List.of(), Arrays.stream(values()).map(move -> move.action).toList());

    final UnitAction action;
    private final double free;
    private final double hold;
    private final double[] beats;

    BloodMove(String animation, double seconds, double free, double hold, double... beats) {
        this.action = new UnitAction(animation, seconds);
        this.free = free;
        this.hold = hold;
        this.beats = beats;
    }

    /** 동작의 때(초)를 시작한 뒤의 틱으로. 앞 자세에서 넘어오는 시간이 더해집니다. */
    static int tick(double seconds) {
        return UnitAnimator.TRANSITION_TICKS + (int) Math.round(seconds * 20.0D);
    }

    int freeTick() { return tick(this.free); }

    int holdTick() { return tick(this.hold); }

    /** index번째 일이 벌어지는 틱 */
    int beat(int index) { return tick(this.beats[index]); }

    /** index번째 일이 벌어지는 때(초) */
    public double beatSeconds(int index) { return this.beats[index]; }

    public String animation() { return this.action.animation(); }

    boolean isSlash() { return this == SLASH1 || this == SLASH2 || this == SLASH3; }
}
