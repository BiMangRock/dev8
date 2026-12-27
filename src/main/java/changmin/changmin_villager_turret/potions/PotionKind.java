package changmin.changmin_villager_turret.potions;

import java.util.Locale;

/** 터렛 강화 물약 6종 */
public enum PotionKind {
    /** 공격력 */
    POWER,
    /** 재장전 */
    RELOAD,
    /** 사거리 */
    RANGE,
    /** 방어 */
    DEFENSE,
    /** 회복 */
    REGEN,
    /** 경험치 */
    WISDOM;

    public final String id = this.name().toLowerCase(Locale.ROOT);

    public String itemName() {
        return "turret_" + this.id + "_potion";
    }

    /** 자원 수확 주민은 싸우지도, 경험치를 얻지도 않아서 몸을 지키는 물약만 마십니다. */
    public boolean suitsHarvester() {
        return this == DEFENSE || this == REGEN;
    }
}
