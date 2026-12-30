package changmin.changmin_villager_turret.combat.fx;

import changmin.changmin_villager_turret.combat.CombatEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 전투 효과 하나. 모델은 이름으로 고르고, 하는 일은 {@link FxAction}이 맡습니다.
 *
 * 동작 순서는 play, (있으면) stay 되풀이, end 입니다. 시각은 틱으로 세고 서버와 화면이 같은 값을 씁니다.
 * 월드에 저장하지 않으므로 다시 접속하면 남아 있지 않습니다.
 */
public class FxEntity extends Entity {

    /** 끝나는 때를 아직 정하지 않음 */
    public static final int ENDLESS = Integer.MAX_VALUE;
    /** 이보다 늦게 본 화면은 처음부터 틀지 않고 지금 시각에 맞춥니다. */
    private static final int LATE_LIMIT = 5;

    private static final EntityDataAccessor<String> MODEL = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> HOST = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.INT);
    /** play의 길이. 이 뒤로는 stay */
    private static final EntityDataAccessor<Integer> PLAY = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.INT);
    /** end가 시작되는 틱 */
    private static final EntityDataAccessor<Integer> END_AT = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BORN = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.INT);

    /** 몸을 따라다닐 때의 높이(블록) */
    private static final EntityDataAccessor<Float> LIFT = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.FLOAT);
    /** 이 시각(틱)부터 강화+의 흔적이 이어받으므로 가운데 부분을 감춥니다. */
    private static final EntityDataAccessor<Integer> TAKEN_OVER = SynchedEntityData.defineId(FxEntity.class, EntityDataSerializers.INT);

    /** 함께 끝나는 효과 (땅을 덮는 모델) */
    @Nullable
    private FxEntity passenger;
    private int endTicks;
    private FxAction action = FxAction.NONE;
    @Nullable
    private UUID ownerId;
    private boolean synced;

    public FxEntity(EntityType<? extends FxEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** 한 번 틀고 사라지는 효과 */
    public static FxEntity once(ServerLevel level, String model, Vec3 at, float yaw, double seconds, @Nullable Entity owner, FxAction action) {
        return staying(level, model, at, yaw, seconds, 0.0D, 0.0D, owner, action);
    }

    /** play 뒤에 stay를 되풀이하다가 end로 사라지는 효과. stay가 음수면 스스로 끝나지 않습니다. */
    public static FxEntity staying(ServerLevel level, String model, Vec3 at, float yaw, double play, double stay, double end,
                                   @Nullable Entity owner, FxAction action) {
        FxEntity fx = new FxEntity(CombatEntities.FX.get(), level);
        fx.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        fx.entityData.set(MODEL, model);
        fx.entityData.set(PLAY, ticks(play));
        fx.entityData.set(END_AT, stay < 0.0D ? ENDLESS : ticks(play + stay));
        fx.entityData.set(BORN, (int) level.getGameTime());
        fx.endTicks = ticks(end);
        fx.ownerId = owner == null ? null : owner.getUUID();
        fx.action = action;
        return fx;
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20.0D);
    }

    public FxEntity size(float size) {
        this.entityData.set(SIZE, size);
        return this;
    }

    /** 이 몸을 따라다니고, 몸이 사라지면 함께 사라집니다. */
    public FxEntity attach(Entity host) {
        this.entityData.set(HOST, host.getId() + 1);
        return this;
    }

    /** 따라다니기를 그만두고 지금 자리에 남습니다. */
    public void release() {
        this.entityData.set(HOST, 0);
    }

    public FxEntity attach(Entity host, float lift) {
        this.entityData.set(LIFT, lift);
        return this.attach(host);
    }

    public FxEntity takenOverAt(double seconds) {
        this.entityData.set(TAKEN_OVER, ticks(seconds));
        return this;
    }

    public boolean isTakenOver(float partialTick) {
        return this.tickCount + partialTick >= this.entityData.get(TAKEN_OVER);
    }

    public void carry(FxEntity other) {
        this.passenger = other;
    }

    @Nullable
    public FxEntity passenger() {
        return this.passenger;
    }

    /** 지금부터 이만큼은 더 남아 있게 합니다. */
    public void stayFor(double seconds) {
        if (this.endAt() != ENDLESS) this.entityData.set(END_AT, Math.max(this.endAt(), this.tickCount + ticks(seconds)));
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        if (this.passenger != null && !this.level().isClientSide) this.passenger.finish();
    }

    public FxEntity spawn() {
        this.level().addFreshEntity(this);
        return this;
    }

    /** 지금부터 사라지는 동작을 시작합니다. */
    public void finish() {
        if (this.entityData.get(END_AT) > this.tickCount) this.entityData.set(END_AT, Math.max(this.tickCount, this.playTicks()));
    }

    public String model() { return this.entityData.get(MODEL); }
    public float size() { return this.entityData.get(SIZE); }
    public int playTicks() { return this.entityData.get(PLAY); }
    public int endAt() { return this.entityData.get(END_AT); }
    public boolean isEnding() { return this.tickCount >= this.endAt(); }

    /** 태어난 뒤 지난 시간(초) */
    public double age() { return this.tickCount * 0.05D; }

    /** 이번 틱에 그 시각(초)을 지났는지 */
    public boolean at(double seconds) { return this.tickCount == ticks(seconds); }

    @Nullable
    public Entity host() {
        int id = this.entityData.get(HOST) - 1;
        return id < 0 ? null : this.level().getEntity(id);
    }

    /** 효과를 낸 터렛이나 몹. 이미 사라졌으면 null */
    @Nullable
    public Entity owner() {
        return this.ownerId != null && this.level() instanceof ServerLevel level ? level.getEntity(this.ownerId) : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.synced) {
            this.synced = true;
            int late = (int) this.level().getGameTime() - this.entityData.get(BORN);
            if (this.level().isClientSide && late > LATE_LIMIT) this.tickCount = late;
        }
        if (this.entityData.get(HOST) > 0) {
            Entity host = this.host();
            if (host != null) {
                this.setPos(host.position().add(0.0D, this.entityData.get(LIFT), 0.0D));
            } else if (!this.level().isClientSide) {
                this.discard();
                return;
            }
        }
        if (this.level() instanceof ServerLevel level) {
            this.action.tick(this, level);
            if (this.endAt() != ENDLESS && this.tickCount >= this.endAt() + this.endTicks) this.discard();
        }
    }

    /**
     * 화면에 들어오는지 가릴 때 쓰는 상자. 엔티티는 작아도 모델은 크므로, 움직임까지 다 재어 본 크기에 여유를 두었습니다.
     * 더 큰 효과를 새로 만들면 여기도 넓혀야 화면 가장자리에서 갑자기 사라지지 않습니다.
     */
    @Override
    public AABB getBoundingBoxForCulling() {
        String model = this.model();
        double side = 8.5D, low = 7.5D, high = 10.5D;
        if (model.startsWith("combo/")) {
            side = 14.0D;
            low = 2.5D;
            high = 11.5D;
        } else {
            switch (model) {
                case "arrow_rain" -> high = 18.0D;
                case "thunder_strike" -> high = 24.0D;
                case "arrow_forest" -> {
                    side = 11.0D;
                    high = 28.0D;
                }
                default -> {}
            }
        }
        float size = this.size();
        return new AABB(this.getX() - side * size, this.getY() - low * size, this.getZ() - side * size,
                this.getX() + side * size, this.getY() + high * size, this.getZ() + side * size);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0D * 96.0D;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(MODEL, "");
        this.entityData.define(SIZE, 1.0F);
        this.entityData.define(HOST, 0);
        this.entityData.define(PLAY, 0);
        this.entityData.define(END_AT, ENDLESS);
        this.entityData.define(BORN, 0);
        this.entityData.define(LIFT, 0.0F);
        this.entityData.define(TAKEN_OVER, ENDLESS);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
