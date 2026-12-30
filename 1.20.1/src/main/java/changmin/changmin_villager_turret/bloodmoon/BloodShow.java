package changmin.changmin_villager_turret.bloodmoon;

import net.minecraft.util.RandomSource;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * 적월의 스킬이 화면에 남기는 것. 화면 쪽에서만 채워지고 그리는 일은 client 패키지가 합니다.
 * 불덩이와 사슬은 지난 동작({@link Act})의 시각으로 그때그때 셈하고, 여기에는 흩어지는 조각과 들썩이는 돌만 따로 적습니다.
 */
public final class BloodShow {

    /** 벌어지고 있는 동작 하나. from은 시작한 때(이 몸의 tickCount) */
    public record Act(BloodScene scene, int from) {}

    /** 보름달이 터진 자리와 때 */
    public record Burst(Vec3 at, int from) {}

    /** 흩어지는 조각 하나. at에서 speed(블록/초)로 떠나 life(초) 뒤에 사라집니다. drop은 떨어지는 빠르기 */
    public record Bit(Vec3 at, Vec3 speed, double drop, double size, int colour, int from, double life) {

        public Vec3 at(double t) {
            return this.at.add(this.speed.scale((1.0D - Math.exp(-1.8D * t)) / 1.8D)).add(0.0D, -this.drop * t * t / 2.0D, 0.0D);
        }
    }

    /** 떴다가 제자리에 내려앉는 바닥돌. size와 rise는 1/16블록 */
    public record Slab(Vec3 at, double size, double rise, int colour, int seed, double from, double life) {}

    private static final int[] FIRE = {0xFFF0B8, 0xFFB43C, 0xFF6A1E, 0xD8202C, 0xD8202C};
    private static final int[] ASHES = {0x3C2C4C, 0x2A1A34, 0x5A4668, 0x3C2C4C, 0xFF6A1E};
    /** 검기가 한 틱에 나아가는 거리(칸) */
    private static final double WAVE_SPEED = 0.6D;
    private static final int NEVER = -1000;
    /** 동작이 앞 자세에서 넘어오는 틱. 효과의 시각은 그만큼 늦습니다. */
    public static final int LEAD = 3;

    private final BloodMoonEntity hero;
    private final RandomSource random = RandomSource.create();

    public final List<Act> acts = new ArrayList<>();
    public final List<Burst> bursts = new ArrayList<>();
    public final List<Bit> bits = new ArrayList<>();
    public final List<Slab> slabs = new ArrayList<>();
    /** 월식이 힘을 빼앗고 있는 적의 번호 */
    public final List<Integer> drained = new ArrayList<>();
    /** 하늘에 뜬 달의 자리. 처음 그릴 때 보는 쪽의 맞은편에 정합니다. */
    public Vec3 sky;
    /** 칼끝과 가슴이 화면에 그려진 자리. 아직 그려진 적이 없으면 null */
    public Vec3 tip;
    public Vec3 core;

    /** 보이는 달의 찬 정도와 크기. 옛 값은 한 틱 앞 */
    private float fill;
    private float oldFill;
    private float grown;
    private float oldGrown;
    /** 달이 마지막으로 더 찬 때와 다 찬 때 */
    public int filledAt = NEVER;
    public int ripeAt = NEVER;

    BloodShow(BloodMoonEntity hero) {
        this.hero = hero;
    }

    /** 검기가 떠난 뒤 tick이 흘렀을 때 나아간 거리(칸) */
    public static double waveAt(double tick) { return 1.0D + WAVE_SPEED * tick; }

    private int now() { return this.hero.tickCount; }

    boolean isBusy() { return !this.acts.isEmpty() || !this.bursts.isEmpty(); }

    /** 월식으로 몸이 이름표보다 높이 떠 있는 동안인지 */
    public boolean isAloft() {
        return this.acts.stream().anyMatch(act -> act.scene.move() == BloodMove.ECLIPSE && now() - act.from < BloodMove.ECLIPSE.freeTick());
    }

    public float fill(float partialTick) { return Mth.lerp(partialTick, this.oldFill, this.fill); }

    /** 달의 크기(0~1) */
    public float grown(float partialTick) { return Mth.lerp(partialTick, this.oldGrown, this.grown); }

    // ── 서버가 알린 것 ──

    void begin(BloodScene scene) {
        this.acts.add(new Act(scene, now()));
        if (scene.move() == BloodMove.ECLIPSE) {
            this.sky = null;
            this.drained.clear();
        }
        stones(scene);
    }

