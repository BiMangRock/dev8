package changmin.changmin_villager_turret.moth;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/** 잠든 적의 머리 위에 뜨는 초승달. 깨면 스르르 사라집니다. */
public class MothDreamEntity extends Entity {

    public static final int FADE_TICKS = 8;
    private static final EntityDataAccessor<Integer> HOST = SynchedEntityData.defineId(MothDreamEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> END_AT = SynchedEntityData.defineId(MothDreamEntity.class, EntityDataSerializers.INT);

    @Nullable
    private LivingEntity sleeper;

    public MothDreamEntity(EntityType<? extends MothDreamEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static void over(LivingEntity sleeper) {
        MothDreamEntity dream = new MothDreamEntity(MothEntities.DREAM.get(), sleeper.level());
        dream.sleeper = sleeper;
        dream.entityData.set(HOST, sleeper.getId());
        dream.moveTo(sleeper.position());
        sleeper.level().addFreshEntity(dream);
    }

    @Nullable
    public Entity host() { return this.level().getEntity(this.entityData.get(HOST)); }
    public int endAt() { return this.entityData.get(END_AT); }

    @Override
    public void tick() {
        super.tick();
        Entity host = host();
        if (host != null) this.setPos(host.position());
        if (this.level().isClientSide) return;
        boolean asleep = this.sleeper != null && this.sleeper.isAlive() && MothSleep.isAsleep(this.sleeper);
        if (!asleep && this.tickCount < endAt()) this.entityData.set(END_AT, this.tickCount);
        if (this.tickCount >= endAt() + FADE_TICKS) this.discard();
    }

    @Override public AABB getBoundingBoxForCulling() { return this.getBoundingBox().inflate(1.5D, 4.0D, 1.5D); }
    @Override protected void defineSynchedData() { this.entityData.define(HOST, -1); this.entityData.define(END_AT, 100000); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isAttackable() { return false; }
}
