package changmin.changmin_villager_turret.roulette;

import net.minecraft.network.chat.MutableComponent;
import changmin.changmin_villager_turret.feature.zombie.RetiredMobs;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 룰렛에 나오는 것 201가지와 심연에서만 나오는 저주 19가지. 내용과 숫자는 src/main/parts/roulette/정한값.md에 있습니다.
 * 순서가 그림 번호이자 저장 번호라서, 새것은 맨 뒤에 더해야 합니다.
 */
public enum Fx {

    // 나쁜 효과: 기본
    MORE_FOES(Section.S4_1, 0, 0, null),
    FAST_FOES(Section.S4_1, 0, 0, null),
    BIG_FOES(Section.S4_1, 0, 0, null),
    TOUGH_FOES(Section.S4_1, 0, 0, null),
    QUICK_FOES(Section.S4_1, 0, 0, null),
    STRONG_FOES(Section.S4_1, 0, 0, null),
    FOE_SHIELD(Section.S4_1, 0, 0, null),
    STAR_START(Section.S4_1, 0, 0, null),
    FOE_ARMOR(Section.S4_1, 0, 0, null),
    UNMOVED(Section.S4_1, 0, 0, null),
    LONGER_FIGHT(Section.S4_1, 0, 0, null),

    // 적이 이상해지는 것
    BEANSPROUT(Section.S4_2, 1, 0, null),
    TINY_SQUAD(Section.S4_2, 1, 0, null),
    HOPPERS(Section.S4_2, 1, 0, null),
    SHIELD_WALL(Section.S4_2, 1, 0, null),
    SAME_FACE(Section.S4_2, 1, 0, null),
    LAST_DROP(Section.S4_2, 2, 0, null),
    SPLIT(Section.S4_2, 2, 0, null),
    BLOOD_THIRST(Section.S4_2, 2, 0, null),
    TIME_BOMB(Section.S4_2, 2, 0, null),
    CURSED_DOLL(Section.S4_2, 2, 0, null),
    SWAP_PLACES(Section.S4_2, 2, 0, null),
    BURROWERS(Section.S4_2, 2, 0, null),
    SECOND_LIFE(Section.S4_2, 3, 0, null),
    GIANT_MARCH(Section.S4_2, 3, 0, null),
    RAGE_END(Section.S4_2, 3, 0, null),

    // 별과 특성
    TRAIT_DAY(Section.S4_3, 1, 0, null),
    THORN_COAT(Section.S4_3, 1, 0, null),
    INVISIBLE_CLOAK(Section.S4_3, 2, 0, null),
    PLAGUE(Section.S4_3, 2, 0, null),
    STAR_EATER(Section.S4_3, 2, 0, null),
    WINGED_NIGHT(Section.S4_3, 3, 0, null),
    IMMUNITY_DAY(Section.S4_3, 3, 0, null),
    TWIN_FEST(Section.S4_3, 3, 0, null),
    FIVE_STAR(Section.S4_3, 3, 0, null),

    // 새 좀비와 보스
    MEDICS(Section.S4_4, 1, 0, null),
    MAGGOT_FIELD(Section.S4_4, 1, 0, null),
    BAT_CLOUD(Section.S4_4, 1, 0, null),
    COMMANDER_FLAG(Section.S4_4, 2, 0, null),
    ASSASSIN_MARK(Section.S4_4, 2, 0, null),
    CREAKING_WOODS(Section.S4_4, 2, 0, null),
    FALLEN_SKY(Section.S4_4, 2, 0, null),
    RIB_PRISON(Section.S4_4, 2, 0, null),
    UNINVITED_BOSS(Section.S4_4, 3, 0, null),
    BOSS_BROTHERS(Section.S4_4, 3, 0, null),
    APOSTLE_PRAYER(Section.S4_4, 3, 0, null),

