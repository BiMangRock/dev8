package changmin.changmin_villager_turret.moth;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;

/** 잠가루가 퍼지는 모습. 그림만 있고, 적을 재우는 일은 {@link MothBrain}이 합니다. */
public class MothPowderEntity extends Entity {

    private static final int LIFE = 92;

    public MothPowderEntity(EntityType<? extends MothPowderEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** 잠가루 동작이 시작될 때 부릅니다. */
    static void spread(MothWitchEntity witch) {
        MothPowderEntity powder = new MothPowderEntity(MothEntities.POWDER.get(), witch.level());
        powder.moveTo(witch.getX(), witch.getY(), witch.getZ(), witch.yBodyRot, 0.0F);
        witch.level().addFreshEntity(powder);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.tickCount >= LIFE) this.discard();
    }

    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 80.0D * 80.0D; }
    @Override public AABB getBoundingBoxForCulling() { return this.getBoundingBox().inflate(9.0D, 4.0D, 9.0D); }
    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isAttackable() { return false; }
}
