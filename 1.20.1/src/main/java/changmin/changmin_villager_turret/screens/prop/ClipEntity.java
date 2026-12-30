package changmin.changmin_villager_turret.screens.prop;

import software.bernie.geckolib.animatable.GeoEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Set;

/**
 * 살아 있지 않은 물건(발판, 깃발, 표시)의 공통 부모.
 * 서버가 동작 이름, 시작 지점, 빠르기를 정하고 화면은 그대로 재생합니다. 한 번짜리 동작은 끝 자세로 멈춥니다.
 */
public abstract class ClipEntity extends Entity implements GeoEntity {

    private static final EntityDataAccessor<String> CLIP = SynchedEntityData.defineId(ClipEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> FROM = SynchedEntityData.defineId(ClipEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> SPEED = SynchedEntityData.defineId(ClipEntity.class, EntityDataSerializers.FLOAT);
    /** 같은 동작을 다시 틀어도 화면이 알 수 있도록 틀 때마다 하나씩 올립니다. */
    private static final EntityDataAccessor<Integer> SERIAL = SynchedEntityData.defineId(ClipEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);
    /** 지금 동작이 시작된 때 (서버와 화면이 각자 잽니다) */
    private int clipStart;

    protected ClipEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    protected abstract String firstClip();

    /** 끝없이 반복하는 동작들 */
    protected abstract Set<String> loops();

    @Override
    protected void defineSynchedData() {
        this.entityData.define(CLIP, this.firstClip());
        this.entityData.define(FROM, 0.0F);
        this.entityData.define(SPEED, 1.0F);
        this.entityData.define(SERIAL, 0);
    }

    protected void play(String clip) {
        play(clip, 0.0F, 1.0F);
    }

    /** @param fromSeconds 동작의 몇 초 자리부터 틀지 */
    protected void play(String clip, float fromSeconds, float speed) {
        this.entityData.set(CLIP, clip);
        this.entityData.set(FROM, fromSeconds);
        this.entityData.set(SPEED, speed);
        this.entityData.set(SERIAL, this.entityData.get(SERIAL) + 1);
        this.clipStart = this.tickCount;
    }

    public String clip() {
        return this.entityData.get(CLIP);
    }

    boolean isLooping() {
        return this.loops().contains(this.clip());
    }

    /** 이 동작을 튼 뒤로 지난 틱 */
    protected int clipTicks() {
        return this.tickCount - this.clipStart;
    }

    /** 동작 안에서의 지금 위치(틱) */
    double clipPosition(double partialTick) {
        return Math.max(0.0D, (this.clipTicks() + partialTick) * this.entityData.get(SPEED) + this.entityData.get(FROM) * 20.0D);
    }

    int clipSerial() {
        return this.entityData.get(SERIAL);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SERIAL.equals(key) && this.level().isClientSide) this.clipStart = this.tickCount;
    }

    /** 도안의 정면이 yaw 쪽을 보게 돌립니다. (투사체 렌더러를 함께 쓰기 때문에 각도를 바꿔 넣습니다) */
    public void face(float yaw) {
        float turned = 270.0F - yaw;
        this.setYRot(turned);
        this.yRotO = turned;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar data) {
        data.add(new ClipController(this));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.factory;
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
