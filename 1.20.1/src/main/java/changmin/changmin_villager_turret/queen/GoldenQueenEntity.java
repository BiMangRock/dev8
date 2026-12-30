package changmin.changmin_villager_turret.queen;

import changmin.changmin_villager_turret.api.UnitVoice;
import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.banners.BannerEffects;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.animation.CalmLookAtPlayerGoal;
import changmin.changmin_villager_turret.feature.animation.TurretBodyControl;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * 황금 여왕. 쓰러진 적이 떨어뜨린 금을 주워 네 단계로 부자가 되고, 부자일수록 세집니다.
 * 5레벨에 탈것, 10레벨에 근위대, 15레벨에 각성을 얻습니다. 무엇을 할지는 {@link QueenBrain}이 정합니다.
 */
public class GoldenQueenEntity extends AbstractTurretEntity {

    public static final int NO_MOUNT = 0;
    public static final int CARRIAGE = 1;
    public static final int PALANQUIN = 2;

    /** 탈것이 하는 일 */
    public enum Ride {
        FREE, APPEAR, CHARGE, RAM
    }

    private static final EntityDataAccessor<Integer> TURRET_LEVEL = SynchedEntityData.defineId(GoldenQueenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> XP = SynchedEntityData.defineId(GoldenQueenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NEEDED_XP = SynchedEntityData.defineId(GoldenQueenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> GOLD = SynchedEntityData.defineId(GoldenQueenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(GoldenQueenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOUNT = SynchedEntityData.defineId(GoldenQueenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> RIDING = SynchedEntityData.defineId(GoldenQueenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> AWAKE = SynchedEntityData.defineId(GoldenQueenEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> UPGRADES = SynchedEntityData.defineId(GoldenQueenEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 탈것이 하는 일과 시작한 게임 시각의 아래쪽 자리 */
    private static final EntityDataAccessor<Integer> RIDE = SynchedEntityData.defineId(GoldenQueenEntity.class, EntityDataSerializers.INT);
    private static final int TIME_MASK = 0xFFFFFF;

    /** 쓰러지는 동작 2.2초와 자세를 잇는 시간 */
    private static final int DEATH_TICKS = 46;
    private static final int MAX_EXTRA_GOLD = 20;

    private final QueenBrain brain = new QueenBrain(this);
    @Nullable
    private BlockPos home;
    @Nullable
    private BlockPos rally;

    // 화면 쪽
    private final CoinRain rain = new CoinRain();
    private float pace;
    private float paceO;

    public GoldenQueenEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(BlockPathTypes.WATER, -1.0F);
        this.setPathfindingMalus(BlockPathTypes.DANGER_FIRE, -1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.MOVEMENT_SPEED, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 24.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(TURRET_LEVEL, 1);
        this.entityData.define(XP, 0);
        this.entityData.define(NEEDED_XP, 2);
        this.entityData.define(GOLD, 0);
        this.entityData.define(TIER, 0);
        this.entityData.define(MOUNT, NO_MOUNT);
        this.entityData.define(RIDING, false);
        this.entityData.define(AWAKE, false);
        this.entityData.define(UPGRADES, new CompoundTag());
        this.entityData.define(RIDE, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new CalmLookAtPlayerGoal(this, 8.0F));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false,
                target -> Foes.isEnemy(target) && target.distanceToSqr(post()) <= Mth.square(range() + 4.0D)));
    }

    // ── 상태 ──

    /** 0 빈손, 1 넉넉함, 2 부자, 3 황금 가득 */
    public int tier() { return this.entityData.get(TIER); }
    public int gold() { return this.entityData.get(GOLD); }
    public int mount() { return this.entityData.get(MOUNT); }
    public boolean isRiding() { return this.entityData.get(RIDING); }
    public boolean isAwake() { return this.entityData.get(AWAKE); }
    public boolean isFlying() { return isAwake() && !isRiding(); }
    public int upgrade(QueenUpgrade upgrade) { return this.entityData.get(UPGRADES).getInt(upgrade.id); }
    public double range() { return QueenConfig.RANGE.get(); }
    public int tossTicks() { return Math.max(26, QueenConfig.TOSS_TICKS.get() - upgrade(QueenUpgrade.RELOAD) * 3); }
    public float tossDamage() { return (float) ((QueenConfig.TOSS_DAMAGE.get() + upgrade(QueenUpgrade.DAMAGE) * 0.75D) * (1.0D + tier() * 0.25D)); }
    public double vaultDamage(int spent) {
        return (QueenConfig.VAULT_DAMAGE.get() + spent * QueenConfig.VAULT_DAMAGE_PER_GOLD.get()) * (1.0D + upgrade(QueenUpgrade.VAULT) * 0.2D);
    }
    public float guardDamage() { return (float) (QueenConfig.GUARD_DAMAGE.get() + upgrade(QueenUpgrade.GUARD) * 1.5D); }

    public Ride ride() { return Ride.values()[this.entityData.get(RIDE) >>> 24 & 3]; }

    /** 지금 하는 일을 시작한 뒤 지난 틱 */
    public float rideTicks(float partialTick) {
        return ((int) (this.level().getGameTime() - this.entityData.get(RIDE)) & TIME_MASK) + partialTick;
    }

    void setTier(int tier) { this.entityData.set(TIER, Mth.clamp(tier, 0, 3)); }
    void setGold(int gold) { this.entityData.set(GOLD, Mth.clamp(gold, 0, QueenConfig.goldFor(3) + MAX_EXTRA_GOLD)); }
    void setMount(int mount) { this.entityData.set(MOUNT, mount); }
    void setAwake(boolean awake) { this.entityData.set(AWAKE, awake); }
    void setRide(Ride ride) { this.entityData.set(RIDE, ride.ordinal() << 24 | (int) (this.level().getGameTime() & TIME_MASK)); }

    void setRiding(boolean riding) {
        this.entityData.set(RIDING, riding);
        this.setMaxUpStep(riding ? 1.1F : 0.6F);
    }

    private void refreshAttributes() {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40.0D + (getTurretLevel() - 1) * 5.0D + upgrade(QueenUpgrade.HEALTH) * 6.0D);
    }

    /** 지킬 자리: 깃발이 부르면 깃발, 아니면 처음 놓인 자리 */
    Vec3 post() {
        BlockPos at = this.rally != null ? this.rally : this.home;
        return at == null ? this.position() : Vec3.atBottomCenterOf(at);
    }

    @Override
    public boolean rallyTo(BlockPos pos) {
        this.rally = pos.immutable();
        return true;
    }

    @Override
    public void stopRally() {
        this.rally = null;
    }

    // ── 동작 ──

    @Override
    public UnitAnimationSet animationSet() {
        if (isRiding()) return QueenMove.MOUNTED;
        if (isAwake()) return QueenMove.FLYING;
        return tier() == 3 ? QueenMove.THRONE : tier() == 2 ? QueenMove.BEFORE_THRONE : QueenMove.STANDING;
    }

    UnitAction action(QueenMove move) {
        return animationSet().actions().get(move.ordinal());
    }

    @Override
    public String baseAnimation() {
        String pose = isRiding() || !isAwake() && tier() == 3 ? "_rich" : isAwake() ? "_fly" : "";
        if (isDeadOrDying()) return "death" + pose;
        if (isRiding()) return ride() == Ride.CHARGE ? "charge_rich" : "idle_rich";
        return (this.pace > (isAwake() ? 0.06F : 0.02F) ? "walk" : "idle") + pose;
    }

    /** 자세마다 쓰러지는 동작이 달라 한 번짜리 동작으로 직접 틉니다. */
    @Override
    public boolean hasDeathAnimation() {
        return false;
    }

    @Override
    protected void onDamaged() {
        this.animator.playIfFree(action(QueenMove.HURT));
    }

    @Override
    protected boolean isFighting() {
        return super.isFighting() || isRiding() && ride() == Ride.CHARGE;
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new Body(this);
    }

    /** 걷거나 달릴 때는 가는 쪽으로, 서 있을 때는 다른 터렛처럼 */
    private static final class Body extends TurretBodyControl {

        private final GoldenQueenEntity queen;

        Body(GoldenQueenEntity queen) {
            super(queen);
            this.queen = queen;
        }

        @Override
        public void clientTick() {
            double dx = this.queen.getX() - this.queen.xo;
            double dz = this.queen.getZ() - this.queen.zo;
            if (this.queen.isDeadOrDying() || dx * dx + dz * dz < 6.0E-4D) {
                super.clientTick();
                return;
            }
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            this.queen.yBodyRot = Mth.approachDegrees(this.queen.yBodyRot, yaw, this.queen.isRiding() ? 9.0F : 16.0F);
        }
    }

    // ── 매 틱 ──

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.home == null) {
            this.home = BlockPos.containing(this.getX(), this.getY() + 0.1D, this.getZ());
            refreshAttributes();
        }
        this.setNoGravity(isFlying());
        this.brain.tick((ServerLevel) this.level());
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) return;
        this.paceO = this.pace;
        double dx = this.getX() - this.xo, dy = isFlying() ? this.getY() - this.yo : 0.0D, dz = this.getZ() - this.zo;
        this.pace += ((float) Math.sqrt(dx * dx + dy * dy + dz * dz) - this.pace) * 0.35F;
        this.rain.tick(this, isFlying() && this.isAlive(), this.pace > 0.06F);
    }

    private static final byte EVENT_TWIRL = 70;

    /** 금화를 둥글게 흩뿌리는 순간을 화면 쪽에 알립니다. */
    void announceTwirl() { this.level().broadcastEntityEvent(this, EVENT_TWIRL); }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_TWIRL) this.rain.ring(this);
        else super.handleEntityEvent(id);
    }

    public CoinRain rain() { return this.rain; }
    /** 한 틱에 움직인 거리(칸). 부드럽게 이은 값 */
    public float pace(float partialTick) { return Mth.lerp(partialTick, this.paceO, this.pace); }

    /** 날 때는 스스로 정한 속도로만 움직입니다. */
    @Override
    public void travel(Vec3 input) {
        if (!isFlying() || this.isDeadOrDying()) {
            super.travel(input);
        } else if (this.isEffectiveAi()) {
            this.move(MoverType.SELF, this.getDeltaMovement());
        }
    }

    void flecks(int count, double spread) {
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()),
                    this.getX(), this.getY(0.5D), this.getZ(), count, spread, this.getBbHeight() * 0.3D, spread, 0.15D);
        }
    }

    // ── 자라기 ──

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity victim) {
        boolean killed = super.killedEntity(level, victim);
        if (Foes.isEnemy(victim) || changmin.changmin_villager_turret.zombieTribe.IZombieTribe.isZombieTribe(victim)) addXp(1);
        return killed;
    }

    @Override
    public void addXp(int amount) {
        int xp = getXp() + BannerEffects.xp(this, amount);
        if (xp < getNeededXp()) {
            this.entityData.set(XP, xp);
            return;
        }
        int level = getTurretLevel() + 1;
        this.entityData.set(XP, xp - getNeededXp());
        this.entityData.set(NEEDED_XP, getNeededXp() + 1);
        this.entityData.set(TURRET_LEVEL, level);
        refreshAttributes();
        this.heal(this.getMaxHealth() * 0.3F);
        this.playSound(ModSounds.TURRET_COMMON_LEVEL_UP.get(), 1.0F, 1.2F);
        this.celebrateLevelUp(level);
        this.spawnAtLocation(lowToken(), 0.5F);
    }

    // ── 업그레이드 ──

    public ItemStack lowToken() {
        return TurretTradeUtil.boundToken(QueenItems.TOKEN_LOW.get(), this, 1,
                TurretTradeUtil.tr("item.changmin_villager_turret.golden_queen_point_token_low"), 0xFFD75E);
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) this.offers = QueenUpgrade.offers(this);
        return this.offers;
    }

    @Override
    protected void onTradeCompleted(MerchantOffer offer) {
        offer.increaseUses();
        if (this.level().isClientSide) return;
        QueenUpgrade upgrade = QueenUpgrade.byId(TurretTradeUtil.upgradeType(offer.getResult()));
        if (upgrade == null || !upgrade.canBuy(this)) return;
        CompoundTag tag = this.entityData.get(UPGRADES).copy();
        tag.putInt(upgrade.id, tag.getInt(upgrade.id) + 1);
        this.entityData.set(UPGRADES, tag);
        refreshAttributes();
        if (upgrade == QueenUpgrade.HEALTH) this.heal(6.0F);
        this.playSound(ModSounds.TURRET_COMMON_UPGRADE.get(), 1.0F, 1.1F);
        this.refreshTradeScreen();
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.level().isClientSide) {
            this.setTradingPlayer(player);
            this.openTradingScreen(player, this.getDisplayName(), 1);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override public boolean hasLevelLooks() { return false; }
    @Override public int getTurretLevel() { return this.entityData.get(TURRET_LEVEL); }
    @Override public int getXp() { return this.entityData.get(XP); }
    @Override public int getNeededXp() { return this.entityData.get(NEEDED_XP); }
    @Override public Component getDisplayName() { return this.getType().getDescription(); }

    // ── 몸 ──

    /** 나는 모습은 발밑에서 1.4칸 떠 있으므로 그만큼 키가 큽니다. */
    @Override
    public EntityDimensions getDimensions(Pose pose) {
        if (isRiding()) return EntityDimensions.fixed(1.9F, 3.2F);
        if (isAwake()) return EntityDimensions.fixed(0.9F, 3.4F);
        return tier() == 3 ? EntityDimensions.fixed(1.3F, 2.6F) : EntityDimensions.fixed(0.7F, 1.95F);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (TIER.equals(key) || RIDING.equals(key) || AWAKE.equals(key)) this.refreshDimensions();
    }

    /** 마차는 여왕보다 앞뒤로 훨씬 깁니다. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(isRiding() || isAwake() ? 5.0D : 1.5D);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level().isClientSide) return;
        this.setNoGravity(false);
        this.animator.play(action(QueenMove.DEATH));
        this.playSound(SoundEvents.CHAIN_BREAK, 1.2F, 0.8F);
        this.brain.dismissGuards();
    }

    @Override
    protected void tickDeath() {
        if (++this.deathTime < DEATH_TICKS || this.level().isClientSide) return;
        flecks(40, 0.6D);
        this.remove(RemovalReason.KILLED);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide) this.brain.dismissGuards();
        super.remove(reason);
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    // ── 저장 ──

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("TurretLevel", getTurretLevel());
        tag.putInt("TurretXP", getXp());
        tag.putInt("NeededXP", getNeededXp());
        tag.putInt("QueenGold", gold());
        tag.putInt("QueenTier", tier());
        tag.putInt("QueenMount", mount());
        tag.putBoolean("QueenRiding", isRiding());
        tag.putBoolean("QueenAwake", isAwake());
        tag.put("QueenUpgrades", this.entityData.get(UPGRADES).copy());
        this.brain.save(tag);
        if (this.home != null) {
            tag.put("Home", NbtUtils.writeBlockPos(this.home));
            tag.putUUID("HomeOwner", this.getUUID());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("TurretLevel")) this.entityData.set(TURRET_LEVEL, tag.getInt("TurretLevel"));
        if (tag.contains("TurretXP")) this.entityData.set(XP, tag.getInt("TurretXP"));
        if (tag.contains("NeededXP")) this.entityData.set(NEEDED_XP, tag.getInt("NeededXP"));
        this.entityData.set(GOLD, Math.max(0, tag.getInt("QueenGold")));
        setTier(tag.getInt("QueenTier"));
        setMount(Mth.clamp(tag.getInt("QueenMount"), NO_MOUNT, PALANQUIN));
        setAwake(tag.getBoolean("QueenAwake"));
        setRiding(tag.getBoolean("QueenRiding") && mount() != NO_MOUNT);
        this.entityData.set(UPGRADES, tag.getCompound("QueenUpgrades"));
        this.brain.load(tag);
        // 알로 거뒀다가 다시 놓으면 새 여왕이므로 옛 자리는 잊습니다.
        this.home = tag.hasUUID("HomeOwner") && tag.getUUID("HomeOwner").equals(this.getUUID()) ? NbtUtils.readBlockPos(tag.getCompound("Home")) : null;
        refreshAttributes();
        if (tag.contains("Health")) this.setHealth(Math.min(tag.getFloat("Health"), this.getMaxHealth()));
    }

    @Override protected UnitVoice voice() { return UnitVoice.QUEEN; }
}
