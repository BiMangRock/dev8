package changmin.changmin_villager_turret.combat.carry;

import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * 영웅이 지킬 자리와 한가할 때의 거닐기. 서버에서만 씁니다.
 *
 * 경비 임명장으로 자리를 정해 주면 그 둘레 안에만 있고, 정해 주지 않으면 자유롭게 돌아다닙니다.
 * 지휘 깃발이 부르는 동안은 어느 쪽이든 깃발 곁에 있습니다.
 */
public final class HeroPost {

    /** 자리를 정해 줄 수 있는 영웅 */
    public interface Holder {
        HeroPost heroPost();
    }

    /** 임명장에 적은 자리가 이보다 멀면 정할 수 없습니다. */
    public static final double PIN_LIMIT = 64.0D;
    /** 거닐 때는 뛸 때보다 느리게 걷습니다. */
    public static final double AMBLE_PACE = 0.6D;

    /** 자유로운 영웅이 적을 쫓는 거리 */
    private static final double FREE_CHASE = 24.0D;
    private static final double RALLY_REACH = 3.0D;
    private static final double TOO_HIGH = 4.0D;
    /** 이만큼 못 돌아오거나 이보다 멀어지면 자리로 옮깁니다. */
    private static final int LOST_TICKS = 400;
    private static final double LOST_FAR = 40.0D;

    private final AbstractTurretEntity hero;
    private final double reach;

    @Nullable
    private BlockPos pinned;
    @Nullable
    private BlockPos rally;
    /** 막 정해 준 자리로 가는 중 */
    private boolean called;
    /** 한가할 때 가 있을 자리 */
    @Nullable
    private Vec3 spot;
    private int restIn = 60;
    private int lost;

    /** @param reach 캐리 모드가 아닐 때 자리에서 벗어날 수 있는 거리 */
    public HeroPost(AbstractTurretEntity hero, double reach) {
        this.hero = hero;
        this.reach = reach;
    }

    // ── 자리 ──

    public boolean isFree() { return this.pinned == null && this.rally == null; }

    /** 범위의 가운데. 자유로우면 지금 서 있는 곳 */
    public Vec3 center() {
        BlockPos at = this.rally != null ? this.rally : this.pinned;
        return at == null ? this.hero.position() : Vec3.atBottomCenterOf(at);
    }

    /** 정해 준 자리에서 벗어날 수 있는 거리 */
    public double reach() {
        return CarryMode.isOn(this.hero) ? this.reach + CarryMode.range(this.hero) : this.reach;
    }

    /** 적을 쫓아 가운데에서 벗어날 수 있는 거리 */
    public double leash() { return isFree() ? FREE_CHASE : reach(); }

    /** 블록 위를 지킬 자리로 정합니다. */
    public void pin(BlockPos block) {
        boolean solid = !this.hero.level().getBlockState(block).getCollisionShape(this.hero.level(), block).isEmpty();
        this.pinned = solid ? block.above() : block.immutable();
        this.called = true;
        forget();
    }

    /** 자리를 풀어 자유롭게 돌아다니게 합니다. 정해 둔 자리가 없었으면 false */
    public boolean release() {
        if (this.pinned == null) return false;
        this.pinned = null;
        this.called = false;
        forget();
        return true;
    }

    public void rallyTo(BlockPos pos) {
        if (pos.equals(this.rally)) return;
        this.rally = pos.immutable();
        forget();
    }

    public void stopRally() {
        this.rally = null;
        forget();
    }

    // ── 한가할 때 ──

    /** 한가할 때 가 있을 자리. 거닐러 나선 곳이 없으면 가운데 */
    public Vec3 spot() {
        if (this.spot == null) this.spot = center();
        return this.spot;
    }

    /** 가 있을 자리까지 남은 거리 */
    public double left() { return spot().subtract(this.hero.position()).horizontalDistance(); }

    /** 걸음 빠르기의 배율 */
    public double pace() { return this.hero.isAmbling() ? AMBLE_PACE : 1.0D; }

