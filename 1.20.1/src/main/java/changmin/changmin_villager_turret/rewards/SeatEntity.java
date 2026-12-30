package changmin.changmin_villager_turret.rewards;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** 왕좌에 앉을 때 잠깐 생기는 보이지 않는 자리. 일어나면 사라집니다. */
public class SeatEntity extends Entity {

    public SeatEntity(EntityType<? extends SeatEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** 이미 누가 앉아 있으면 false */
    static boolean sit(Level level, BlockPos pos, Direction facing, double height, Player player) {
        if (!level.getEntitiesOfClass(SeatEntity.class, new AABB(pos).inflate(0.2D), Entity::isVehicle).isEmpty()) return false;
        SeatEntity seat = new SeatEntity(RewardsModule.SEAT.get(), level);
        seat.moveTo(pos.getX() + 0.5D, pos.getY() + height, pos.getZ() + 0.5D, facing.toYRot(), 0.0F);
        level.addFreshEntity(seat);
        player.setYRot(seat.getYRot()); // 등받이가 아니라 앞을 봄. 앉을 때 서버가 자리와 함께 보내 줌
        player.setXRot(0.0F);
        if (!player.startRiding(seat, true)) {
            seat.discard();
            return false;
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;
        boolean onSeat = this.level().getBlockState(this.blockPosition()).getBlock() instanceof SeatBlock;
        if (!this.isVehicle() || !onSeat) {
            this.ejectPassengers();
            this.discard();
        }
    }

    @Override
    public double getPassengersRidingOffset() {
        return 0.0D;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 front = Vec3.atLowerCornerOf(this.getDirection().getNormal()).scale(1.3D);
        BlockPos floor = this.blockPosition();
        Vec3 target = new Vec3(this.getX() + front.x, floor.getY(), this.getZ() + front.z);
        boolean free = this.level().noCollision(passenger, passenger.getDimensions(passenger.getPose()).makeBoundingBox(target));
        return free ? target : new Vec3(this.getX(), floor.getY() + 1.6D, this.getZ());
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
