package changmin.changmin_villager_turret.roulette.scene;

import changmin.changmin_villager_turret.roulette.scene.RouletteProp.Role;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 악마가 나오는 장면 하나. 정해 둔 때에 할 일을 차례로 합니다. 서버에만 있습니다.
 * 자리는 도안과 같은 칸(32칸 = 1블록)으로 적습니다. 보는 사람 왼쪽이 +x, 보는 사람 쪽이 -z입니다.
 */
public abstract class Stage {

    private record Cue(long at, Runnable action) {}

    private static final double UNITS = 32.0D;
    private static final double DISTANCE = 4.4D;
    private static final int[] TURNS = {0, 25, -25, 50, -50, 80, -80, 120, -120, 180};
    private static final double SEEN = 48.0D;
    private static final ParticleOptions RED = new DustParticleOptions(new Vector3f(0.75F, 0.12F, 0.16F), 1.3F);
    private static final ParticleOptions GOLD = new DustParticleOptions(new Vector3f(0.95F, 0.72F, 0.25F), 1.2F);

    public final ServerLevel level;
    /** 도안의 (0, 0, 0)이 서는 자리 */
    protected final Vec3 origin;
    /** 보는 사람 쪽을 보는 각도 */
    protected final float yaw;
    private final Vec3 toViewer;
    private final Vec3 toLeft;
    private final List<Cue> cues = new ArrayList<>();
    private final List<RouletteProp> props = new ArrayList<>();
    private long age;
    private boolean over;

    protected Stage(ServerPlayer viewer) {
        this.level = viewer.serverLevel();
        this.origin = place(viewer);
        Vec3 way = viewer.position().subtract(this.origin).multiply(1.0D, 0.0D, 1.0D);
        this.toViewer = way.lengthSqr() < 1.0E-4D ? Vec3.directionFromRotation(0.0F, viewer.getYRot()).scale(-1.0D) : way.normalize();
        this.toLeft = new Vec3(-this.toViewer.z, 0.0D, this.toViewer.x);
        this.yaw = (float) Math.toDegrees(Mth.atan2(-this.toViewer.x, this.toViewer.z));
    }

    /** 정해진 자리에 서는 장면 */
    protected Stage(ServerLevel level, Vec3 origin, float yaw) {
        this.level = level;
        this.origin = origin;
        this.yaw = yaw;
        this.toViewer = Vec3.directionFromRotation(0.0F, yaw);
        this.toLeft = new Vec3(-this.toViewer.z, 0.0D, this.toViewer.x);
    }

    /** 보는 사람 앞의 트인 땅. 막혀 있으면 옆으로 돌려 가며 찾습니다. */
    private static Vec3 place(ServerPlayer viewer) {
        Vec3 best = null;
        for (int turn : TURNS) {
            Vec3 way = Vec3.directionFromRotation(0.0F, viewer.getYRot() + turn);
            Vec3 at = ground(viewer.serverLevel(), viewer.position().add(way.scale(DISTANCE)));
            if (at == null) continue;
            if (best == null) best = at;
            Vec3 eye = viewer.getEyePosition();
            if (open(viewer, eye, at.add(0.0D, 1.2D, 0.0D)) && open(viewer, eye, at.add(way.scale(0.9D)).add(0.0D, 2.4D, 0.0D))) return at;
        }
        return best != null ? best : viewer.position().add(Vec3.directionFromRotation(0.0F, viewer.getYRot()).scale(2.5D));
    }

