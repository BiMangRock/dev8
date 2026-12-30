package changmin.changmin_villager_turret.queen;

import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;

import java.util.List;

/** 여왕이 한 번씩 하는 동작. 선 자세, 앉은 자세(_rich), 나는 자세(_fly)마다 같은 순서로 다른 동작을 씁니다. */
enum QueenMove {
    HURT, TOSS, BRIBE, VAULT, COLLECT, RISE, TWIRL, AWAKEN, DEATH;

    private static final UnitAction AWAKENING = new UnitAction("awaken", 2.7D, 1.0D);
    private static final UnitAction VAULT_FROM_THRONE = new UnitAction("vault", 3.4D, 0.9D);

    /** 맨발로 선 자세 */
    static final UnitAnimationSet STANDING = set("", new UnitAction("rise", 1.7D, 0.74D), new UnitAction("collect", 1.1D, 0.3D), VAULT_FROM_THRONE);
    /** 다음 단계가 옥좌인 2단계 */
    static final UnitAnimationSet BEFORE_THRONE = set("", new UnitAction("rise_rich", 1.7D, 0.74D), new UnitAction("collect", 1.1D, 0.3D), VAULT_FROM_THRONE);
    static final UnitAnimationSet THRONE = set("_rich", new UnitAction("collect_rich", 1.1D, 0.3D), new UnitAction("collect_rich", 1.1D, 0.3D), VAULT_FROM_THRONE);
    /** 탈것에 앉은 채로는 일어서지 않고 두 팔을 들어 금고를 부릅니다. */
    static final UnitAnimationSet MOUNTED = set("_rich", new UnitAction("collect_rich", 1.1D, 0.3D), new UnitAction("collect_rich", 1.1D, 0.3D), new UnitAction("toss_rich", 1.2D, 0.5D));
    static final UnitAnimationSet FLYING = set("_fly", new UnitAction("rise_fly", 1.7D, 0.74D), new UnitAction("twirl_fly", 1.5D, 0.55D), new UnitAction("vault_awake", 4.6D, 1.1D));

    private static UnitAnimationSet set(String pose, UnitAction rise, UnitAction twirl, UnitAction vault) {
        return new UnitAnimationSet(List.of(), List.of(new UnitAction("hurt" + pose, 0.6D), new UnitAction("toss" + pose, 1.2D, 0.5D),
                new UnitAction("bribe" + pose, 2.0D, 1.05D), vault, new UnitAction("collect" + pose, 1.1D, 0.3D), rise, twirl, AWAKENING,
                new UnitAction("death" + pose, 2.2D)));
    }
}