    void burst() {
        Vec3 at = this.hero.position();
        this.fill = this.oldFill = this.grown = this.oldGrown = 0.0F;
        this.ripeAt = NEVER;
        // 월식 끝의 달은 마검이 일으킨 불덩이에 섞여 터집니다
        if (!isAloft()) this.bursts.add(new Burst(at, now()));
        spray(at.add(0.0D, 1.3D, 0.0D), 40, 4.2D, 0.14D, 0.9D);
    }

    /** 몸이 재로 바뀌어 흩어집니다. */
    void crumble() {
        for (int i = 0; i < 170; i++) {
            Vec3 at = this.hero.position().add(this.random.nextGaussian() * 0.45D, this.random.nextDouble() * 1.7D, this.random.nextGaussian() * 0.45D);
            Vec3 speed = new Vec3(this.random.nextGaussian() * 0.5D, 0.3D + this.random.nextDouble() * 1.1D, this.random.nextGaussian() * 0.5D);
            this.bits.add(new Bit(at, speed, 0.6D, 0.08D + this.random.nextDouble() * 0.12D, ASHES[this.random.nextInt(ASHES.length)], now(), 0.9D + this.random.nextDouble() * 0.8D));
        }
    }

    // ── 매 틱 ──

    void tick() {
        int now = now();
        this.acts.removeIf(act -> now - act.from > life(act.scene));
        this.bursts.removeIf(burst -> now - burst.from > 32);
        this.bits.removeIf(bit -> now - bit.from > bit.life * 20.0D);
        this.slabs.removeIf(slab -> now - slab.from > slab.life);
        tickMoon(now);
        if (this.hero.isDeadOrDying()) return;
        for (Act act : List.copyOf(this.acts)) act(act.scene, now - act.from);
        if (this.tip == null) return;
        if (this.hero.isRunning()) {
            // 땅에 끌리는 칼끝에서 불티가 튑니다
            if (this.tip.y - this.hero.getY() < 0.4D) for (int i = 0; i < 2; i++) {
                bit(this.tip, new Vec3(this.random.nextGaussian(), 0.8D + this.random.nextDouble() * 1.4D, this.random.nextGaussian()), 6.0D, 0.08D, 0.4D);
            }
        } else if (this.random.nextInt(6) == 0) bit(this.tip.lerp(this.hero.position().add(0.0D, 1.2D, 0.0D), this.random.nextDouble() * 0.5D), new Vec3(0.0D, 0.6D, 0.0D), 0.0D, 0.07D, 0.8D);
    }

    /** 이 동작의 효과가 모두 사라지는 틱 */
    private static int life(BloodScene scene) {
        return switch (scene.move()) {
            case WAVE -> BloodMove.WAVE.beat(0) + 30;
            case ECLIPSE -> BloodMove.tick(5.8D);
            default -> BloodMove.tick(2.0D);
        };
    }

    private void tickMoon(int now) {
        this.oldFill = this.fill;
        this.oldGrown = this.grown;
        float wanted = this.hero.moon();
        if (wanted > this.fill + 0.02F && now - this.filledAt > 4) this.filledAt = now;
        this.fill += Mth.clamp(wanted - this.fill, -0.2F, 0.06F);
        this.grown = Mth.approach(this.grown, wanted > 0.001F && this.hero.isAlive() ? 1.0F : 0.0F, 0.2F);
        if (wanted < 0.999F) this.ripeAt = NEVER;
        else if (this.ripeAt == NEVER) this.ripeAt = now;
    }

    private void act(BloodScene scene, int tick) {
        BloodMove move = scene.move();
        Vec3 ahead = scene.ahead(), here = this.hero.position();
        switch (move) {
            case SLASH3 -> {
                if (tick == move.beat(0)) spray(here.add(ahead.scale(2.2D)).add(0.0D, 0.3D, 0.0D), 14, 2.4D, 0.1D, 0.5D);
            }
            case WAVE -> {
                double far = waveAt(tick - move.beat(0));
                if (tick >= move.beat(0) && far < scene.far()) for (int i = 0; i < 3; i++) {
                    bit(scene.from().add(ahead.scale(far - 0.8D)).add(this.random.nextGaussian() * 0.3D, 0.3D + this.random.nextDouble() * 1.4D, this.random.nextGaussian() * 0.3D), new Vec3(0.0D, 0.9D, 0.0D), 0.0D, 0.1D, 0.5D);
                }
            }
            case CHAIN -> {
                if (tick != move.beat(1) && tick != move.beat(4)) return;
                for (int id : scene.foes()) if (this.hero.level().getEntity(id) instanceof LivingEntity foe) spray(foe.position().add(0.0D, foe.getBbHeight() * 0.6D, 0.0D), 10, 1.8D, 0.09D, 0.45D);
            }
            case GLIDE -> {
                if (tick >= move.beat(0) && tick <= move.beat(1)) for (int i = 0; i < 3; i++) {
                    bit(here.add(this.random.nextGaussian() * 0.6D, 0.2D + this.random.nextDouble(), this.random.nextGaussian() * 0.6D), ahead.scale(-1.5D).add(0.0D, 0.8D, 0.0D), 2.0D, 0.11D, 0.5D);
                }
            }
            case ECLIPSE -> {
                if (tick == move.beat(1) && this.core != null) spray(this.core, 26, 3.2D, 0.12D, 0.7D);
                if (tick >= move.beat(2) && tick < move.beat(3) && tick % 4 == 0) {
                    this.drained.clear();
                    for (LivingEntity foe : Foes.around(this.hero.level(), here.add(0.0D, -3.0D, 0.0D), BloodConfig.ECLIPSE_RADIUS.get(), 8.0D, true)) this.drained.add(foe.getId());
                }
                if (tick == move.beat(4)) spray(here.add(0.0D, 0.5D, 0.0D), 60, 4.6D, 0.17D, 1.0D);
            }
            default -> {}
        }
    }

