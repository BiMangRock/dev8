package changmin.changmin_villager_turret.tide;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** 너울이 세운 촉수들. 저마다 가까운 적을 스스로 내리칩니다. 서버에서만 움직이고, 화면에는 {@link TideShow}가 받아서 그립니다. */
final class TideArms {

    static final float SIZE = 1.25F;
    static final float GIANT = 1.9F;
    /** 솟는 데 걸리는 틱 */
    static final int RISE = 16;
    /** 내리치기 시작해서 땅에 닿기까지의 틱. 큰 촉수는 더 빠릅니다. */
    static final int STRIKE = 14;
    static final int GIANT_STRIKE = 9;

    private static final class Arm {
        final int id;
        final Vec3 at;
        final float size;
        /** 해일이 세운 촉수는 세울 수 있는 수에 넣지 않습니다. */
        final boolean extra;
        int left;
        /** 다시 내리칠 수 있을 때까지 남은 틱 */
        int wait;
        /** 땅에 닿을 때까지 남은 틱. 내리치는 중이 아니면 0 */
        int falling;
        float yaw;
        long born;
        long struck;

        Arm(int id, Vec3 at, float size, boolean extra, int left) {
            this.id = id;
            this.at = at;
            this.size = size;
            this.extra = extra;
            this.left = left;
        }

        boolean isGiant() { return this.size >= GIANT; }

        double reach() { return this.size * 2.2D + 0.3D; }
    }

    private final TideAnchorEntity hero;
    private final TideBrain brain;
    private final List<Arm> arms = new ArrayList<>();
    private int nextId = 1;
    private boolean changed;

    TideArms(TideAnchorEntity hero, TideBrain brain) {
        this.hero = hero;
        this.brain = brain;
    }

    /** 지금 세워 둔 촉수의 수(해일이 세운 것은 빼고) */
    int count() { return (int) this.arms.stream().filter(arm -> !arm.extra && !arm.isGiant()).count(); }

    // ── 세우기 ──

    /** 그 적의 곁, 촉수가 내리치면 닿는 자리에 세웁니다. */
    boolean raiseBeside(ServerLevel level, Vec3 foe, boolean extra) {
        double first = this.hero.getRandom().nextDouble() * Math.PI * 2.0D;
        for (double far : new double[]{2.1D, 1.5D, 2.7D}) {
            for (int i = 0; i < 8; i++) {
                double angle = first + i * Math.PI * 0.75D;
                Vec3 at = stand(level, foe.add(Math.cos(angle) * far, 0.0D, Math.sin(angle) * far));
                if (at == null) continue;
                raise(level, at, extra);
                return true;
            }
        }
        return false;
    }

