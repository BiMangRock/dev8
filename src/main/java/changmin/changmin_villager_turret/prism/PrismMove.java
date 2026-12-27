package changmin.changmin_villager_turret.prism;

import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;

import java.util.Arrays;

/** 프리즘 마법사가 한 번씩 하는 동작과 걸리는 시간(초). 일이 벌어지는 때는 {@link PrismSpell}에 있습니다. */
enum PrismMove {
    HURT("hurt", 1.0D),
    BEAM("attack", 1.4D),
    RAYS("rays", 2.45D),
    SPLIT("split", 2.3D),
    CAST("cast", 1.35D),
    FLASH("flash", 1.8D),
    CAGE("cage", 5.5D),
    /** 분신으로 갈라지기. 몸은 0.6초에 사라지고, 합쳐질 때 BURST로 이어집니다. */
    CLONE("cast", 1.35D),
    BURST("burst", 1.3D),
    GAZE("gaze", 4.95D),
    DEATH("death", 3.0D);

    static final UnitAnimationSet SET = new UnitAnimationSet(java.util.List.of(), Arrays.stream(values()).map(move -> move.action).distinct().toList());

    final UnitAction action;

    PrismMove(String animation, double seconds) {
        this.action = new UnitAction(animation, seconds);
    }

    /** 앞 동작에서 넘어오는 시간까지 더한 틱 */
    static int tick(double seconds) {
        return UnitAnimator.TRANSITION_TICKS + (int) Math.round(seconds * 20.0D);
    }

    int ticks() {
        return this == CLONE ? tick(PrismSpell.CLONE_JOIN - 0.14D) - UnitAnimator.TRANSITION_TICKS : tick(this.action.seconds());
    }
}
