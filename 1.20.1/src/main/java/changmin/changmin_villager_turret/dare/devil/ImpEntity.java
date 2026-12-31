package changmin.changmin_villager_turret.dare.devil;

import changmin.changmin_villager_turret.dare.DareModule;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Comparator;

/** 주인을 졸졸 따라다니며 땅에 떨어진 토큰을 주워 오는 꼬마 악마. 싸우지 않고 맞지도 않습니다. 저장하지 않고 방울이 다시 부릅니다. */
public class ImpEntity extends Entity {

    private static final double FETCH_REACH = 12.0D;
    private static final int LAUGH_TICKS = 48;

    private static final EntityDataAccessor<Boolean> LAUGHING = SynchedEntityData.defineId(ImpEntity.class, EntityDataSerializers.BOOLEAN);

    private ServerPlayer owner;
    private int laughs;
    /** 화면에서 웃기 시작한 때 */
    private int laughedAt;
    private Vec3 target;
    private float targetYaw;
    private int steps;

    public ImpEntity(EntityType<? extends ImpEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    static void call(ServerPlayer owner) {
        ImpEntity imp = DareModule.IMP.get().create(owner.level());
        if (imp == null) return;
        imp.owner = owner;
        Vec3 at = imp.home();
        imp.moveTo(at.x, at.y, at.z, owner.getYRot(), 0.0F);
        owner.level().addFreshEntity(imp);
        imp.smoke();
    }

    boolean isOf(ServerPlayer player) {
        return this.owner == player;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(LAUGHING, false);
    }

    public boolean isLaughing() {
        return this.entityData.get(LAUGHING);
    }

    public float laughSeconds(float partialTick) {
        return (this.tickCount - this.laughedAt + partialTick) / 20.0F;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (LAUGHING.equals(key) && this.level().isClientSide) this.laughedAt = this.tickCount;
    }

    /** 주인의 왼쪽 어깨 뒤 */
    private Vec3 home() {
        Vec3 back = Vec3.directionFromRotation(0.0F, this.owner.getYRot()).scale(-1.0D);
        Vec3 side = Vec3.directionFromRotation(0.0F, this.owner.getYRot() - 90.0F);
        return this.owner.position().add(back.scale(0.9D)).add(side.scale(1.1D)).add(0.0D, 0.9D, 0.0D);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (this.steps > 0) {
                double share = 1.0D / this.steps;
                this.setPos(Mth.lerp(share, this.getX(), this.target.x), Mth.lerp(share, this.getY(), this.target.y), Mth.lerp(share, this.getZ(), this.target.z));
                this.setYRot(this.getYRot() + (float) (Mth.wrapDegrees(this.targetYaw - this.getYRot()) * share));
                this.steps--;
            }
            return;
        }
        if (this.owner == null || this.owner.isRemoved() || !this.owner.isAlive() || this.owner.isSpectator() || this.owner.level() != this.level()) {
            this.discard();
            return;
        }
        if (this.laughs > 0 && --this.laughs == 0) this.entityData.set(LAUGHING, false);
        ItemEntity token = this.level().getEntitiesOfClass(ItemEntity.class, this.owner.getBoundingBox().inflate(FETCH_REACH), item -> item.isAlive() && isToken(item) && !this.owner.getUUID().equals(ownerOf(item)))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        Vec3 to = token != null ? token.position().add(0.0D, 0.1D, 0.0D) : this.home();
        Vec3 way = to.subtract(this.position());
        double far = way.length();
        if (far > 24.0D) {
            this.setPos(to.x, to.y, to.z);
        } else if (far > 0.02D) {
            Vec3 step = way.scale(Math.min(1.0D, (token != null ? 0.45D : Math.max(0.05D, far * 0.16D)) / far));
            this.setPos(this.getX() + step.x, this.getY() + step.y, this.getZ() + step.z);
        }
        float yaw = token != null || far > 2.0D ? (float) Math.toDegrees(Mth.atan2(-way.x, way.z)) : this.owner.getYRot();
        this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 14.0F));
        // 닿으면 주인 발밑으로 던져 줍니다. 줍는 것은 주인이 합니다
        if (token != null && far < 0.8D) {
            token.setNoPickUpDelay();
            token.teleportTo(this.owner.getX(), this.owner.getY() + 0.3D, this.owner.getZ());
            this.level().playSound(null, this.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.5F, 1.4F);
            if (this.random.nextInt(4) == 0) this.laugh();
        }
    }

    private static boolean isToken(ItemEntity item) {
        net.minecraft.resources.ResourceLocation id = ForgeRegistries.ITEMS.getKey(item.getItem().getItem());
        return id != null && id.getPath().contains("token");
    }

    /** 주인이 일부러 버린 것은 주워 오지 않습니다. */
    private static java.util.UUID ownerOf(ItemEntity item) {
        return item.getOwner() == null ? null : item.getOwner().getUUID();
    }

    private void laugh() {
        this.laughs = LAUGH_TICKS;
        this.entityData.set(LAUGHING, true);
        this.level().playSound(null, this.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.NEUTRAL, 0.5F, 2.0F);
    }

    void smoke() {
        ((ServerLevel) this.level()).sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.4D, this.getZ(), 10, 0.2D, 0.3D, 0.2D, 0.01D);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!this.level().isClientSide && this.laughs == 0) this.laugh();
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        this.target = new Vec3(x, y, z);
        this.targetYaw = yaw;
        this.steps = 3;
    }

    @Override public boolean isPickable() { return true; }
    /** 주인의 공격을 가로막지 않습니다. */
    @Override public boolean skipAttackInteraction(Entity attacker) { return true; }
    @Override public boolean isInvulnerable() { return true; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
