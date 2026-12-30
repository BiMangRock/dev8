package changmin.changmin_villager_turret.roulette;

import changmin.changmin_villager_turret.util.Shuffle;
import net.minecraft.util.RandomSource;
import changmin.changmin_villager_turret.api.WaveMutation;
import changmin.changmin_villager_turret.roulette.Deal.Pick;
import changmin.changmin_villager_turret.roulette.Fx.Section;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.stream.Stream;

/** 룰렛에서 무엇이 나올지 고릅니다. 규칙은 아이디어 글 7번부터 10번까지를 따릅니다. */
public final class Roller {

    /**
     * 뽑을 때의 싸움터
     *
     * @param stage   웨이브 단계 1~5
     * @param farmer  쉬운 웨이브(농부)인지
     * @param homes   놓여 있는 터렛의 종류
     * @param before  바로 앞 웨이브에 나온 것
     */
    public record Scene(int stage, boolean farmer, Set<WaveMutation> mutations, Set<Fx.Home> homes, boolean hero, boolean banner, boolean areaBanner,
                        Set<Fx> statues, Set<Fx> before) {}

    private static final List<Fx> EASY_BAD = Fx.in(Section.S4_1, Section.S4_2, Section.S4_3, Section.S4_4, Section.S4_5, Section.S4_6, Section.S4_7);
    private static final List<Fx> HARD_ONLY = Fx.in(Section.S4_8);
    private static final List<Fx> HARD_BAD = join(EASY_BAD, HARD_ONLY);
    private static final List<Fx> EASY_GOOD = Fx.in(Section.S5_1, Section.S5_2, Section.S5_3, Section.S5_4, Section.S5_5, Section.S5_6, Section.S5_7, Section.S5_8, Section.S5_9);
    private static final List<Fx> BASIC_REWARDS = List.of(Fx.MORE_XP, Fx.MORE_EMERALDS, Fx.BONUS_TOKENS);
    private static final List<Fx> HARD_GOOD = join(join(BASIC_REWARDS, Fx.in(Section.S5_9)),
            Fx.in(Section.S6_1, Section.S6_2, Section.S6_3, Section.S6_4, Section.S6_5));

    /** 점수가 이만큼이면 좋은 것을 1점 더 줍니다. */
    private static final int BONUS_FROM = 5;
    private static final int MOST_GOOD = 4;
    private static final int CELLS = 12;
    private static final int TRIES = 400;
    /** 황금 박쥐 알은 아주 드물게 나옵니다. */
    private static final double EGG_CHANCE = 0.15D;

    /** 함께 나오면 안 되는 짝 (strong이면 그 쪽이 강함일 때만) */
    private record Clash(Fx a, boolean strongA, Fx b, boolean strongB) {
        boolean matches(Pick x, Pick y) {
            return is(x, this.a, this.strongA) && is(y, this.b, this.strongB) || is(y, this.a, this.strongA) && is(x, this.b, this.strongB);
        }

        private static boolean is(Pick pick, Fx fx, boolean strong) {
            return pick.fx() == fx && (!strong || pick.grade() == Fx.STRONG);
        }
    }

    private static final List<Clash> CLASHES = clashes();