    // 터렛이 힘들어지는 것
    HEAVY_HANDS(Section.S4_5, 1, 0, null),
    SHORT_ARMS(Section.S4_5, 1, 0, null),
    SCARED_TURRETS(Section.S4_5, 1, 0, null),
    HUNGRY_MINER(Section.S4_5, 1, 0, null),
    TURRET_NAP(Section.S4_5, 2, 0, null),
    GLASS_TURRETS(Section.S4_5, 2, 0, null),
    DRY_HEARTS(Section.S4_5, 2, 0, null),
    ODD_TARGET(Section.S4_5, 2, 0, null),
    STRIKE(Section.S4_5, 2, 0, null),
    TANGLED_FATE(Section.S4_5, 2, 0, null),
    SHUFFLE(Section.S4_5, 2, 0, null),
    SILENT_MAGIC(Section.S4_5, 3, 0, null),
    COLD_COMBO(Section.S4_5, 3, 0, null),

    // 나와 영웅이 힘들어지는 것
    HEAVY_SHOES(Section.S4_6, 1, 0, null),
    RUMBLING(Section.S4_6, 1, 0, null),
    CLOSED_SHOP(Section.S4_6, 1, 0, null),
    DEVIL_TAG(Section.S4_6, 2, 0, null),
    COTTON_BAT(Section.S4_6, 2, 0, null),
    SLEEPY_HERO(Section.S4_6, 2, 0, null),
    ONE_LIFE(Section.S4_6, 2, 0, null),
    LONELY_NIGHT(Section.S4_6, 3, 0, null),

    // 싸움터와 규칙
    THICK_FOG(Section.S4_7, 1, 0, null),
    STICKY_GROUND(Section.S4_7, 1, 0, null),
    HIDDEN_BOARD(Section.S4_7, 1, 0, null),
    DOUBLE_TROUBLE(Section.S4_7, 2, 0, null),
    ALL_SIDES(Section.S4_7, 2, 0, null),
    FAKE_REST(Section.S4_7, 2, 0, null),
    LEAVE_NONE(Section.S4_7, 2, 0, null),
    GUARD_JAR(Section.S4_7, 2, 0, null),
    GREEDY_DEVIL(Section.S4_7, 2, 0, null),
    FIRE_RAIN(Section.S4_7, 3, 0, null),
    ONRUSH(Section.S4_7, 3, 0, null),

    // 하드에서만 나오는 나쁜 효과
    STARVING_PACK(Section.S4_8, 3, 0, null),
    LEARNING_FOES(Section.S4_8, 3, 0, null),
    CUT_HEALING(Section.S4_8, 3, 0, null),
    STAR_LEGACY(Section.S4_8, 3, 0, null),
    ENDLESS_CLOCK(Section.S4_8, 3, 0, null),
    DEVIL_WATCH(Section.S4_8, 3, 0, null),

    // 이지의 좋은 효과: 기본
    TURRET_POWER(Section.S5_1, 0, 0, null),
    TURRET_SPEED(Section.S5_1, 0, 0, null),
    TURRET_RANGE(Section.S5_1, 0, 0, null),
    TURRET_HEALTH(Section.S5_1, 0, 0, null),
    TURRET_SHIELD(Section.S5_1, 0, 0, null),
    MORE_HEALING(Section.S5_1, 0, 0, null),
    CRITICAL(Section.S5_1, 0, 0, null),
    MORE_XP(Section.S5_1, 0, 0, null),
    MORE_EMERALDS(Section.S5_1, 0, 0, null),
    BONUS_TOKENS(Section.S5_1, 0, 0, null),

    // 그 터렛이 있을 때만
    HUNTER_SENSE(Section.S5_2, 1, 0, Home.VILLAGER),
    GOOD_HARVEST(Section.S5_2, 1, 0, Home.FARMER),
    BONANZA(Section.S5_2, 2, 0, Home.MINER),
    RETURNING_SPEAR(Section.S5_2, 2, 0, Home.TRIDENT),
    WAR_HORN(Section.S5_2, 2, 0, Home.TANKER),
    MIRACLE_TOUCH(Section.S5_2, 2, 0, Home.HEALER),
    FIRM_CORE(Section.S5_2, 2, 0, Home.PLASMA),
    QUEEN_BEE(Section.S5_2, 2, 0, Home.BEE),
    SNOWMAN_ARMY(Section.S5_2, 2, 0, Home.SNOW_GOLEM),
    RESTLESS_STORM(Section.S5_2, 3, 0, Home.LIGHTNING),
    GIANT_GOLEM(Section.S5_2, 3, 0, Home.IRON_GOLEM),

