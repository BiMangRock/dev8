package changmin.changmin_villager_turret.moth;

import changmin.changmin_villager_turret.api.Ultimate;
import changmin.changmin_villager_turret.api.UnitVoice;
import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.banners.BannerEffects;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.animation.CalmLookAtPlayerGoal;
import changmin.changmin_villager_turret.feature.animation.TurretBodyControl;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * 영웅 나방 마녀. 빛나방으로 싸우고, 자랄수록 잠가루, 고치 보호막, 달실 사슬, 궁극기 보름달을 배웁니다.
 * 자리를 옮길 때는 지팡이에 옆으로 앉아 날아갑니다. 무엇을 할지는 {@link MothBrain}이 정합니다.
 */
public class MothWitchEntity extends AbstractTurretEntity {

    private static final EntityDataAccessor<Integer> TURRET_LEVEL = SynchedEntityData.defineId(MothWitchEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> XP = SynchedEntityData.defineId(MothWitchEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NEEDED_XP = SynchedEntityData.defineId(MothWitchEntity.class, EntityDataSerializers.INT);
    /** 지팡이에 앉아 있는지. 올라타기 시작할 때부터 내려앉기 시작할 때까지 */
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(MothWitchEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> UPGRADES = SynchedEntityData.defineId(MothWitchEntity.class, EntityDataSerializers.COMPOUND_TAG);

    /** 무릎을 꿇는 동작 2.2초 뒤에 나방이 되어 흩어집니다. */
    private static final int DEATH_TICKS = 66;
    /** 쓰러진 뒤 몸이 나방으로 바뀌기 시작하는 때(틱) */
    public static final int SCATTER_TICK = 40;

    private final MothBrain brain = new MothBrain(this);
    @Nullable
    private BlockPos home;
    @Nullable
    private BlockPos rally;

    public MothWitchEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setMaxUpStep(1.1F);
        this.setPathfindingMalus(BlockPathTypes.WATER, -1.0F);
        this.setPathfindingMalus(BlockPathTypes.DANGER_FIRE, -1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 36.0D)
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
        this.entityData.define(FLYING, false);
        this.entityData.define(UPGRADES, new CompoundTag());
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new CalmLookAtPlayerGoal(this, 8.0F));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false,
                target -> Foes.isEnemy(target) && target.distanceToSqr(post()) <= Mth.square(range() + 4.0D)));
    }

    // ── 상태 ──

    public boolean isFlying() { return this.entityData.get(FLYING); }
    void setFlying(boolean flying) { this.entityData.set(FLYING, flying); }
    public int upgrade(MothUpgrade upgrade) { return this.entityData.get(UPGRADES).getInt(upgrade.id); }
    public double range() { return MothConfig.RANGE.get(); }
    int mothCount() { return 3 + upgrade(MothUpgrade.COUNT); }
    double mothDamage() { return MothConfig.MOTH_DAMAGE.get() + upgrade(MothUpgrade.DAMAGE) * 0.75D; }
    double lanternDamage() { return MothConfig.LANTERN_DAMAGE.get() * (1.0D + upgrade(MothUpgrade.LANTERN) * 0.2D); }
    double sleepSeconds() { return MothConfig.POWDER_SECONDS.get() + upgrade(MothUpgrade.POWDER) * 0.5D; }
    double cocoonHealth() { return MothConfig.COCOON_HEALTH.get() + upgrade(MothUpgrade.COCOON) * 10.0D; }
    double chainPower() { return 1.0D + upgrade(MothUpgrade.CHAIN) * 0.2D; }
    double moonPower() { return 1.0D + upgrade(MothUpgrade.MOON) * 0.2D; }

    private void refreshAttributes() {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(36.0D + (getTurretLevel() - 1) * 5.0D + upgrade(MothUpgrade.HEALTH) * 6.0D);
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
        return MothMove.SET;
    }

    @Override
    public String baseAnimation() {
        return isDeadOrDying() ? "death" : isFlying() ? "walk" : "idle";
    }

    /** 쓰러지는 동작을 한 번짜리 동작으로 직접 틉니다. */
    @Override
    public boolean hasDeathAnimation() {
        return false;
    }

    @Override
    protected void onDamaged() {
        if (!isFlying()) this.animator.playIfFree(MothMove.HURT.action);
    }

    @Override
    protected boolean isFighting() {
        return super.isFighting() && !isFlying();
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new Body(this);
    }

    /** 날아갈 때는 가는 쪽으로, 서 있을 때는 다른 터렛처럼 */
    private static final class Body extends TurretBodyControl {

        private final MothWitchEntity witch;

        Body(MothWitchEntity witch) {
            super(witch);
            this.witch = witch;
        }

        @Override
        public void clientTick() {
            double dx = this.witch.getX() - this.witch.xo;
            double dz = this.witch.getZ() - this.witch.zo;
            if (this.witch.isDeadOrDying() || dx * dx + dz * dz < 6.0E-4D) {
                super.clientTick();
                return;
            }
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            this.witch.yBodyRot = Mth.approachDegrees(this.witch.yBodyRot, yaw, 10.0F);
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
        this.brain.tick((ServerLevel) this.level());
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide && this.isAlive() && isFlying() && this.tickCount % 2 == 0) {
            float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
            Vec3 tail = this.position().add(Mth.sin(yaw) * 0.9D, 1.1D, -Mth.cos(yaw) * 0.9D);
            this.level().addParticle(this.random.nextBoolean() ? MothDust.GOLD.get() : MothDust.LILAC.get(), tail.x + this.random.nextGaussian() * 0.12D,
                    tail.y + this.random.nextGaussian() * 0.12D, tail.z + this.random.nextGaussian() * 0.12D, 0.0D, 0.0D, 0.0D);
        }
    }

    /** 쓰러진 뒤 나방으로 바뀐 정도(0~1) */
    public float scattered(float partialTick) {
        return isDeadOrDying() ? Mth.clamp((this.deathTime + partialTick - SCATTER_TICK) / 9.0F, 0.0F, 1.0F) : 0.0F;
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
        return TurretTradeUtil.boundToken(MothItems.TOKEN_LOW.get(), this, 1,
                TurretTradeUtil.tr("item.changmin_villager_turret.moth_witch_point_token_low"), 0xC79CFF);
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) this.offers = MothUpgrade.offers(this);
        return this.offers;
    }

    @Override
    protected void onTradeCompleted(MerchantOffer offer) {
        offer.increaseUses();
        if (this.level().isClientSide) return;
        MothUpgrade upgrade = MothUpgrade.byId(TurretTradeUtil.upgradeType(offer.getResult()));
        if (upgrade == null || !upgrade.canBuy(this)) return;
        CompoundTag tag = this.entityData.get(UPGRADES).copy();
        tag.putInt(upgrade.id, tag.getInt(upgrade.id) + 1);
        this.entityData.set(UPGRADES, tag);
        refreshAttributes();
        if (upgrade == MothUpgrade.HEALTH) this.heal(6.0F);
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
    @Override public Ultimate ultimate() { return this.brain.ultimate(); }

    @Override public int getTurretLevel() { return this.entityData.get(TURRET_LEVEL); }
    @Override public int getXp() { return this.entityData.get(XP); }
    @Override public int getNeededXp() { return this.entityData.get(NEEDED_XP); }
    @Override public Component getDisplayName() { return this.getType().getDescription(); }

    // ── 몸 ──

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return isFlying() ? EntityDimensions.fixed(0.7F, 2.5F) : EntityDimensions.fixed(0.7F, 1.95F);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (FLYING.equals(key)) this.refreshDimensions();
    }

    /** 날개와 지팡이, 흩어지는 나방은 몸보다 훨씬 큽니다. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(isDeadOrDying() ? 4.0D : 1.8D);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level().isClientSide) return;
        this.animator.play(MothMove.DEATH.action);
        this.playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 1.2F, 0.7F);
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.level() instanceof ServerLevel server) {
            if (this.deathTime == SCATTER_TICK) {
                MothDust.burst(server, this.position().add(0.0D, 1.0D, 0.0D), 40, 0.5D);
                this.playSound(SoundEvents.PHANTOM_FLAP, 1.0F, 1.6F);
            }
            if (this.deathTime >= DEATH_TICKS) this.remove(RemovalReason.KILLED);
        }
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    // ── 저장 ──

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("TurretLevel", getTurretLevel());
        tag.putInt("TurretXP", getXp());
        tag.putInt("NeededXP", getNeededXp());
        tag.put("MothUpgrades", this.entityData.get(UPGRADES).copy());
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
        this.entityData.set(UPGRADES, tag.getCompound("MothUpgrades"));
        this.brain.load(tag);
        // 알로 거뒀다가 다시 놓으면 새 마녀이므로 옛 자리는 잊습니다.
        this.home = tag.hasUUID("HomeOwner") && tag.getUUID("HomeOwner").equals(this.getUUID()) ? NbtUtils.readBlockPos(tag.getCompound("Home")) : null;
        refreshAttributes();
        if (tag.contains("Health")) this.setHealth(Math.min(tag.getFloat("Health"), this.getMaxHealth()));
    }

    @Override protected UnitVoice voice() { return UnitVoice.MOTH; }
}
