package changmin.changmin_villager_turret.dare.backroom;

import changmin.changmin_villager_turret.roulette.Fx;

import java.util.Locale;

/** 웨이브에 거는 내기. 순서가 저장되는 번호입니다. */
public enum Bet {

    LOSE_NONE(2.0D, Fx.ONE_LIFE), LEAVE_NONE(1.5D, Fx.LEAVE_NONE), KEEP_MINER(3.0D, Fx.HUNGRY_MINER), NO_HERO(3.0D, Fx.LONELY_NIGHT);

    public static final int[] STAKES = {8, 16, 32, 64};

    /** 이겼을 때 돌려받는 배수 */
    public final double times;
    public final Fx icon;

    Bet(double times, Fx icon) {
        this.times = times;
        this.icon = icon;
    }

    public static Bet byId(int id) {
        return values()[Math.floorMod(id, values().length)];
    }

    public int prize(int stake) {
        return (int) Math.round(stake * this.times);
    }

    public String key() {
        return "bet." + this.name().toLowerCase(Locale.ROOT);
    }
}