    // 터렛 모두에게
    WIDE_AWAKE(Section.S5_3, 1, 0, null),
    LAST_HIT_JOY(Section.S5_3, 1, 0, null),
    BEST_PALS(Section.S5_3, 1, 0, null),
    UPGRADED_NIGHT(Section.S5_3, 2, 0, null),
    YOUNGEST_REVOLT(Section.S5_3, 2, 0, null),
    ENDURE_STAMP(Section.S5_3, 2, 0, null),
    REVENGE_FLAME(Section.S5_3, 2, 0, null),
    ALL_CARRY(Section.S5_3, 3, 0, null),
    ONE_MORE_SHOT(Section.S5_3, 3, 0, null),
    GIANT_TURRET(Section.S5_3, 3, 0, null),

    // 조합 공격
    LASTING_MARKS(Section.S5_4, 1, 0, null),
    WET_START(Section.S5_4, 2, 0, null),
    ICE_HEART(Section.S5_4, 2, 0, null),
    AUTO_COMBO(Section.S5_4, 2, 0, null),
    COMBO_BLAST(Section.S5_4, 3, 0, null),

    // 영웅과 도우미
    THREE_COPIES(Section.S5_5, 1, 0, null),
    BRAVE_MERCHANT(Section.S5_5, 1, 0, null),
    GODDESS_VISIT(Section.S5_5, 2, 0, null),
    HEART_BOMBING(Section.S5_5, 2, 0, null),
    BETRAYAL(Section.S5_5, 2, 0, null),
    BAT_OUTING(Section.S5_5, 2, 0, null),
    DEVIL_HELPER(Section.S5_5, 2, 0, null),
    HERO_DAY(Section.S5_5, 3, 0, null),
    QUEEN_PURSE(Section.S5_5, 3, 0, null),

    // 조각상과 배너
    WAVING_BANNER(Section.S5_6, 1, 0, null),
    WIDER_LAND(Section.S5_6, 1, 0, null),
    STATUE_NIGHT(Section.S5_6, 2, 0, null),
    GOLEM_AWAKE(Section.S5_6, 2, 0, null),
    DANCING_CREEPER(Section.S5_6, 2, 0, null),

    // 내가 강해지는 것
    LIGHT_SHOES(Section.S5_7, 1, 0, null),
    MAGNET_HAND(Section.S5_7, 1, 0, null),
    DEVIL_SWORD(Section.S5_7, 2, 0, null),
    SECOND_HEART(Section.S5_7, 2, 0, null),
    STAFF_RENTAL(Section.S5_7, 3, 0, null),

    // 적이 손해 보는 것
    COWARD_ZOMBIES(Section.S5_8, 1, 0, null),
    SLIPPERY_FEET(Section.S5_8, 1, 0, null),
    INFIGHTING(Section.S5_8, 2, 0, null),
    FIREWORK_ZOMBIES(Section.S5_8, 2, 0, null),
    DEVIL_SCALE(Section.S5_8, 2, 0, null),
    CHAIN_FUNERAL(Section.S5_8, 3, 0, null),

    // 깬 뒤에 받는 것 (이지와 하드)
    ONE_MEDAL(Section.S5_9, 1, 0, null),
    REGULAR_STAMP(Section.S5_9, 1, 0, null),
    REDRAW(Section.S5_9, 1, 0, null),
    BETTER_CHEST(Section.S5_9, 2, 0, null),
    ONE_OF_FOUR(Section.S5_9, 2, 0, null),
    TREASURE_PICNIC(Section.S5_9, 2, 0, null),
    MARKET_INVITE(Section.S5_9, 2, 0, null),
    KILL_COUNT(Section.S5_9, 2, 0, null),
    PICK_ANOTHER(Section.S5_9, 3, 0, null),
    STATUE_PROMISE(Section.S5_9, 3, 0, null),
    ONE_BANNER(Section.S5_9, 3, 0, null),
    BOSS_RELIC(Section.S5_9, 3, 0, null),

