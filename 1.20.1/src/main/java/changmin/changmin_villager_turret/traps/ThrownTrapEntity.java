package changmin.changmin_villager_turret.traps;

import net.minecraft.util.RandomSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 함정 터렛이 던진 함정. 떨어질 칸에 이미 함정이 있으면 그 위에서 한 칸 튕기고, 그 칸도 차 있으면 또 튕깁니다.
 * 튕길 길은 던질 때 모두 정해서 화면에도 보냅니다.
 */
public class ThrownTrapEntity extends Entity implements IEntityAdditionalSpawnData {

    private static final int FLIGHT = 13;
    private static final int HOP = 9;
    private static final int MAX_HOPS = 6;

    private TrapKind kind = TrapKind.SPIKE;
    private Vec3 from = Vec3.ZERO;
    /** 닿는 칸들. 마지막 칸에 놓입니다. */
    private List<Vec3> path = List.of();
    private UUID maker = new UUID(0L, 0L);
    private double power = 1.0D;

    public ThrownTrapEntity(EntityType<? extends ThrownTrapEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static void toss(TrapTurretEntity turret, TrapKind kind, Vec3 from, List<Vec3> path) {
        ThrownTrapEntity thrown = new ThrownTrapEntity(TrapsEntities.THROWN.get(), turret.level());
        thrown.kind = kind;
        thrown.from = from;
        thrown.path = path;
        thrown.maker = turret.getUUID();
        thrown.power = turret.trapPower();
        Vec3 out = path.get(path.size() - 1).subtract(turret.position());
        thrown.moveTo(from.x, from.y, from.z, (float) (Mth.atan2(out.z, out.x) * Mth.RAD_TO_DEG) - 90.0F, 0.0F);
        turret.level().addFreshEntity(thrown);
    }

    /** 이 칸에 던지면 지나갈 칸들. 놓을 곳이 없으면 null */
    @Nullable
    static List<Vec3> plan(TrapTurretEntity turret, Vec3 first, int reach) {
        List<Vec3> path = new ArrayList<>(List.of(first));
        while (TrapKind.at(turret.level(), path.get(path.size() - 1)) != null) {
            if (path.size() > MAX_HOPS) return null;
            Vec3 next = beside(turret, path, reach);
            if (next == null) return null;
            path.add(next);
        }
        return path;
    }

    /** 옆의 여덟 칸 가운데 하나. 아직 지나지 않은 칸을 고릅니다. */
    @Nullable
    private static Vec3 beside(TrapTurretEntity turret, List<Vec3> path, int reach) {
        Vec3 at = path.get(path.size() - 1);
        List<Vec3> open = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Vec3 tile = dx == 0 && dz == 0 ? null : TrapKind.floorNear(turret.level(), BlockPos.containing(at.x + dx, at.y + 0.1D, at.z + dz));
                if (tile != null && !path.contains(tile) && turret.mayThrowTo(tile, reach + 1)) open.add(tile);
            }
        }
        RandomSource random = turret.getRandom();
        return open.isEmpty() ? null : open.get(random.nextInt(open.size()));
    }

    public TrapKind kind() {
        return this.kind;
    }

    private int lands() {
        return FLIGHT + (this.path.size() - 1) * HOP;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.path.isEmpty()) {
            this.discard();
            return;
        }
        for (int i = 0; i < this.path.size() - 1; i++) if (this.tickCount == FLIGHT + i * HOP) bounce(this.path.get(i));
        Vec3 at = at(this.tickCount);
        this.setPos(at.x, at.y, at.z);
        if (this.tickCount >= lands() && this.level() instanceof ServerLevel level) land(level);
    }

    private void bounce(Vec3 tile) {
        if (!(this.level() instanceof ServerLevel level)) return;
        if (TrapKind.at(level, tile) instanceof Trap trap) trap.bump();
        level.sendParticles(ParticleTypes.CLOUD, tile.x, tile.y + 0.4D, tile.z, 6, 0.2D, 0.1D, 0.2D, 0.03D);
        this.playSound(SoundEvents.SLIME_BLOCK_FALL, 0.9F, 1.4F);
    }

    private void land(ServerLevel level) {
        this.discard();
        Vec3 tile = this.path.get(this.path.size() - 1);
        // 날아오는 사이에 다른 함정이 놓였으면 그 자리에서 사라집니다
        if (TrapKind.at(level, tile) == null) TrapItem.set(level, this.kind, tile, this.getYRot(), this.power, this.maker);
        level.sendParticles(ParticleTypes.POOF, tile.x, tile.y + 0.1D, tile.z, 6, 0.3D, 0.05D, 0.3D, 0.02D);
    }

    /** 이 틱에 있을 자리 */
    private Vec3 at(double tick) {
        if (tick < FLIGHT) return arc(this.from, this.path.get(0), tick / FLIGHT, 1.2D);
        int hop = Math.min(this.path.size() - 1, (int) ((tick - FLIGHT) / HOP));
        if (hop == this.path.size() - 1) return this.path.get(hop);
        return arc(this.path.get(hop), this.path.get(hop + 1), (tick - FLIGHT) / HOP - hop, 0.85D);
    }

    private static Vec3 arc(Vec3 from, Vec3 to, double k, double height) {
        return from.add(to.subtract(from).scale(k)).add(0.0D, height * 4.0D * k * (1.0D - k), 0.0D);
    }

    /** 화면: 앞으로 구른 각도(도) */
    public float spin(float partialTick) {
        double tick = this.tickCount + partialTick;
        double k = tick < FLIGHT ? tick / FLIGHT : (tick - FLIGHT) / HOP;
        return tick >= lands() ? 0.0F : (float) (k * 360.0D);
    }

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {}
    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isAttackable() { return false; }

    @Override
    public void writeSpawnData(FriendlyByteBuf data) {
        data.writeEnum(this.kind);
        write(data, this.from);
        data.writeVarInt(this.path.size());
        this.path.forEach(tile -> write(data, tile));
    }

    @Override
    public void readSpawnData(FriendlyByteBuf data) {
        this.kind = data.readEnum(TrapKind.class);
        this.from = read(data);
        List<Vec3> tiles = new ArrayList<>();
        for (int i = data.readVarInt(); i > 0; i--) tiles.add(read(data));
        this.path = tiles;
    }

    private static void write(FriendlyByteBuf data, Vec3 at) {
        data.writeDouble(at.x);
        data.writeDouble(at.y);
        data.writeDouble(at.z);
    }

    private static Vec3 read(FriendlyByteBuf data) {
        return new Vec3(data.readDouble(), data.readDouble(), data.readDouble());
    }
}
