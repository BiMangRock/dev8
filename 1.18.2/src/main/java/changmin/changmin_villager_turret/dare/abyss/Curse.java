package changmin.changmin_villager_turret.dare.abyss;

import net.minecraft.network.chat.TranslatableComponent;
import changmin.changmin_villager_turret.roulette.Fx;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;

/**
 * 심연에서 고르는 저주 55가지. 하는 일은 룰렛의 효과({@link Fx})가 내고, 여기서는 이름과 보상만 다릅니다.
 * 순서가 저장 번호라서, 새것은 맨 뒤에 더해야 합니다.
 */
public enum Curse {

    SKY_DROP(Fx.SKY_DROP, 40), LAST_WISH(Fx.DEATH_SENTENCE, 80, 1),

    CHICKEN(Fx.CHICKEN_JOCKEY, 10), YAREU(Fx.YAREU, 10), BIG_HEADS(Fx.BIG_HEADS, 10), MY_FACE(Fx.MY_FACE, 10), NO_RUNNING(Fx.HEAVY_SHOES, 10),
    HUNGRY(Fx.RUMBLING, 10), JUMP_MAP(Fx.HOPPERS, 10), TINY(Fx.TINY_SQUAD, 10), MILK(Fx.BEANSPROUT, 10), WHO_ARE_YOU(Fx.SAME_FACE, 10),
    OLD(Fx.HEAVY_HANDS, 10), CLOSED(Fx.CLOSED_SHOP, 10), OVERTIME(Fx.LONGER_FIGHT, 10, 0, Fx.WEAK),

    YOUNG(Fx.FAST_FOES, 20, 0, Fx.NORMAL), CLICK(Fx.QUICK_FOES, 20, 0, Fx.NORMAL), WORKOUT(Fx.WORKOUT, 20), RESTED(Fx.STRIKE, 20), LYING_DOWN(Fx.TURRET_NAP, 20),
    SWAP_SEATS(Fx.SHUFFLE, 20), FROM_GROUND(Fx.BURROWERS, 20), DELIVERY(Fx.TIME_BOMB, 20), PRISON_BREAK(Fx.RETURNED_BOSS, 20), STAY_INSIDE(Fx.RIB_PRISON, 20),
    NOT_ME_HIM(Fx.SWAP_PLACES, 20), ONE_PLUS_ONE(Fx.SPLIT, 20), GOODBYE(Fx.LAST_DROP, 20), TAKE_THE_L(Fx.TAKE_THE_L, 20), TAG(Fx.DEVIL_TAG, 20),
    MY_EMERALD(Fx.GREEDY_DEVIL, 20), FAKE_END(Fx.FAKE_REST, 20), BEHIND_YOU(Fx.ALL_SIDES, 20), CHAOS(Fx.DOUBLE_TROUBLE, 20), WOLF(Fx.ESCAPED_WOLF, 20),

    WEATHER(Fx.FIRE_RAIN, 40), NOT_OVER(Fx.SECOND_LIFE, 40), GROWN_UP(Fx.GIANT_MARCH, 40), NO_HEALING(Fx.CUT_HEALING, 40), SOLO(Fx.LONELY_NIGHT, 40),
    SEEN_IT(Fx.LEARNING_FOES, 40), FOREVER(Fx.ENDLESS_CLOCK, 40), NOT_ANGRY(Fx.RAGE_END, 40), WINGS(Fx.WINGED_NIGHT, 40), ONLY_ONE(Fx.ONE_TARGET, 40),
    REFLECT(Fx.REFLECT, 40), BROTHER(Fx.UNINVITED_BOSS, 40), REAL_LIFE(Fx.REAL_LIFE, 40),

    DOUBLE(Fx.DOUBLE_DOWN, 80, 10), RED_LIGHT(Fx.RED_LIGHT, 80, 10), THIS_CHOICE(Fx.DEVIL_PICKS, 80, 10), NOT_ME(Fx.NOT_ME, 80, 10), HALF_HALF(Fx.COIN_FLIP, 80, 10),
    GOOD_BROTHERS(Fx.BOSS_BROTHERS, 80, 10), DREAM(Fx.ALL_A_DREAM, 80, 10);

    private static final Curse[] VALUES = values();

    public final Fx fx;
    /** 더해지는 보상(%) */
    public final int bonus;
    /** 이 층부터 나옵니다. */
    public final int floor;
    public final int grade;

    Curse(Fx fx, int bonus) {
        this(fx, bonus, 0);
    }

    Curse(Fx fx, int bonus, int floor) {
        this(fx, bonus, floor, fx.onlyGrade());
    }

    Curse(Fx fx, int bonus, int floor, int grade) {
        this.fx = fx;
        this.bonus = bonus;
        this.floor = floor;
        this.grade = Math.max(1, grade);
    }

    public static Curse byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }

    private String key() {
        return "changmin_villager_turret.dare.curse." + this.name().toLowerCase(Locale.ROOT);
    }

    public MutableComponent title() {
        return new TranslatableComponent(this.key());
    }

    public MutableComponent text() {
        return new TranslatableComponent(this.key() + ".text");
    }
}