    /** 잘 어울리는 짝. 이지에서 더 자주 나옵니다. */
    private static final Map<Fx, List<Fx>> PALS = Map.ofEntries(
            Map.entry(Fx.MORE_FOES, List.of(Fx.MORE_XP, Fx.FIREWORK_ZOMBIES, Fx.KILL_COUNT)),
            Map.entry(Fx.FAST_FOES, List.of(Fx.SLIPPERY_FEET, Fx.TURRET_SPEED)),
            Map.entry(Fx.BIG_FOES, List.of(Fx.GIANT_TURRET, Fx.GIANT_GOLEM)),
            Map.entry(Fx.TOUGH_FOES, List.of(Fx.CRITICAL, Fx.TURRET_POWER)),
            Map.entry(Fx.QUICK_FOES, List.of(Fx.TURRET_SHIELD, Fx.ENDURE_STAMP)),
            Map.entry(Fx.FOE_SHIELD, List.of(Fx.ONE_MORE_SHOT, Fx.TURRET_SPEED)),
            Map.entry(Fx.STAR_START, List.of(Fx.DEVIL_SCALE, Fx.BONUS_TOKENS)),
            Map.entry(Fx.LONGER_FIGHT, List.of(Fx.MORE_EMERALDS, Fx.BONANZA)),
            Map.entry(Fx.UNINVITED_BOSS, List.of(Fx.BOSS_RELIC, Fx.HERO_DAY)),
            Map.entry(Fx.TURRET_NAP, List.of(Fx.WIDE_AWAKE, Fx.DEVIL_SWORD)),
            Map.entry(Fx.LONELY_NIGHT, List.of(Fx.ALL_CARRY, Fx.BETRAYAL)),
            Map.entry(Fx.DEVIL_TAG, List.of(Fx.SECOND_HEART, Fx.THREE_COPIES)),
            Map.entry(Fx.DOUBLE_TROUBLE, List.of(Fx.BETTER_CHEST)));

    private final RandomSource random;
    private final boolean hard;
    private final Scene scene;

    public Roller(RandomSource random, boolean hard, Scene scene) {
        this.random = random;
        this.hard = hard;
        this.scene = scene;
    }

    /** 찍을 수 있는 가장 많은 횟수. 나쁜 것의 가짓수입니다. */
    public static int most(boolean hard) {
        return (hard ? HARD_BAD : EASY_BAD).size();
    }

    // ── 뽑기 ──

    /** 도장을 n번 찍었을 때. 가끔 특별 칸이 나옵니다. */
    public Deal roll(int stamps, double specialChance) {
        if (stamps > Deal.CARDS) return this.many(stamps);
        return this.random.nextDouble() < specialChance ? this.special(this.drawSpecial(), stamps) : this.plain(stamps, null);
    }

    private Fx drawSpecial() {
        List<Fx> all = Fx.in(Section.S7).stream().filter(fx -> !this.hard || fx != Fx.UPSIDE_DOWN && fx != Fx.ANGEL_MEDDLES).toList();
        int left = this.random.nextInt(all.stream().mapToInt(fx -> fx.luck).sum());
        for (Fx fx : all) if ((left -= fx.luck) < 0) return fx;
        return all.get(0);
    }

    /** 특별 칸의 규칙대로 바꿔 뽑습니다. */
    public Deal special(Fx special, int stamps) {
        return switch (special) {
            case BLANK, SPIN_AGAIN -> Deal.of(this.hard, stamps, special, List.of(), List.of());
            case HELL_GATE -> Deal.of(this.hard, stamps, special, this.bad(3, (fx, grade) -> grade == Fx.STRONG), List.of());
            case JACKPOT -> {
                List<Pick> bad = this.bad(1, (fx, grade) -> grade == Fx.WEAK);
                yield Deal.of(this.hard, stamps, special, bad, this.good(6, bad));
            }
            case DEVIL_MISTAKE -> Deal.of(this.hard, stamps, special, List.of(), this.good(3 + this.random.nextInt(3), List.of()));
            case UPSIDE_DOWN -> {
                List<Pick> bad = this.bad(2, (fx, grade) -> fx.section == Section.S4_1 && fx != Fx.LONGER_FIGHT);
                yield Deal.of(this.hard, stamps, special, bad, this.good(Deal.points(bad), List.of()));
            }
            case ANGEL_MEDDLES -> this.plain(Math.max(3, stamps), special);
            default -> this.plain(stamps, special);
        };
    }

    private Deal plain(int stamps, @Nullable Fx special) {
        for (int i = 0; ; i++) {
            List<Pick> bad = this.bad(stamps, (fx, grade) -> true);
            int points = Deal.points(bad);
            List<Pick> good = this.good(points + (points >= BONUS_FROM ? 1 : 0), bad);
            if (!good.isEmpty() || i > 20) return Deal.of(this.hard, stamps, special, bad, good);
        }
    }

