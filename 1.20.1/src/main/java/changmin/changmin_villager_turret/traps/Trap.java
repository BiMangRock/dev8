package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * 바닥에 한 칸씩 놓는 함정의 공통 부분. 좀비가 때리거나 화살이 맞지 않습니다.
 * 웅크린 채 빈손으로 우클릭하면 거둡니다. 함정 터렛이 던진 함정은 거둘 수 없습니다.
 */
public abstract class Trap extends Entity {

    /** 마지막으로 움직인 게임 시각. 아직이면 -1 */
    private static final EntityDataAccessor<Integer> USED_AT = SynchedEntityData.defineId(Trap.class, EntityDataSerializers.INT);
    /** 다른 함정이 위에서 튕기고 간 게임 시각 */
    private static final EntityDataAccessor<Integer> BUMPED_AT = SynchedEntityData.defineId(Trap.class, EntityDataSerializers.INT);
    private static final int TIME_MASK = 0x3FFFFFFF;

    /** 화면 쪽에서 채웁니다: 플레이어가 함정을 거두려고 웅크린 채 빈손을 들었는지. 그 밖에는 조준에 걸리지 않습니다. */
    public static BooleanSupplier picking = () -> false;

    /** 남은 횟수나 시간 */
    protected int left;
    /** 이 틱 전에는 다시 움직이지 않습니다. */
    private int restUntil;
    private int strikeIn = -1;
    @Nullable
    private UUID maker;
    private int orphaned;
    protected double power = 1.0D;

    // 화면
    private int usedTick = Integer.MIN_VALUE;
    private int bumpedTick = Integer.MIN_VALUE;

    protected Trap(EntityType<? extends Trap> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.left = full();
    }

    public abstract TrapKind kind();

    /** 새것의 횟수나 시간 */
    protected abstract int full();

    /** 쉬고 있지 않을 때 매 틱. 걸린 적을 찾아 {@link #use}를 부릅니다. */
    protected abstract void watch(ServerLevel level);

    /** 움직이기 시작한 뒤 정해 둔 틱이 지난 순간 */
    protected void strike(ServerLevel level) {}

    // ── 놓기 ──

    void place(Vec3 at, float yaw) {
        this.moveTo(at.x, at.y, at.z, yaw, 0.0F);
    }

    /** 함정 터렛이 던져 놓은 함정 */
    void madeBy(UUID turret, double power) {
        this.maker = turret;
        this.power = power;
    }

    @Nullable
    UUID maker() {
        return this.maker;
    }

    void bump() {
        this.entityData.set(BUMPED_AT, now());
    }

    // ── 움직이기 ──

    private int now() {
        return (int) (this.level().getGameTime() & TIME_MASK);
    }

    /**
     * 움직이기 시작합니다.
     *
     * @param strikeIn 이 틱 뒤에 {@link #strike}
     * @param rest     이 틱이 지나야 다시 움직임
     */
    protected void use(int strikeIn, int rest) {
        this.entityData.set(USED_AT, now());
        this.strikeIn = strikeIn;
        this.restUntil = this.tickCount + rest;
    }

