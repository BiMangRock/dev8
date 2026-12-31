package changmin.changmin_villager_turret.dare.devil;

import changmin.changmin_villager_turret.roulette.Fx;

import java.util.Locale;

/** 등 뒤의 룰렛에서 걸리는 악마 본체의 공격. 바퀴의 칸 순서와 같습니다. */
public enum Attack {

    FIRE_RAIN(1, 3, Fx.FIRE_RAIN, "fire", 30), MINIONS(1, 2, Fx.MORE_FOES, "double", 10), CARDS(1, 2, Fx.DEVIL_PICKS, "cards", 20), ROLLER(1, 2, Fx.SPIN_AGAIN, "roll", 10),
    NAP(1, 1, Fx.TURRET_NAP, "laugh", 10), SWAP(1, 1, Fx.SWAP_PLACES, "laugh", 10), DOUBLE(1, 1, Fx.DOUBLE_UP, "double", 10), BLANK(1, 1, Fx.BLANK, "ko", 0),
    STAMP(2, 3, Fx.DOUBLE_DOWN, "slam", 0), DICE(2, 2, Fx.COIN_FLIP, "dice", 14), CLONES(2, 2, Fx.TWIN_FEST, "laugh", 16), CONTRACT(3, 3, Fx.TANGLED_FATE, "contract", 10);

    /** 이 단계부터 바퀴에 들어갑니다. */
    public final int phase;
    /** 걸리기 쉬운 정도 */
    public final int weight;
    public final Fx icon;
    /** 악마 본체의 동작 */
    final String clip;
    /** 동작을 시작하고 공격이 나가기까지(틱) */
    final int wind;

    Attack(int phase, int weight, Fx icon, String clip, int wind) {
        this.phase = phase;
        this.weight = weight;
        this.icon = icon;
        this.clip = clip;
        this.wind = wind;
    }

    public String key() {
        return "duel.attack." + this.name().toLowerCase(Locale.ROOT);
    }
}
