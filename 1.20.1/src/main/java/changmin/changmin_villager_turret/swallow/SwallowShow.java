package changmin.changmin_villager_turret.swallow;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** 밤제비의 스킬이 화면에 남기는 것: 베인 자리, 표식, 터지는 빛. 화면 쪽에서만 채워지고 그리는 일은 client 패키지가 합니다. */
public final class SwallowShow {

    /** 베인 자리 하나. until이 0이면 밤사냥이 터질 때까지 남습니다. */
    public record Scar(Vec3 at, double roll, double size, boolean rust, int from, int until) {}

    /** 터질 때 있던 표식 하나와 그 차례 */
    public record Mark(int foe, Vec3 at) {}

    private static final int BURST_SHOW = 34;

    private final NightSwallowEntity hero;
    public final List<Scar> scars = new ArrayList<>();
    public final List<Mark> marks = new ArrayList<>();
    public Vec3 center = Vec3.ZERO;
    /** 제비들이 날아오른 자리 */
    public Vec3 start = Vec3.ZERO;
    /** 모두 이 몸의 tickCount로 적은 때. 아직 없으면 아주 먼 옛날 */
    public int huntAt = -1000;
    public int burstAt = -1000;
    public int resetAt = -1000;
    public int spinAt = -1000;
    public int landAt = -1000;
    private boolean hunting;

    SwallowShow(NightSwallowEntity hero) {
        this.hero = hero;
    }

    /** 밤사냥의 표식이 떠 있는 동안인지 */
    public boolean isHunting() { return this.hunting; }

    /** 그림자가 되어 오가는 동안인지 */
    public boolean isShadow() {
        SwallowLeap leap = this.hero.leap();
        return this.hunting && leap != null && leap.kind() == SwallowLeap.Kind.PASS;
    }

    boolean isBusy() {
        return this.hunting || now() - this.burstAt < BURST_SHOW || !this.scars.isEmpty();
    }

    private int now() { return this.hero.tickCount; }

    /** 표식 하나가 터지는 때. 차례로 조금씩 어긋납니다. */
    public double burstOf(int index) { return this.burstAt + index * 0.8D; }

    void hunt(CompoundTag tag) {
        if (tag.isEmpty()) {
            this.hunting = false;
            return;
        }
        if (Math.abs(this.hero.level().getGameTime() - tag.getLong("t")) > 12L) return;
        this.hunting = true;
        this.huntAt = now();
        this.burstAt = -1000;
        this.center = SwallowLeap.get(tag, "");
        this.start = this.hero.position();
        this.scars.clear();
        this.marks.clear();
        for (int id : tag.getIntArray("foes")) this.marks.add(new Mark(id, this.center));
        SwallowFeather.scatter(this.hero.level(), chest(this.hero.position()), 10, 0.2D);
    }

    void event(byte event) {
        if (event == NightSwallowEntity.EVENT_RESET) this.resetAt = now();
        else if (event == NightSwallowEntity.EVENT_SPIN) this.spinAt = now();
        else burst();
    }

    private void burst() {
        this.burstAt = now();
        this.hunting = false;
        this.scars.removeIf(scar -> scar.until == 0);
        for (int i = 0; i < this.marks.size(); i++) {
            Mark mark = where(this.marks.get(i));
            this.marks.set(i, mark);
            Vec3 at = chest(mark.at);
            for (int k = 0; k < 3; k++) {
                int from = now() + (int) Math.round(i * 0.8D + k * 0.7D);
                this.scars.add(new Scar(at, new double[]{0.75D, 3.9D, 0.1D}[k] + i * 0.2D, 5.4D - 0.7D * k, k % 2 == 1, from, from + 7));
            }
            SwallowFeather.scatter(this.hero.level(), at, 10, 0.32D);
            sparks(at, 8, 0.45D);
        }
    }

    /** 표식이 붙은 적이 지금 있는 자리. 사라졌으면 마지막으로 본 자리 */
    private Mark where(Mark mark) {
        Entity foe = this.hero.level().getEntity(mark.foe);
        return foe == null ? mark : new Mark(mark.foe, foe.position());
    }

    void tick() {
        this.scars.removeIf(scar -> scar.until != 0 && now() > scar.until);
        if (this.hunting) this.marks.replaceAll(this::where);
        else if (now() - this.burstAt > BURST_SHOW) this.scars.removeIf(scar -> scar.until == 0);
    }

    // ── 튀어 나가는 동안 ──

    void leaping(SwallowLeap leap, int tick) {
        if (crossed(leap.start(), tick)) {
            if (leap.kind() != SwallowLeap.Kind.PASS) dust(leap.from(), 4);
            SwallowFeather.scatter(this.hero.level(), chest(leap.from()), leap.kind() == SwallowLeap.Kind.PASS ? 2 : 5, 0.16D);
        }
        if (leap.kind() != SwallowLeap.Kind.FINALE && crossed(leap.cut(), tick)) slash(leap);
        if (tick > leap.cut() && tick <= leap.end() && leap.kind() == SwallowLeap.Kind.RUSH) dust(this.hero.position(), 1);
        if (crossed(leap.end(), tick)) {
            if (leap.kind() != SwallowLeap.Kind.PASS) dust(leap.to(), 4);
            if (leap.kind() == SwallowLeap.Kind.FLIP) this.landAt = now();
        }
    }

    private static boolean crossed(float at, int tick) {
        return tick >= at && tick - 1 < at;
    }

    private void slash(SwallowLeap leap) {
        Vec3 at = chest(leap.foe());
        boolean pass = leap.kind() == SwallowLeap.Kind.PASS;
        double roll = this.hero.getRandom().nextDouble() * 1.6D - 0.8D;
        boolean rust = this.hero.getRandom().nextBoolean();
        if (leap.kind() != SwallowLeap.Kind.FLIP) {
            this.scars.add(new Scar(at, roll, pass ? 3.9D : 4.6D, rust, now(), pass ? 0 : now() + 7));
            if (!pass) this.scars.add(new Scar(at, roll > 0.0D ? roll - 1.0D : roll + 1.0D, 3.8D, !rust, now() + 1, now() + 8));
        }
        sparks(at, pass ? 5 : 10, 0.35D);
        SwallowFeather.scatter(this.hero.level(), at, pass ? 3 : 4, 0.2D);
    }

    private void sparks(Vec3 at, int count, double speed) {
        for (int i = 0; i < count; i++) {
            this.hero.level().addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, this.hero.getRandom().nextGaussian() * speed,
                    this.hero.getRandom().nextDouble() * speed, this.hero.getRandom().nextGaussian() * speed);
        }
    }

    private void dust(Vec3 at, int count) {
        for (int i = 0; i < count; i++) {
            this.hero.level().addParticle(ParticleTypes.CLOUD, at.x + this.hero.getRandom().nextGaussian() * 0.25D, at.y + 0.08D,
                    at.z + this.hero.getRandom().nextGaussian() * 0.25D, this.hero.getRandom().nextGaussian() * 0.04D, 0.02D, this.hero.getRandom().nextGaussian() * 0.04D);
        }
    }

    private static Vec3 chest(Vec3 feet) {
        return feet.add(0.0D, 1.35D, 0.0D);
    }
}