    protected boolean isResting() {
        return this.tickCount < this.restUntil;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel server)) {
            show();
            return;
        }
        if (this.tickCount % 5 == 1) settle();
        if (this.maker != null && this.tickCount % 40 == 0) {
            // 던진 터렛이 쓰러지거나 거두어졌으면 함정도 곧 부서집니다
            this.orphaned = server.getEntity(this.maker) == null ? this.orphaned + 1 : 0;
            if (this.orphaned >= 5) crumble();
        }
        if (this.strikeIn >= 0 && this.strikeIn-- == 0) strike(server);
        if (this.isAlive() && !isResting()) watch(server);
    }

    /** 밑의 블록이 사라지면 내려앉습니다. */
    private void settle() {
        BlockPos below = BlockPos.containing(this.getX(), this.getY() - 0.2D, this.getZ());
        if (!this.level().getBlockState(below).getCollisionShape(this.level(), below).isEmpty()) return;
        if (this.getY() < this.level().getMinBuildHeight()) this.discard();
        else this.setPos(this.getX(), this.getY() - 1.0D, this.getZ());
    }

    /** 화면에서 매 틱 뿌리는 입자 */
    protected void show() {}

    /** 이 함정을 밟은 적 */
    protected List<LivingEntity> stepping(double radius) {
        return Foes.around(this.level(), this.position().add(0.0D, 0.5D, 0.0D), radius, 0.2D, true);
    }

    /** 피해를 준 것으로 칠 쪽: 던진 함정 터렛, 아니면 놓은 플레이어 */
    @Nullable
    protected Entity credit() {
        if (!(this.level() instanceof ServerLevel server)) return null;
        if (this.maker != null) return server.getEntity(this.maker);
        UUID owner = TurretOwnership.getOwner(this);
        return owner == null ? null : server.getPlayerByUUID(owner);
    }

    protected void hurt(LivingEntity foe, double damage) {
        Foes.hurt(foe, this, credit(), damage * this.power);
    }

    /** 한 번 쓴 것으로 치고, 다 썼으면 부서집니다. */
    protected void wear() {
        if (--this.left <= 0) crumble();
    }

    protected void crumble() {
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(kind().item())), this.getX(), this.getY() + 0.25D, this.getZ(), 18, 0.3D, 0.15D, 0.3D, 0.08D);
            server.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.2D, this.getZ(), 6, 0.25D, 0.1D, 0.25D, 0.02D);
        }
        sound(SoundEvents.ITEM_BREAK, 0.8F, 0.8F);
        this.discard();
    }

    protected void sound(SoundEvent sound, float volume, float pitch) {
        this.playSound(sound, volume, pitch * (0.94F + this.random.nextFloat() * 0.12F));
    }

    // ── 화면 ──

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!this.level().isClientSide) return;
        if (USED_AT.equals(key)) this.usedTick = seenAt(USED_AT);
        if (BUMPED_AT.equals(key)) this.bumpedTick = seenAt(BUMPED_AT);
    }

    private int seenAt(EntityDataAccessor<Integer> slot) {
        int at = this.entityData.get(slot);
        if (at < 0) return Integer.MIN_VALUE;
        int late = now() - at & TIME_MASK;
        return this.tickCount - (late > TIME_MASK / 2 ? 0 : late);
    }

    /** 화면: 몇 번째 움직임인지 구별하는 값 */
    public int useId() {
        return this.entityData.get(USED_AT);
    }

    /** 화면: 움직이기 시작한 뒤 흐른 틱. 움직인 적이 없으면 아주 큰 값 */
    public double sinceUse(float partialTick) {
        return this.usedTick == Integer.MIN_VALUE ? 1.0E6D : this.tickCount - this.usedTick + partialTick;
    }

    /** 화면: 튕김에 눌린 정도 (0~1) */
    public float squash(float partialTick) {
        if (this.bumpedTick == Integer.MIN_VALUE) return 0.0F;
        float k = (this.tickCount - this.bumpedTick + partialTick) / 6.0F;
        return k >= 1.0F ? 0.0F : Mth.sin(k * Mth.PI);
    }

    // ── 거두기 ──

    @Override
    public boolean isPickable() {
        return this.level().isClientSide && picking.getAsBoolean();
    }

    /** 지금 거둘 수 있는지. 심지에 불이 붙은 폭탄 통은 못 거둡니다. */
    protected boolean canPack() {
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown() || !player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (this.level().isClientSide || !this.isAlive() || !canPack()) return InteractionResult.sidedSuccess(this.level().isClientSide);
        if (!mayPack(player, this, this.maker != null)) return InteractionResult.FAIL;
        ItemStack stack = new ItemStack(kind().item());
        if (this.left != full()) stack.getOrCreateTag().putInt(TrapItem.LEFT, this.left);
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        sound(SoundEvents.ITEM_PICKUP, 0.6F, 1.0F);
        this.discard();
        return InteractionResult.CONSUME;
    }

    static boolean mayPack(Player player, Entity trap, boolean thrown) {
        if (thrown) {
            player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.trap.thrown").withStyle(ChatFormatting.YELLOW), true);
            return false;
        }
        if (TurretOwnership.canManage(player, trap)) return true;
        player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.owner.not_owner", TurretOwnership.getOwnerName(trap)).withStyle(ChatFormatting.RED), true);
        return false;
    }

    // ── 몸통 ──

    @Override
    protected void defineSynchedData() {
        this.entityData.define(USED_AT, -1);
        this.entityData.define(BUMPED_AT, -1);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains(TrapItem.LEFT)) this.left = tag.getInt(TrapItem.LEFT);
        if (tag.hasUUID("Maker")) this.maker = tag.getUUID("Maker");
        if (tag.contains("Power")) this.power = tag.getDouble("Power");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt(TrapItem.LEFT, this.left);
        if (this.maker != null) tag.putUUID("Maker", this.maker);
        tag.putDouble("Power", this.power);
    }

    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isAttackable() { return false; }
    @Override public boolean ignoreExplosion() { return true; }
    @Override public AABB getBoundingBoxForCulling() { return this.getBoundingBox().inflate(1.5D, 2.0D, 1.5D); }
}