    private int badGrade() {
        double r = this.random.nextDouble();
        if (this.hard) return r < 0.2D ? Fx.WEAK : r < 0.6D ? Fx.NORMAL : Fx.STRONG;
        return r < 0.5D ? Fx.WEAK : r < 0.88D ? Fx.NORMAL : Fx.STRONG;
    }

    private List<Pick> bad(int count, BiPredicate<Fx, Integer> allowed) {
        List<Pick> bad = new ArrayList<>();
        for (int i = 0; i < TRIES && bad.size() < count; i++) {
            int grade = this.badGrade();
            // 자리가 모자라면 앞 웨이브에 나온 것이나 지금은 힘이 약한 것도 받아들입니다
            boolean strict = i < TRIES / 2;
            List<Fx> list = (this.hard ? HARD_BAD : EASY_BAD).stream().filter(fx -> fx.allows(grade) && allowed.test(fx, grade)
                    && (!strict || this.fits(fx, grade) && !this.scene.before.contains(fx))).toList();
            if (list.isEmpty()) continue;
            Pick pick = new Pick(list.get(this.random.nextInt(list.size())), grade);
            if (bad.stream().noneMatch(other -> other.fx() == pick.fx() || clash(other, pick))) bad.add(pick);
        }
        return bad;
    }

    /** 점수를 꼭 맞춰 좋은 것을 고릅니다. 많아야 넷 */
    private List<Pick> good(int points, List<Pick> bad) {
        List<Fx> pals = this.hard ? List.of() : bad.stream().flatMap(pick -> PALS.getOrDefault(pick.fx(), List.of()).stream()).toList();
        for (int i = 0; i < TRIES; i++) {
            List<Pick> good = new ArrayList<>();
            int left = points;
            while (left > 0 && good.size() < MOST_GOOD) {
                int need = Math.max(1, left - 3 * (MOST_GOOD - 1 - good.size()));
                int most = Math.min(3, left);
                if (need > most) return this.pour(points, bad);
                int grade = need + this.random.nextInt(most - need + 1);
                List<Fx> list = this.goodOnes(grade, bad).filter(fx -> good.stream().noneMatch(pick -> pick.fx() == fx)
                        && !this.scene.before.contains(fx)).toList();
                List<Fx> liked = list.stream().filter(pals::contains).toList();
                if (!liked.isEmpty() && this.random.nextBoolean()) list = liked;
                if (list.isEmpty()) break;
                good.add(new Pick(this.pick(list), grade));
                left -= grade;
            }
            if (left == 0 && (this.hard || good.size() < 2 || good.stream().anyMatch(pick -> helps(pick.fx())))) return good;
        }
        return this.pour(points, bad);
    }

    private Fx pick(List<Fx> list) {
        Fx fx = list.get(this.random.nextInt(list.size()));
        return fx == Fx.GOLDEN_BAT_EGG && this.random.nextDouble() > EGG_CHANCE ? list.get(this.random.nextInt(list.size())) : fx;
    }

    private Stream<Fx> goodOnes(int grade, List<Pick> bad) {
        boolean boss = bad.stream().anyMatch(pick -> pick.fx() == Fx.UNINVITED_BOSS || pick.fx() == Fx.BOSS_BROTHERS) || !this.scene.farmer && this.scene.stage >= 4;
        return (this.hard ? HARD_GOOD : EASY_GOOD).stream().filter(fx -> fx.allows(grade) && this.fits(fx, grade)
                && (fx != Fx.BOSS_RELIC || boss) && bad.stream().noneMatch(pick -> clash(pick, new Pick(fx, grade))));
    }