    /** 지금 있어야 할 둘레를 벗어났는지 */
    public boolean isOutside() {
        if (isFree()) return false;
        Vec3 way = center().subtract(this.hero.position());
        double limit = this.called ? 2.5D : (this.rally != null ? RALLY_REACH : reach()) + 0.5D;
        return way.horizontalDistance() > limit || Math.abs(way.y) > TOO_HIGH;
    }

    /**
     * 할 일이 없을 때 부릅니다. 둘레를 벗어났으면 돌아가고, 아니면 가끔 다른 곳으로 거닙니다.
     *
     * @param ticks 지난번에 부른 뒤로 지난 틱
     * @return 새로 갈 곳이 생겼으면 true. 갈 곳은 {@link #spot()}
     */
    public boolean wander(ServerLevel level, int ticks) {
        if (isOutside()) {
            forget();
            return true;
        }
        if ((this.restIn -= ticks) > 0 || this.hero.getTradingPlayer() != null) return false;
        this.restIn = 100 + this.hero.getRandom().nextInt(140);
        for (int i = 0; i < 4; i++) {
            Vec3 to = pick(level);
            if (to == null || to.subtract(this.hero.position()).horizontalDistance() < 2.0D) continue;
            Path path = this.hero.getNavigation().createPath(to.x, to.y, to.z, 1);
            if (path == null || !path.canReach()) continue;
            this.spot = to;
            this.hero.setAmbling(true);
            return true;
        }
        return false;
    }

    @Nullable
    private Vec3 pick(ServerLevel level) {
        if (isFree()) return LandRandomPos.getPos(this.hero, 10, 5);
        Vec3 center = center();
        double angle = this.hero.getRandom().nextDouble() * Math.PI * 2.0D;
        double far = Math.sqrt(this.hero.getRandom().nextDouble()) * (this.rally != null ? RALLY_REACH : reach());
        Vec3 at = Foes.ground(level, center.add(Math.cos(angle) * far, 1.0D, Math.sin(angle) * far), this.hero);
        return Math.abs(at.y - center.y) < 3.0D ? at : null;
    }

    private void forget() {
        this.spot = null;
        this.hero.setAmbling(false);
    }

    /** 매 틱, 무엇을 할지 정하기 전에 부릅니다. */
    public void tick(ServerLevel level) {
        LivingEntity target = this.hero.getTarget();
        boolean fighting = target != null && target.isAlive();
        if (fighting || this.hero.isAmbling() && this.hero.getTradingPlayer() != null) forget();
        if (this.called && !isOutside()) this.called = false;
        if (fighting || this.pinned == null || this.rally != null || !isOutside()) {
            this.lost = 0;
            return;
        }
        this.lost++;
        double far = center().subtract(this.hero.position()).horizontalDistance();
        if (this.lost > LOST_TICKS || this.lost > 40 && far > LOST_FAR) bringBack(level);
    }

    /** 길이 없어 못 돌아가면 자리로 옮깁니다. */
    private void bringBack(ServerLevel level) {
        this.lost = 0;
        Vec3 to = center();
        if (!level.isLoaded(this.pinned) || !level.noCollision(this.hero, this.hero.getBoundingBox().move(to.subtract(this.hero.position())))) return;
        level.sendParticles(ParticleTypes.POOF, this.hero.getX(), this.hero.getY() + 1.0D, this.hero.getZ(), 12, 0.3D, 0.5D, 0.3D, 0.02D);
        this.hero.getNavigation().stop();
        this.hero.teleportTo(to.x, to.y, to.z);
        level.sendParticles(ParticleTypes.POOF, to.x, to.y + 1.0D, to.z, 12, 0.3D, 0.5D, 0.3D, 0.02D);
        forget();
    }

    // ── 저장 ──

    public void save(CompoundTag tag) {
        if (this.pinned == null) return;
        tag.put("Post", NbtUtils.writeBlockPos(this.pinned));
        tag.putUUID("PostOwner", this.hero.getUUID());
    }

    /** 알로 거뒀다가 다시 놓으면 새 영웅이므로 옛 자리는 잊습니다. */
    public void load(CompoundTag tag) {
        this.pinned = tag.hasUUID("PostOwner") && tag.getUUID("PostOwner").equals(this.hero.getUUID()) ? NbtUtils.readBlockPos(tag.getCompound("Post")) : null;
    }
}
