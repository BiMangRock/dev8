package changmin.changmin_villager_turret.queen;

import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.allies.gold.GoldRules;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import com.mojang.logging.LogUtils;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 돈주머니를 받고 여왕 편이 된 적. 원래 몹의 저장 내용을 품고 싸우다가, 약속한 시간이 지나면 그 몹으로 돌아갑니다.
 * 원래 몹과 다른 엔티티라서 다른 터렛이 노리지 않고, 웨이브에서도 그동안은 잡은 것으로 칩니다.
 */
public class BribedEntity extends PathfinderMob implements IAlly, IEntityAdditionalSpawnData {

    /** 웨이브 좀비에 붙는 꼬리표 (AbstractResourceVillagerEntity) */
    private static final String SPAWNER_TAG = "changmin_resource_spawner";
    private static final double WAVE_RANGE = 80.0D;
    private static final double MAX_HEALTH = 200.0D;

    private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(BribedEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(BribedEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> LEAVING = SynchedEntityData.defineId(BribedEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int LEAVE_TICKS = 10;

    private CompoundTag form = new CompoundTag();
    @Nullable
    private UUID queenId;
    private int ticksLeft = 180;

    // 화면 쪽
    /** 대신 그릴 원래 몹 */
    @Nullable
    public Entity puppet;
    private int leaveAge;

    public BribedEntity(EntityType<? extends BribedEntity> type, Level level) {
        super(type, level);
        this.setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0D).add(Attributes.ATTACK_DAMAGE, 4.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D).add(Attributes.FOLLOW_RANGE, 20.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.1D, true));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 5, true, false, Foes::isEnemy));
    }

    // ── 매수 ──

    public static boolean canBribe(LivingEntity foe) {
        return foe instanceof Mob && Foes.isEnemy(foe) && !Foes.isBoss(foe) && !foe.getType().is(GoldRules.IMMUNE)
                && foe.getMaxHealth() <= MAX_HEALTH && !foe.isPassenger() && !foe.isVehicle();
    }

    static void bribe(ServerLevel level, GoldenQueenEntity queen, LivingEntity victim) {
        if (!canBribe(victim)) return;
        BribedEntity ally = turn(level, (Mob) victim, (QueenConfig.BRIBE_SECONDS.get() + queen.upgrade(QueenUpgrade.BRIBE) * 2) * 20);
        if (ally == null) return;
        ally.queenId = queen.getUUID();
        var attack = ally.getAttribute(Attributes.ATTACK_DAMAGE);
        attack.setBaseValue(attack.getBaseValue() + queen.getTurretLevel() * 0.3D);
    }

    /** 여왕 없이도 편을 바꿉니다. 바꿀 수 없으면 null */
    @Nullable
    public static BribedEntity turn(ServerLevel level, Mob mob, int ticks) {
        BribedEntity ally = new BribedEntity(QueenEntities.BRIBED.get(), level);
        ally.form.putString("Id", EntityType.getKey(mob.getType()).toString());
        ally.form.put("Mob", mob.saveWithoutId(new CompoundTag()));
        ally.ticksLeft = ticks;
        ally.entityData.set(WIDTH, mob.getBbWidth());
        ally.entityData.set(HEIGHT, mob.getBbHeight());
        ally.moveTo(mob.getX(), mob.getY(), mob.getZ(), mob.yBodyRot, 0.0F);
        ally.setYBodyRot(mob.yBodyRot);
        ally.setYHeadRot(mob.yHeadRot);
        var attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        ally.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(20.0D, mob.getMaxHealth()));
        ally.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(attack == null ? 3.0D : Math.max(3.0D, attack.getValue()));
        ally.setHealth(ally.getMaxHealth());
        ally.setPersistenceRequired();
        if (!level.addFreshEntity(ally)) return null;
        mob.discard();
        ally.setDeltaMovement(0.0D, 0.3D, 0.0D);
        ally.flecks(30);
        ally.playSound(SoundEvents.ARMOR_EQUIP_GOLD, 1.3F, 1.1F);
        ally.playSound(SoundEvents.PLAYER_LEVELUP, 0.5F, 1.6F);
        return ally;
    }

    /** 여왕이 산 것이 아니라 스스로 넘어온 적인지 */
    public boolean isTraitor() {
        return this.queenId == null;
    }

    /** 곧 떠납니다. */
    public void leaveSoon() {
        this.ticksLeft = Math.min(this.ticksLeft, LEAVE_TICKS + 1);
    }

    boolean serves(GoldenQueenEntity queen) {
        return this.isAlive() && queen.getUUID().equals(this.queenId);
    }

    @Nullable
    private GoldenQueenEntity queen() {
        return this.queenId != null && this.level() instanceof ServerLevel server && server.getEntity(this.queenId) instanceof GoldenQueenEntity queen ? queen : null;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity victim)) return false;
        GoldenQueenEntity queen = queen();
        boolean hit = Foes.hurt(victim, this, queen, this.getAttributeValue(Attributes.ATTACK_DAMAGE));
        if (hit) victim.knockback(0.4D, this.getX() - victim.getX(), this.getZ() - victim.getZ());
        return hit;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (--this.ticksLeft == LEAVE_TICKS) this.entityData.set(LEAVING, true);
        if (this.ticksLeft <= 0) turnBack((ServerLevel) this.level());
    }

    /** 옷이 벗겨지고 다시 적이 됩니다. 웨이브가 끝났으면 그냥 떠납니다. */
    private void turnBack(ServerLevel level) {
        flecks(20);
        this.playSound(SoundEvents.ARMOR_EQUIP_LEATHER, 1.0F, 0.8F);
        CompoundTag nbt = this.form.getCompound("Mob").copy();
        String spawner = nbt.getCompound("ForgeData").getString(SPAWNER_TAG);
        boolean over = !spawner.isEmpty() && level.getEntitiesOfClass(AbstractResourceVillagerEntity.class,
                this.getBoundingBox().inflate(WAVE_RANGE), AbstractResourceVillagerEntity::isCombatPhase).isEmpty();
        if (!over) {
            nbt.putString("id", this.form.getString("Id"));
            nbt.putFloat("Health", Math.max(1.0F, nbt.getFloat("Health") * 0.5F));
            nbt.putShort("HurtTime", (short) 0);
            Entity mob = EntityType.loadEntityRecursive(nbt, level, entity -> {
                entity.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
                return entity;
            });
            this.discard();
            if (mob == null || !level.tryAddFreshEntityWithPassengers(mob)) LogUtils.getLogger().warn("매수한 몹을 돌려놓지 못했습니다: {}", this.form.getString("Id"));
            return;
        }
        this.discard();
    }

    private void flecks(int count) {
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()),
                    this.getX(), this.getY(0.55D), this.getZ(), count, 0.25D, 0.4D, 0.25D, 0.15D);
        }
    }

    // ── 화면 쪽 ──

    public CompoundTag form() { return this.form; }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide && this.entityData.get(LEAVING)) this.leaveAge++;
    }

    @Override
    public void aiStep() {
        this.updateSwingTime();
        super.aiStep();
    }

    /** 근위대 옷이 입혀진 정도. 입을 때 살짝 커졌다가 맞고, 벗을 때 줄어듭니다. */
    public float outfit(float partialTick) {
        float t = (this.tickCount + partialTick) / 20.0F;
        float on = Mth.clamp(t / 0.35F, 0.0F, 1.0F) * (1.0F + 0.25F * Mth.sin(Mth.clamp(t / 0.5F, 0.0F, 1.0F) * Mth.PI));
        return this.leaveAge == 0 ? on : on * Mth.clamp(1.0F - (this.leaveAge + partialTick) / LEAVE_TICKS, 0.0F, 1.0F);
    }

    // ── 몸 ──

    @Override public EntityDimensions getDimensions(Pose pose) { return EntityDimensions.fixed(this.entityData.get(WIDTH), this.entityData.get(HEIGHT)); }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (WIDTH.equals(key) || HEIGHT.equals(key)) this.refreshDimensions();
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ARMOR_EQUIP_CHAIN; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ZOMBIE_DEATH; }
    @Override protected boolean shouldDropLoot() { return false; }

    // ── 저장과 전송 ──

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(WIDTH, 0.6F);
        this.entityData.define(HEIGHT, 1.95F);
        this.entityData.define(LEAVING, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Form", this.form);
        tag.putInt("TicksLeft", this.ticksLeft);
        tag.putFloat("Width", this.entityData.get(WIDTH));
        tag.putFloat("Height", this.entityData.get(HEIGHT));
        if (this.queenId != null) tag.putUUID("Queen", this.queenId);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.form = tag.getCompound("Form");
        this.ticksLeft = tag.getInt("TicksLeft");
        this.entityData.set(WIDTH, tag.getFloat("Width"));
        this.entityData.set(HEIGHT, tag.getFloat("Height"));
        if (tag.hasUUID("Queen")) this.queenId = tag.getUUID("Queen");
    }

    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }

    @Override
    public void writeSpawnData(FriendlyByteBuf buffer) {
        CompoundTag shown = this.form.copy();
        for (String heavy : new String[]{"Brain", "Attributes", "ForgeData", "ForgeCaps", "UUID", "Passengers", "ActiveEffects", "Motion", "Leash"}) shown.getCompound("Mob").remove(heavy);
        buffer.writeNbt(shown);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buffer) {
        CompoundTag tag = buffer.readNbt();
        this.form = tag == null ? new CompoundTag() : tag;
    }
}
