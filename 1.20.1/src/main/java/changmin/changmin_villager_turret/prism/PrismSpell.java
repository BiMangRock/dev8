package changmin.changmin_villager_turret.prism;

import net.minecraft.util.RandomSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 지금 쓰는 스킬 하나. 서버가 정해서 보내고, 서버의 판정과 화면의 빛이 같은 시각과 같은 자리를 씁니다.
 * 시각은 모두 스킬을 시작한 뒤의 초이고, 도안의 장면에서 잰 값입니다.
 *
 * @param time   시작한 게임 시각(틱)
 * @param fired  빛이 나갔는지. 기본 공격과 갈래 빛은 나가는 순간에 닿을 자리를 다시 정합니다
 * @param from   시작할 때 마법사가 있던 자리
 * @param to     스킬의 한가운데. 궁극기는 적이 모인 곳의 땅
 * @param points 빛의 끝이나 프리즘의 자리
 * @param via    프리즘에서 꺾인 빛마다 어느 프리즘에서 나갔는지. 그 끝은 points의 세 번째 뒤에 이어집니다
 * @param foes   빛에 맞은 적의 번호
 */
public record PrismSpell(Kind kind, long time, boolean fired, Vec3 from, Vec3 to, int seed, List<Vec3> points, int[] via, int[] foes) {

    public enum Kind { BEAM, RAYS, SPLIT, PRISMS, FLASH, CAGE, CLONE, GAZE }

    // ── 시각(초) ──

    public static final double BEAM_FIRE = 0.46D;
    public static final double BEAM_END = 0.86D;
    public static final double RAYS_FIRE = 1.0D;
    public static final double RAYS_END = 1.5D;
    public static final double SPLIT_FIRE = 0.95D;
    public static final double SPLIT_END = 1.9D;
    public static final double PRISMS_SET = 1.05D;
    public static final double FLASH_POP = 0.64D;
    public static final double CAGE_SHUT = 1.24D;
    public static final double CAGE_FIRE = 1.6D;
    public static final double CAGE_HUSH = 3.72D;
    public static final double CAGE_BREAK = 4.0D;
    public static final double CLONE_LEAVE = 0.62D;
    public static final double CLONE_SHOT = 1.62D;
    public static final double CLONE_SHOT_GAP = 0.13D;
    public static final double CLONE_GATHER = 2.78D;
    public static final double CLONE_END = 3.95D;
    public static final double CLONE_JOIN = 4.32D;
    public static final double GAZE_FIRE = 2.12D;
    public static final double GAZE_END = 3.55D;
    public static final double GAZE_BOOM = 3.92D;

    // ── 크기(16칸 = 1블록) ──

    /** 거울 감옥의 반지름과 벽 높이 */
    public static final double CAGE_RADIUS = 47.0D;
    public static final double CAGE_HEIGHT = 44.0D;
    /** 분신이 둘러싸는 반지름 */
    public static final double CLONE_RADIUS = 62.0D;
    /** 빛 나누기의 프리즘이 떠 있는 앞쪽 거리와 높이, 갈래의 길이와 사잇각 */
    public static final double HOLD_FAR = 36.0D;
    public static final double HOLD_HIGH = 21.0D;
    public static final double FAN_LENGTH = 118.0D;
    public static final double FAN_ANGLE = 0.36D;

    public PrismFrame frame() {
        return PrismFrame.facing(this.to, this.to.subtract(this.from));
    }

    /** 빛 나누기에서 i번째 색이 나가는 각도 */
    public static double fan(int i) {
        return (i - 2.5D) * FAN_ANGLE;
    }

    // ── 거울 감옥에서 튕기는 빛 ──

    /** 튕기는 자리, 때, 벽 번호 */
    public record Hop(Vec3 at, double time, int wall) {}

    /** i번째 벽이 있는 쪽 */
    public static double wall(int i) {
        return i * Math.PI / 3.0D + Math.PI / 6.0D;
    }

    /** 빛이 튕기는 차례. 튕길수록 사이가 짧아집니다. */
    public static List<Hop> hops(int seed) {
        RandomSource random = RandomSource.create(seed);
        List<Hop> hops = new ArrayList<>();
        double far = CAGE_RADIUS * Math.cos(Math.PI / 6.0D) - 1.5D, time = CAGE_FIRE + 0.1D, gap = 0.24D;
        int wall = 1;
        hops.add(new Hop(new Vec3(0.0D, 24.0D, far), time, wall));
        while (time < CAGE_HUSH - 0.06D) {
            time += gap;
            gap = Math.max(0.045D, gap * 0.9D);
            wall = (wall + 2 + random.nextInt(3)) % 6;
            double a = wall(wall), side = (random.nextDouble() - 0.5D) * CAGE_RADIUS * 0.7D;
            hops.add(new Hop(new Vec3(Math.cos(a) * far - Math.sin(a) * side, 9.0D + random.nextDouble() * 27.0D, Math.sin(a) * far + Math.cos(a) * side), time, wall));
        }
        return hops;
    }

    // ── 하늘의 눈이 훑는 길 ──

    /** 훑는 길의 자리. u는 0부터 1까지이고 처음과 끝에서 조금 느립니다. */
    public static Vec3 sweep(double u) {
        double k = Mth.clamp(u, 0.0D, 1.0D), v = k * k * (3.0D - 2.0D * k) * 0.5D + k * 0.5D;
        return new Vec3(-62.0D + 124.0D * v, 0.0D, 17.0D * Math.sin(v * Math.PI * 2.5D + 0.4D));
    }

    // ── 주고받기 ──

    PrismSpell release(List<Vec3> points, int[] via, Collection<? extends Entity> foes) {
        return new PrismSpell(this.kind, this.time, true, this.from, this.to, this.seed, points, via, foes.stream().mapToInt(Entity::getId).toArray());
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putByte("kind", (byte) this.kind.ordinal());
        tag.putLong("t", this.time);
        tag.putBoolean("fired", this.fired);
        tag.putInt("seed", this.seed);
        tag.putIntArray("via", this.via);
        tag.putIntArray("foes", this.foes);
        List<Vec3> all = new ArrayList<>(List.of(this.from, this.to));
        all.addAll(this.points);
        tag.put("at", pack(all));
        return tag;
    }

    static PrismSpell load(CompoundTag tag) {
        List<Vec3> all = unpack(tag.getList("at", Tag.TAG_DOUBLE));
        return new PrismSpell(Kind.values()[tag.getByte("kind")], tag.getLong("t"), tag.getBoolean("fired"), all.get(0), all.get(1),
                tag.getInt("seed"), List.copyOf(all.subList(2, all.size())), tag.getIntArray("via"), tag.getIntArray("foes"));
    }

    static ListTag pack(List<Vec3> spots) {
        ListTag list = new ListTag();
        for (Vec3 at : spots) for (double v : new double[]{at.x, at.y, at.z}) list.add(DoubleTag.valueOf(v));
        return list;
    }

    static List<Vec3> unpack(ListTag list) {
        List<Vec3> spots = new ArrayList<>();
        for (int i = 0; i + 2 < list.size(); i += 3) spots.add(new Vec3(list.getDouble(i), list.getDouble(i + 1), list.getDouble(i + 2)));
        return spots;
    }
}
