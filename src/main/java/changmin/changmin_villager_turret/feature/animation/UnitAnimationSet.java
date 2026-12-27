package changmin.changmin_villager_turret.feature.animation;

import java.util.List;

/**
 * 한 종류의 터렛·소환수가 쓰는 동작 모음.
 *
 * @param idles   쉴 때 가끔 섞어 트는 동작 (기본 idle 제외)
 * @param actions 서버가 시키면 한 번 재생하는 동작. 순서가 곧 번호이고 최대 15개
 */
public record UnitAnimationSet(List<UnitAction> idles, List<UnitAction> actions) {

    /** 터렛 11종 공통: 레벨업, 맞음 */
    public static final UnitAction CHEER = new UnitAction("cheer", 2.2D);
    public static final UnitAction HURT = new UnitAction("hurt", 1.3D);

    /** 터렛 쓰러짐 길이(틱). 이 시간 뒤에 사라집니다. */
    public static final int TURRET_DEATH_TICKS = 96;

    /** 터렛용: 레벨업과 맞는 동작이 저절로 들어갑니다. */
    public static UnitAnimationSet turret(List<UnitAction> idles, UnitAction... actions) {
        UnitAction[] all = new UnitAction[actions.length + 2];
        all[0] = CHEER;
        all[1] = HURT;
        System.arraycopy(actions, 0, all, 2, actions.length);
        return new UnitAnimationSet(idles, List.of(all));
    }

    public static UnitAnimationSet of(UnitAction... actions) {
        return new UnitAnimationSet(List.of(), List.of(actions));
    }
}