    /** 도장을 다섯 번 넘게 찍었을 때. 나쁜 것이 겹치지 않게 걸리고, 점수만큼 좋은 것이 쏟아집니다. */
    private Deal many(int stamps) {
        List<Fx> left = new ArrayList<>(this.hard ? HARD_BAD : EASY_BAD);
        Shuffle.shuffle(left, this.random);
        List<Pick> bad = new ArrayList<>();
        List<Pick> late = new ArrayList<>();
        for (Fx fx : left) {
            if (bad.size() == stamps) break;
            Pick pick = new Pick(fx, fx.hasAllGrades() ? this.badGrade() : fx.onlyGrade());
            if (!this.fits(fx, pick.grade()) || bad.stream().anyMatch(other -> clash(other, pick))) late.add(pick);
            else bad.add(pick);
        }
        // 거의 전부 걸 때는 어려운 짝도, 지금은 힘이 약한 것도 피할 수 없습니다
        for (int i = 0; bad.size() < stamps && i < late.size(); i++) bad.add(late.get(i));
        int points = Deal.points(bad);
        return Deal.of(this.hard, stamps, null, bad, this.pour(points + (points >= BONUS_FROM ? 1 : 0), bad));
    }

    /** 점수가 많을 때: 모든 좋은 것을 한 바퀴씩 돌며 채웁니다. 두 바퀴째부터는 같은 것이 겹칩니다. */
    private List<Pick> pour(int points, List<Pick> bad) {
        List<Pick> good = new ArrayList<>();
        List<Fx> pool = new ArrayList<>();
        int left = points;
        for (int i = 0; i < 4000 && left > 0; i++) {
            if (pool.isEmpty()) {
                pool.addAll(this.hard ? HARD_GOOD : EASY_GOOD);
                Shuffle.shuffle(pool, this.random);
            }
            Fx fx = pool.remove(pool.size() - 1);
            int most = left;
            List<Integer> grades = Stream.of(1, 2, 3).filter(grade -> grade <= most && this.goodOnes(grade, bad).anyMatch(other -> other == fx)).toList();
            if (grades.isEmpty() || fx == Fx.GOLDEN_BAT_EGG && this.random.nextDouble() > EGG_CHANCE) continue;
            int grade = grades.get(this.random.nextInt(grades.size()));
            left -= grade;
            int same = -1;
            for (int k = 0; k < good.size(); k++) if (good.get(k).fx() == fx && good.get(k).grade() == grade) same = k;
            if (same < 0) good.add(new Pick(fx, grade));
            else good.set(same, good.get(same).more());
        }
        good.sort((a, b) -> b.grade() - a.grade());
        return good;
    }

    /** 내기에서 이겼을 때 하나 더 주는 것 */
    @Nullable
    public Pick bonus(Deal deal) {
        int grade = 1 + this.random.nextInt(2);
        List<Fx> list = this.goodOnes(grade, deal.bad()).filter(fx -> !deal.has(fx) && (this.hard || fx.isReward(false))).toList();
        return list.isEmpty() ? null : new Pick(this.pick(list), grade);
    }

    // ── 규칙 ──

    /** 싸울 때 바로 도움이 되는 것인지 */
    private static boolean helps(Fx fx) {
        return !fx.isReward(false) && !BASIC_REWARDS.contains(fx);
    }

    /** 지금 싸움터에서 힘을 쓰는 것인지 */
    private boolean fits(Fx fx, int grade) {
        if (fx.home != null && !this.scene.homes.contains(fx.home)) return false;
        if (!this.hard && fx.isBad() && grade == Fx.STRONG && this.scene.stage <= 2) return false;
        if (this.scene.farmer && fx.section == Section.S4_4) return false;
        Set<WaveMutation> mutations = this.scene.mutations;
        return switch (fx) {
            case LONELY_NIGHT, SLEEPY_HERO, HERO_DAY, HEART_BOMBING -> this.scene.hero;
            case WAVING_BANNER -> this.scene.banner;
            case WIDER_LAND -> this.scene.areaBanner;
            case STATUE_NIGHT, GOLEM_AWAKE, DANCING_CREEPER -> this.scene.statues.contains(fx);
            case SILENT_MAGIC -> this.scene.homes.contains(Fx.Home.LIGHTNING) || this.scene.homes.contains(Fx.Home.PLASMA);
            case MORE_FOES, TWIN_FEST -> !mutations.contains(WaveMutation.HORDE);
            case STAR_START -> !mutations.contains(WaveMutation.ELITE);
            case FAST_FOES -> grade != Fx.STRONG || !mutations.contains(WaveMutation.RUSH);
            case THICK_FOG -> !mutations.contains(WaveMutation.FOG);
            default -> true;
        };
    }

