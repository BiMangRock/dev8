package changmin.changmin_villager_turret.combat.carry;

/** 캐리 모드에서 맡는 일 */
enum CarryRole {
    /** 거리를 두고 쏩니다. */
    RANGED,
    /** 앞에 나가 막습니다. */
    TANK,
    /** 다가가 때립니다. */
    FIGHTER,
    /** 다친 아군에게 갑니다. */
    HEALER,
    /** 싸우지 않습니다. 둘레를 거닐다가 적이 다가오면 물러납니다. */
    WORKER
}