    // 하드 보상: 돈
    FAT_POCKET(Section.S6_1, 1, 0, null),
    PRICEY_MEAT(Section.S6_1, 1, 0, null),
    STAR_PRICE(Section.S6_1, 2, 0, null),
    DEVIL_INTEREST(Section.S6_1, 2, 0, null),
    ON_CREDIT(Section.S6_1, 2, 0, null),
    CONDENSED_LURE(Section.S6_1, 3, 0, null),
    GOLD_RAIN(Section.S6_1, 3, 0, null),

    // 하드 보상: 경험치와 토큰
    XP_BOTTLES(Section.S6_2, 1, 0, null),
    LATE_GRADUATION(Section.S6_2, 2, 0, null),
    EVEN_SHARE(Section.S6_2, 2, 0, null),
    TOKEN_SET(Section.S6_2, 2, 0, null),
    ALL_STEP_UP(Section.S6_2, 3, 0, null),
    TOKEN_PROMOTION(Section.S6_2, 3, 0, null),

    // 하드 보상: 장비
    LIKE_NEW(Section.S6_3, 1, 0, null),
    DIAMOND_PAIR(Section.S6_3, 2, 0, null),
    BOW_AND_SWORD(Section.S6_3, 2, 0, null),
    UNDYING_TOTEM(Section.S6_3, 2, 0, null),
    NETHERITE_PAIR(Section.S6_3, 3, 0, null),
    DEVIL_GEAR(Section.S6_3, 3, 0, null),
    SKY_WINGS(Section.S6_3, 3, 0, null),

    // 하드 보상: 마법부여
    OLD_BOOK(Section.S6_4, 1, 0, null),
    THREE_BOOKS(Section.S6_4, 2, 0, null),
    ENCHANT_UP(Section.S6_4, 2, 0, null),
    TRANSCRIBE(Section.S6_4, 2, 0, null),
    FILL_GAP(Section.S6_4, 2, 0, null),
    TOP_BOOK(Section.S6_4, 3, 0, null),
    DEVIL_LIBRARY(Section.S6_4, 3, 0, null),

    // 하드 보상: 귀한 물건
    HERO_TICKET(Section.S6_5, 2, 0, null),
    POTION_SET(Section.S6_5, 2, 0, null),
    REVIVAL_BELL(Section.S6_5, 2, 0, null),
    TROPHY(Section.S6_5, 3, 0, null),
    DIAMOND_TREASURE(Section.S6_5, 3, 0, null),
    GOLDEN_BAT_EGG(Section.S6_5, 3, 0, null),

    // 특별 칸
    SPIN_AGAIN(Section.S7, 0, 8, null),
    BLANK(Section.S7, 0, 8, null),
    DOUBLE_UP(Section.S7, 0, 4, null),
    QUESTION(Section.S7, 0, 4, null),
    RELAY(Section.S7, 0, 4, null),
    DEVIL_BET(Section.S7, 0, 4, null),
    DEVIL_MISTAKE(Section.S7, 0, 2, null),
    UPSIDE_DOWN(Section.S7, 0, 2, null),
    ANGEL_MEDDLES(Section.S7, 0, 2, null),
    HELL_GATE(Section.S7, 0, 1, null),
    JACKPOT(Section.S7, 0, 1, null),