    private void raise(ServerLevel level, Vec3 at, boolean extra) {
        Arm arm = add(level, at, SIZE, extra, TideConfig.ARM_SECONDS.get() * 20);
        arm.wait = RISE;
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_SPLASH, SoundSource.NEUTRAL, 0.8F, 0.7F);
    }

    private Arm add(ServerLevel level, Vec3 at, float size, boolean extra, int left) {
        Arm arm = new Arm(this.nextId++, at, size, extra, left);
        arm.born = level.getGameTime();
        arm.yaw = TideLeap.yaw(at.subtract(this.hero.position()));
        this.arms.add(arm);
        this.changed = true;
        return arm;
    }

    /** 솟자마자 한 줄로 내리치고 사라지는 큰 촉수 */
    void giant(ServerLevel level, Vec3 at, Vec3 toward) {
        Arm arm = add(level, at, GIANT, true, 44);
        arm.yaw = TideLeap.yaw(toward.subtract(at));
        arm.wait = 7;
    }

    /** 촉수가 설 수 있는 자리: 바닥이 있고 서로 붙지 않은 곳 */
    @Nullable
    private Vec3 stand(ServerLevel level, Vec3 want) {
        Vec3 at = Foes.ground(level, want.add(0.0D, 0.8D, 0.0D), this.hero);
        AABB body = new AABB(at.x - 0.4D, at.y + 0.05D, at.z - 0.4D, at.x + 0.4D, at.y + 2.4D, at.z + 0.4D);
        if (Math.abs(at.y - want.y) > 3.0D || !level.noCollision(body) || level.noCollision(body.move(0.0D, -0.6D, 0.0D))) return null;
        if (at.distanceToSqr(this.hero.position()) < 1.2D) return null;
        return this.arms.stream().anyMatch(arm -> arm.at.distanceToSqr(at) < 1.7D) ? null : at;
    }

    // ── 내리치기 ──

    /** 이 적을 모든 촉수가 함께 내리칩니다. 닿지 않는 촉수는 적의 곁으로 옮겨 솟습니다. */
    void gather(ServerLevel level, LivingEntity foe) {
        int order = 0;
        for (Arm arm : List.copyOf(this.arms)) {
            if (arm.isGiant() || arm.falling > 0 || arm.at.distanceToSqr(foe.position()) > 144.0D) continue;
            if (reaches(arm, foe.position(), foe.getBbWidth() * 0.5D)) {
                arm.wait = Math.min(arm.wait, 1 + 3 * order++);
                continue;
            }
            if (!raiseBeside(level, foe.position(), arm.extra)) continue;
            this.arms.get(this.arms.size() - 1).left = Math.max(arm.left, 80);
            this.arms.remove(arm);
        }
    }

    void tick(ServerLevel level) {
        for (Arm arm : List.copyOf(this.arms)) {
            if (arm.falling > 0) {
                if (--arm.falling == 0) hit(level, arm);
            } else if (--arm.wait <= 0) {
                if (arm.isGiant()) {
                    if (arm.struck == 0L) strike(level, arm);
                } else {
                    Vec3 aim = aim(level, arm);
                    if (aim != null) {
                        arm.yaw = TideLeap.yaw(aim.subtract(arm.at));
                        strike(level, arm);
                    }
                }
            }
            if (--arm.left > 0 || arm.falling > 0) continue;
            this.arms.remove(arm);
            this.changed = true;
            level.playSound(null, arm.at.x, arm.at.y, arm.at.z, SoundEvents.PLAYER_SWIM, SoundSource.NEUTRAL, 0.6F, 0.7F);
        }
        if (!this.changed) return;
        this.changed = false;
        show();
    }

    private void strike(ServerLevel level, Arm arm) {
        arm.falling = arm.isGiant() ? GIANT_STRIKE : STRIKE;
        arm.wait = TideConfig.ARM_TICKS.get() - arm.falling;
        arm.struck = level.getGameTime();
        this.changed = true;
    }

    /** 닿는 적 가운데 가장 가까운 쪽. 없으면 끌려 나온 영혼 */
    @Nullable
    private Vec3 aim(ServerLevel level, Arm arm) {
        Vec3 best = null;
        double least = Double.MAX_VALUE;
        for (LivingEntity foe : TideBrain.foes(level, arm.at, arm.reach())) {
            double far = foe.distanceToSqr(arm.at);
            if (far >= least || !reaches(arm, foe.position(), foe.getBbWidth() * 0.5D)) continue;
            least = far;
            best = foe.position();
        }
        Vec3 soul = this.brain.soulAt();
        return best == null && soul != null && reaches(arm, soul, 0.4D) ? soul : best;
    }

    private static boolean reaches(Arm arm, Vec3 at, double half) {
        return at.subtract(arm.at).horizontalDistance() - half < arm.reach() && Math.abs(at.y - arm.at.y) < 3.0D;
    }

    private void hit(ServerLevel level, Arm arm) {
        Vec3 way = TideLeap.ahead(arm.yaw);
        double length = arm.reach(), wide = 0.7D * arm.size;
        int struck = this.brain.strikeWhere(level, arm.at, length + 1.5D, (at, half) -> {
            Vec3 to = at.subtract(arm.at);
            double ahead = to.x * way.x + to.z * way.z;
            return ahead > -half - 0.4D && ahead - half < length && Math.abs(to.x * way.z - to.z * way.x) - half < wide;
        }, arm.isGiant() ? this.hero.callDamage() : this.hero.armDamage(), arm.isGiant() ? 0.2D : 0.08D, arm.at);
        Vec3 at = arm.at.add(way.scale(length * 0.7D));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.NEUTRAL, arm.isGiant() ? 1.3F : 0.6F, arm.isGiant() ? 0.7F : 1.1F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_BLOCK_FALL, SoundSource.NEUTRAL, 1.0F, arm.isGiant() ? 0.6F : 0.9F);
        if (arm.isGiant() && struck > 0) this.brain.drain(level, struck);
    }

    void clear() {
        this.arms.clear();
        show();
    }

    private void show() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (Arm arm : this.arms) {
            CompoundTag one = new CompoundTag();
            one.putInt("i", arm.id);
            TideLeap.put(one, "", arm.at);
            one.putFloat("s", arm.size);
            one.putFloat("w", arm.yaw);
            one.putLong("b", arm.born);
            one.putLong("k", arm.struck);
            list.add(one);
        }
        if (!list.isEmpty()) tag.put("l", list);
        this.hero.showArms(tag);
    }
}
