package changmin.changmin_villager_turret.mounts;

import changmin.changmin_villager_turret.feature.animation.UnitAction;

/** 호위무사 네 가지. 영웅마다 때리는 쪽 하나, 막는 쪽 하나가 함께 옵니다. */
public enum GuardKind {
    PETAL_FAIRY("petal_fairy", true, false, new UnitAction("attack", 0.9D, 0.4D)),
    LEAF_FAIRY("leaf_fairy", true, true, new UnitAction("attack", 0.9D, 0.4D)),
    EMBER_BLADE("ember_blade", false, false, new UnitAction("attack", 0.95D, 0.42D)),
    EMBER_SHIELD("ember_shield", false, true, new UnitAction("attack", 0.95D, 0.42D));

    public final String id;
    /** 요정은 날고 기사는 걷습니다. */
    public final boolean flies;
    /** 방패를 들어 영웅이 받을 피해도 막아 줍니다. */
    public final boolean shield;
    final UnitAction attack;

    GuardKind(String id, boolean flies, boolean shield, UnitAction attack) {
        this.id = id;
        this.flies = flies;
        this.shield = shield;
        this.attack = attack;
    }
}
