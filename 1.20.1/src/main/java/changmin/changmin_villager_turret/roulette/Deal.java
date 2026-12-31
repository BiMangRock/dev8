package changmin.changmin_villager_turret.roulette;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * 계약 하나. 무엇이 몇 번 걸렸는지만 담고, 효과는 effect 패키지가 이것을 물어보며 냅니다.
 *
 * @param stamps   도장을 찍은 횟수
 * @param special  특별 칸. 없으면 null
 * @param hidden   물음표 때문에 무엇이 걸렸는지 숨기는지
 * @param points   나쁜 것의 점수
 * @param rewarded 좋은 것의 점수
 */
public record Deal(boolean hard, int stamps, @Nullable Fx special, List<Pick> bad, List<Pick> good, boolean hidden, int points, int rewarded) {

    /** 이만큼까지는 카드로 하나씩, 그보다 많으면 한꺼번에 쏟아서 보여 줍니다. */
    public static final int CARDS = 4;

    /** @param times 같은 것이 나온 횟수 */
    public record Pick(Fx fx, int grade, int times) {
        public Pick(Fx fx, int grade) {
            this(fx, grade, 1);
        }

        Pick more() {
            return new Pick(this.fx, this.grade, this.times + 1);
        }
    }

    public static Deal of(boolean hard, int stamps, @Nullable Fx special, List<Pick> bad, List<Pick> good) {
        return new Deal(hard, stamps, special, List.copyOf(bad), List.copyOf(good), special == Fx.QUESTION, points(bad), points(good));
    }

    public static int points(List<Pick> picks) {
        return picks.stream().mapToInt(pick -> pick.grade * pick.times).sum();
    }

    public boolean isMany() {
        return this.stamps > CARDS;
    }

    private int power() {
        return this.special == Fx.DOUBLE_UP || this.bad.stream().anyMatch(pick -> pick.fx == Fx.DOUBLE_DOWN) ? 2 : 1;
    }

    /** 거꾸로 도장이면 나쁜 것이 우리 편에게 걸립니다. */
    public boolean isReversed() {
        return this.special == Fx.UPSIDE_DOWN;
    }

    /** 걸렸으면 몇 번이나 걸렸는지, 아니면 0 */
    public int times(Fx fx) {
        if (fx.isBad() && this.isReversed()) return 0;
        int times = 0;
        for (Pick pick : fx.isBad() ? this.bad : this.good) if (pick.fx == fx) times += pick.times;
        return times * this.power();
    }

    public boolean has(Fx fx) {
        return this.times(fx) > 0;
    }

    /** 세기에 맞는 값을 모두 더합니다. 걸리지 않았으면 0 */
    public double sum(Fx fx, double weak, double normal, double strong) {
        return fx.isBad() && this.isReversed() ? 0.0D : this.total(fx, weak, normal, strong);
    }

    /** 거꾸로 걸린 나쁜 것의 값 */
    public double reversed(Fx fx, double weak, double normal, double strong) {
        return this.isReversed() ? this.total(fx, weak, normal, strong) : 0.0D;
    }

    private double total(Fx fx, double weak, double normal, double strong) {
        double total = 0.0D;
        for (Pick pick : fx.isBad() ? this.bad : this.good) {
            if (pick.fx == fx) total += pick.times * (pick.grade == Fx.WEAK ? weak : pick.grade == Fx.NORMAL ? normal : strong);
        }
        return total * this.power();
    }

    public Deal withGood(Pick pick) {
        List<Pick> more = new ArrayList<>(this.good);
        more.add(pick);
        return new Deal(this.hard, this.stamps, this.special, this.bad, List.copyOf(more), this.hidden, this.points, this.rewarded);
    }

    public Deal withoutBad(Pick pick) {
        List<Pick> less = new ArrayList<>(this.bad);
        less.remove(pick);
        return new Deal(this.hard, this.stamps, this.special, List.copyOf(less), this.good, this.hidden, this.points, this.rewarded);
    }

    /** 나온 것의 번호들. 다음 웨이브에는 잘 나오지 않게 합니다. */
    int[] fxIds() {
        return Stream.concat(this.bad.stream(), this.good.stream()).mapToInt(pick -> pick.fx.ordinal()).toArray();
    }

    // ── 저장 ──

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Hard", this.hard);
        tag.putInt("Stamps", this.stamps);
        tag.putInt("Special", this.special == null ? -1 : this.special.ordinal());
        tag.putIntArray("Bad", pack(this.bad));
        tag.putIntArray("Good", pack(this.good));
        tag.putInt("Points", this.points);
        tag.putInt("Rewarded", this.rewarded);
        return tag;
    }

    @Nullable
    public static Deal load(CompoundTag tag) {
        if (!tag.contains("Bad", Tag.TAG_INT_ARRAY)) return null;
        int special = tag.getInt("Special");
        Fx fx = special < 0 ? null : Fx.byId(special);
        return new Deal(tag.getBoolean("Hard"), tag.getInt("Stamps"), fx, unpack(tag.getIntArray("Bad")), unpack(tag.getIntArray("Good")),
                fx == Fx.QUESTION, tag.getInt("Points"), tag.getInt("Rewarded"));
    }

    static int[] pack(List<Pick> picks) {
        return picks.stream().mapToInt(pick -> pick.fx.ordinal() | pick.grade << 12 | pick.times << 16).toArray();
    }

    static List<Pick> unpack(int[] packed) {
        List<Pick> picks = new ArrayList<>();
        for (int value : packed) picks.add(new Pick(Fx.byId(value & 0xFFF), value >> 12 & 0xF, value >> 16));
        return List.copyOf(picks);
    }
}