    // ── 조각과 돌 ──

    private void bit(Vec3 at, Vec3 speed, double drop, double size, double life) {
        this.bits.add(new Bit(at, speed, drop, size * (0.6D + this.random.nextDouble() * 0.8D), FIRE[this.random.nextInt(FIRE.length)], now(), life * (0.6D + this.random.nextDouble() * 0.6D)));
    }

    /** 사방으로 튀는 불티 */
    private void spray(Vec3 at, int count, double speed, double size, double life) {
        for (int i = 0; i < count; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0D, up = this.random.nextDouble() * 1.5D - 0.3D, fast = speed * (0.4D + this.random.nextDouble() * 0.7D);
            bit(at, new Vec3(Math.cos(angle) * fast, up * fast, Math.sin(angle) * fast), 4.0D, size, life);
        }
    }

    /** 이 동작이 들썩이게 할 바닥돌을 미리 놓습니다. 때가 되면 떠오릅니다. */
    private void stones(BloodScene scene) {
        BloodMove move = scene.move();
        Vec3 ahead = scene.ahead(), side = new Vec3(-ahead.z, 0.0D, ahead.x);
        switch (move) {
            case SLASH3 -> scatter(scene.to().add(ahead.scale(2.3D)), 16, 0.3D, 1.3D, move.beat(0), 6.5D, 8.0D, 14.0D);
            case WAVE -> {
                for (int i = 0; i * 0.19D + 1.5D < scene.far(); i++) {
                    double far = 1.5D + i * 0.19D;
                    stone(scene.from().add(ahead.scale(far)).add(side.scale((this.random.nextDouble() - 0.5D) * 0.9D + (i % 2 == 0 ? 0.36D : -0.36D))), move.beat(0) + (far - 1.0D) / WAVE_SPEED, 6.5D, 9.0D, 14.0D);
                }
            }
            case GLIDE -> {
                for (int i = 0; i < 34; i++) {
                    double tick = scene.start() + (scene.end() - scene.start()) * i / 34.0D;
                    stone(scene.at(tick).add(side.scale((i % 2 == 0 ? 1.0D : -1.0D) * (0.3D + this.random.nextDouble() * 0.6D))), tick + 1.0D, 4.8D, 5.0D, 12.0D);
                }
            }
            case ECLIPSE -> scatter(scene.from().add(ahead.scale(0.55D)), 80, 0.6D, 4.2D, move.beat(4), 8.5D, 13.0D, 18.0D);
            default -> {}
        }
    }

    private void scatter(Vec3 at, int count, double from, double to, double tick, double size, double rise, double life) {
        for (int i = 0; i < count; i++) {
            double angle = i * 2.39996D, far = from + (to - from) * Math.sqrt(this.random.nextDouble());
            stone(at.add(Math.cos(angle) * far, 0.0D, Math.sin(angle) * far), tick + far * 1.4D, size, rise * (1.0D - far / (to * 1.8D)), life);
        }
    }

    private void stone(Vec3 near, double tick, double size, double rise, double life) {
        Level level = this.hero.level();
        for (int down = 1; down > -3; down--) {
            BlockPos pos = BlockPos.containing(near.x, near.y + 0.1D + down, near.z);
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            Vec3 at = new Vec3(near.x, pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y), near.z);
            this.slabs.add(new Slab(at, size * (0.7D + this.random.nextDouble() * 0.5D), rise * (0.6D + this.random.nextDouble() * 0.6D), state.getMapColor(level, pos).col, this.random.nextInt(1000), now() + tick, life));
            return;
        }
    }
}