    // 심연에서만 나오는 저주
    SKY_DROP(Section.S8, 3, 0, null),
    DEATH_SENTENCE(Section.S8, 3, 0, null),
    CHICKEN_JOCKEY(Section.S8, 1, 0, null),
    YAREU(Section.S8, 1, 0, null),
    BIG_HEADS(Section.S8, 1, 0, null),
    MY_FACE(Section.S8, 1, 0, null),
    WORKOUT(Section.S8, 2, 0, null),
    RETURNED_BOSS(Section.S8, 2, 0, null),
    TAKE_THE_L(Section.S8, 2, 0, null),
    ESCAPED_WOLF(Section.S8, 2, 0, null),
    ONE_TARGET(Section.S8, 3, 0, null),
    REFLECT(Section.S8, 3, 0, null),
    REAL_LIFE(Section.S8, 3, 0, null),
    DOUBLE_DOWN(Section.S8, 3, 0, null),
    RED_LIGHT(Section.S8, 3, 0, null),
    DEVIL_PICKS(Section.S8, 3, 0, null),
    NOT_ME(Section.S8, 3, 0, null),
    COIN_FLIP(Section.S8, 3, 0, null),
    ALL_A_DREAM(Section.S8, 3, 0, null);

    /** 아이디어 글의 묶음. S4는 나쁜 것, S5와 S6은 좋은 것, S7은 특별 칸, S8은 심연의 저주(룰렛에는 나오지 않음) */
    public enum Section {
        S4_1, S4_2, S4_3, S4_4, S4_5, S4_6, S4_7, S4_8, S5_1, S5_2, S5_3, S5_4, S5_5, S5_6, S5_7, S5_8, S5_9, S6_1, S6_2, S6_3, S6_4, S6_5, S7, S8
    }

    /** 이 터렛이 있어야 나오는 것 */
    public enum Home { VILLAGER, FARMER, MINER, TRIDENT, TANKER, HEALER, PLASMA, BEE, SNOW_GOLEM, LIGHTNING, IRON_GOLEM }

    public static final int WEAK = 1;
    public static final int NORMAL = 2;
    public static final int STRONG = 3;

    private static final Fx[] VALUES = values();

    public final Section section;
    /** 정해진 세기. 0이면 세 가지 세기가 모두 있습니다. */
    private final int grade;
    /** 특별 칸이 나오는 정도 */
    public final int luck;
    @Nullable
    public final Home home;

    Fx(Section section, int grade, int luck, @Nullable Home home) {
        this.section = section;
        this.grade = grade;
        this.luck = luck;
        this.home = home;
    }

    public static Fx byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }

    public static Fx byName(String id) {
        return Arrays.stream(VALUES).filter(fx -> fx.id().equals(id)).findFirst().orElse(BLANK);
    }

    /** 그 갈래에서 나올 수 있는 것. 게임에서 뺀 좀비를 부르는 것은 들어가지 않습니다. */
    public static List<Fx> in(Section... sections) {
        List<Section> wanted = List.of(sections);
        return Arrays.stream(VALUES).filter(fx -> wanted.contains(fx.section) && !RetiredMobs.isRetired(fx)).toList();
    }

    public boolean isBad() {
        return this.section.compareTo(Section.S4_8) <= 0 || this.section == Section.S8;
    }

    public boolean isSpecial() {
        return this.section == Section.S7;
    }

    /** 웨이브를 깬 뒤에 받는 물건인지 */
    public boolean isReward(boolean hard) {
        if (this == MORE_XP || this == MORE_EMERALDS) return hard;
        return this == BONUS_TOKENS || this.section.compareTo(Section.S5_9) >= 0 && this.section.compareTo(Section.S6_5) <= 0;
    }

    public boolean allows(int grade) {
        return this.grade == 0 || this.grade == grade;
    }

    public boolean hasAllGrades() {
        return this.grade == 0 && !this.isSpecial();
    }

    /** 세기가 하나뿐일 때의 그 세기 */
    public int onlyGrade() {
        return this.grade;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public MutableComponent title() {
        return Component.translatable("changmin_villager_turret.roulette.fx." + this.id());
    }

    public MutableComponent text(int grade) {
        return Component.translatable("changmin_villager_turret.roulette.fx." + this.id() + "." + (this.isSpecial() ? 0 : this.grade == 0 ? grade : this.grade));
    }
}
