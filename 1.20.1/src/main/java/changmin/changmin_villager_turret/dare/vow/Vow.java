package changmin.changmin_villager_turret.dare.vow;

import changmin.changmin_villager_turret.roulette.Fx;

import java.util.Locale;

/** 웨이브 전에 스스로 거는 제한. 순서가 저장되는 번호라서 새것은 맨 뒤에 더해야 합니다. */
public enum Vow {

    FIVE_TURRETS(50, Fx.MORE_FOES), NO_HEALING(40, Fx.CUT_HEALING), NO_HEROES(30, Fx.LONELY_NIGHT), BARE_HANDS(30, Fx.COTTON_BAT),
    NO_REPAIR(20, Fx.LEAVE_NONE), NO_SHOP(10, Fx.CLOSED_SHOP), NO_POTIONS(10, Fx.POTION_SET), NO_TRAPS(10, Fx.TIME_BOMB);

    /** 터렛 5기만: 놓을 수 있는 수 */
    public static final int MOST_TURRETS = 5;
    private static final Vow[] VALUES = values();

    /** 커지는 보상(%) */
    public final int bonus;
    public final Fx icon;

    Vow(int bonus, Fx icon) {
        this.bonus = bonus;
        this.icon = icon;
    }

    public boolean in(int mask) {
        return (mask >> this.ordinal() & 1) != 0;
    }

    public int bit() {
        return 1 << this.ordinal();
    }

    public static int bonus(int mask) {
        int sum = 0;
        for (Vow vow : VALUES) if (vow.in(mask)) sum += vow.bonus;
        return sum;
    }

    public static int count(int mask) {
        return Integer.bitCount(mask & (1 << VALUES.length) - 1);
    }

    /** "2배", "1.5배"처럼 읽히는 배수 */
    public static String times(int mask) {
        return new java.text.DecimalFormat("0.#").format(1.0D + bonus(mask) / 100.0D);
    }

    public String key() {
        return "vow." + this.name().toLowerCase(Locale.ROOT);
    }
}