    private static boolean clash(Pick a, Pick b) {
        return CLASHES.stream().anyMatch(clash -> clash.matches(a, b));
    }

    private static List<Clash> clashes() {
        List<Clash> list = new ArrayList<>(List.of(
                new Clash(Fx.MORE_FOES, true, Fx.STAR_START, true), new Clash(Fx.MORE_FOES, true, Fx.TWIN_FEST, false),
                new Clash(Fx.MORE_FOES, true, Fx.SPLIT, false), new Clash(Fx.TOUGH_FOES, true, Fx.FOE_SHIELD, true),
                new Clash(Fx.FAST_FOES, true, Fx.GIANT_MARCH, false), new Clash(Fx.DRY_HEARTS, false, Fx.GLASS_TURRETS, false),
                new Clash(Fx.UNINVITED_BOSS, false, Fx.BOSS_BROTHERS, false), new Clash(Fx.CUT_HEALING, false, Fx.GLASS_TURRETS, false),
                new Clash(Fx.CUT_HEALING, false, Fx.BLOOD_THIRST, false), new Clash(Fx.ENDLESS_CLOCK, false, Fx.LONGER_FIGHT, true),
                new Clash(Fx.SILENT_MAGIC, false, Fx.IMMUNITY_DAY, false), new Clash(Fx.ONRUSH, false, Fx.LONGER_FIGHT, false),
                new Clash(Fx.DRY_HEARTS, false, Fx.MORE_HEALING, false), new Clash(Fx.CUT_HEALING, false, Fx.MORE_HEALING, false),
                new Clash(Fx.GREEDY_DEVIL, false, Fx.MAGNET_HAND, false), new Clash(Fx.HUNGRY_MINER, false, Fx.BONANZA, false),
                new Clash(Fx.HUNGRY_MINER, false, Fx.GOOD_HARVEST, false)));
        for (Fx combo : Fx.in(Section.S5_4)) list.add(new Clash(Fx.COLD_COMBO, false, combo, false));
        for (Fx hero : List.of(Fx.HERO_DAY, Fx.HEART_BOMBING)) {
            list.add(new Clash(Fx.LONELY_NIGHT, false, hero, false));
            list.add(new Clash(Fx.SLEEPY_HERO, false, hero, false));
        }
        return List.copyOf(list);
    }

    // ── 바퀴의 칸 ──

    /** 바퀴 한 면의 열두 칸을 새로 뽑습니다. 맨 끝 칸은 늘 특별 칸이고, 나올 것은 꼭 들어갑니다. */
    public int[] cells(boolean good, List<Pick> must, @Nullable Fx special) {
        List<Fx> all = good ? this.hard ? HARD_GOOD : EASY_GOOD : this.hard ? HARD_BAD : EASY_BAD;
        List<Fx> cells = new ArrayList<>();
        for (Pick pick : must) if (cells.size() < CELLS - 1 && !cells.contains(pick.fx())) cells.add(pick.fx());
        if (this.hard && !good) {
            List<Fx> dark = new ArrayList<>(HARD_ONLY);
            Shuffle.shuffle(dark, this.random);
            for (int i = 0; i < 3 && cells.size() < CELLS - 1; i++) if (!cells.contains(dark.get(i))) cells.add(dark.get(i));
        }
        while (cells.size() < CELLS - 1) {
            Fx fx = all.get(this.random.nextInt(all.size()));
            if (!cells.contains(fx)) cells.add(fx);
        }
        Shuffle.shuffle(cells, this.random);
        cells.add(special == null ? Fx.QUESTION : special);
        return cells.stream().mapToInt(Enum::ordinal).toArray();
    }

    static int cellOf(int[] cells, Fx fx) {
        for (int i = 0; i < cells.length; i++) if (cells[i] == fx.ordinal()) return i;
        return 0;
    }

    private static List<Fx> join(List<Fx> a, List<Fx> b) {
        return Stream.concat(a.stream(), b.stream()).toList();
    }
}
