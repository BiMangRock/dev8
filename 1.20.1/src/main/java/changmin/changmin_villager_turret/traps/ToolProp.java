package changmin.changmin_villager_turret.traps;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;

import java.util.UUID;

/** 도구를 쓸 때 잠깐 나타나는 것(신호탄, 화살비, 수리 키트, 수수께끼 알)이 함께 쓰는 몸통. 저장하지 않습니다. */
public abstract class ToolProp extends Entity implements IEntityAdditionalSpawnData {

    protected UUID owner = new UUID(0L, 0L);
    protected String ownerName = "";
    /** 화면에 나타나기 전에 이미 흐른 틱 */
    private int early;

    protected ToolProp(EntityType<? extends ToolProp> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    protected void ownedBy(UUID owner, String name) {
        this.owner = owner;
        this.ownerName = name;
    }

    /** 나타난 뒤 흐른 틱 */
    public int age() {
        return this.tickCount + this.early;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel server) work(server);
    }

    protected abstract void work(ServerLevel level);

    protected void sound(SoundEvent sound, float volume, float pitch) {
        this.playSound(sound, volume, pitch * (0.94F + this.random.nextFloat() * 0.12F));
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public void writeSpawnData(FriendlyByteBuf data) { data.writeVarInt(this.tickCount); }
    @Override public void readSpawnData(FriendlyByteBuf data) { this.early = data.readVarInt(); }
    @Override public boolean isAttackable() { return false; }
    @Override public AABB getBoundingBoxForCulling() { return this.getBoundingBox().inflate(4.0D); }
}