    private static boolean open(ServerPlayer viewer, Vec3 from, Vec3 to) {
        return viewer.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer)).getType() == HitResult.Type.MISS;
    }

    @Nullable
    private static Vec3 ground(ServerLevel level, Vec3 at) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = 2; dy >= -3; dy--) {
            pos.set(at.x, at.y + dy, at.z);
            double top = level.getBlockState(pos).getCollisionShape(level, pos).max(Direction.Axis.Y);
            boolean free = level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
            if (top > 0.0D && free) return new Vec3(at.x, pos.getY() + top, at.z);
        }
        return null;
    }

    // ── 시간 ──

    protected final void at(double seconds, Runnable action) {
        this.cues.add(new Cue(this.age + Math.max(0L, Math.round(seconds * 20.0D)), action));
    }

    protected final void clearCues() {
        this.cues.clear();
    }

    public void tick() {
        if (this.over) return;
        this.age++;
        List<Cue> due = this.cues.stream().filter(cue -> cue.at <= this.age).sorted(Comparator.comparingLong(Cue::at)).toList();
        this.cues.removeAll(due);
        for (Cue cue : due) if (!this.over) cue.action.run();
        this.props.removeIf(RouletteProp::isRemoved);
    }

    public final boolean isOver() {
        return this.over;
    }

    /** 장면을 걷습니다. 세워 둔 것도 함께 사라집니다. */
    public void end() {
        this.over = true;
        this.cues.clear();
        this.props.forEach(RouletteProp::discard);
        this.props.clear();
    }

    /** 누군가 장면의 물건을 눌렀을 때. hit이면 때린 것 */
    protected abstract void use(RouletteProp prop, ServerPlayer player, boolean hit);

    // ── 세우기 ──

    protected final Vec3 pos(double x, double y, double z) {
        return this.origin.add(this.toLeft.scale(x / UNITS)).add(this.toViewer.scale(-z / UNITS)).add(0.0D, y / UNITS, 0.0D);
    }

    protected final RouletteProp put(Role role, String model, String clip, @Nullable String then, Vec3 at, double turn, double size) {
        return this.putAny(role, "roulette/" + model, clip, then, at, turn, size);
    }

    /** 다른 묶음의 모델을 빌려 씁니다. */
    protected final RouletteProp putAny(Role role, String model, String clip, @Nullable String then, Vec3 at, double turn, double size) {
        RouletteProp prop = RouletteProp.create(this, role, model, clip, then, at, this.yaw + (float) turn, (float) size);
        this.props.add(prop);
        return prop;
    }

    protected final void smoke(Vec3 at, double size) {
        this.put(Role.DECOR, "devil_smoke", "burst", null, at, 0.0D, size).life(38).join();
        this.burst(at.add(0.0D, 0.6D, 0.0D), 16, 0.5D);
        this.sound(SoundPick.SMOKE, at);
    }

    protected final void poof(Vec3 at, double size) {
        this.put(Role.DECOR, "devil_poof", "poof", null, at, 0.0D, size).life(20).join();
    }

    protected final void burst(Vec3 at, int count, double spread) {
        this.level.sendParticles(GOLD, at.x, at.y, at.z, count, spread * 0.6D, spread * 0.6D, spread * 0.6D, 0.0D);
        this.level.sendParticles(RED, at.x, at.y, at.z, count / 2 + 1, spread * 0.6D, spread * 0.6D, spread * 0.6D, 0.0D);
    }

    protected final void sparks(Vec3 at, int count) {
        this.level.sendParticles(ParticleTypes.FIREWORK, at.x, at.y, at.z, count, 0.2D, 0.2D, 0.2D, 0.12D);
    }

    protected final void sound(SoundPick sound, Vec3 at) {
        this.sound(sound.sound, at, sound.volume, sound.pitch);
    }

    protected final void sound(SoundEvent sound, Vec3 at, float volume, float pitch) {
        this.level.playSound(null, at.x, at.y, at.z, sound, SoundSource.NEUTRAL, volume, pitch);
    }

    /** 이 자리에서 장면이 보이는지. 가까이에서 두 장면이 겹치지 않게 합니다. */
    public final boolean isNear(Vec3 at) {
        return this.origin.distanceToSqr(at) <= SEEN * SEEN;
    }

    protected final List<ServerPlayer> watchers() {
        return this.level.players().stream().filter(player -> player.distanceToSqr(this.origin) <= SEEN * SEEN).toList();
    }

    /** 화면 아래 한 줄로 알려 줍니다. */
    protected final void say(Component text) {
        this.watchers().forEach(player -> player.displayClientMessage(text, true));
    }

    protected final boolean isWatching(ServerPlayer player) {
        return player.isAlive() && !player.hasDisconnected() && player.level() == this.level && player.distanceToSqr(this.origin) <= SEEN * SEEN;
    }
}
