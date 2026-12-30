package changmin.changmin_villager_turret.crane;

import changmin.changmin_villager_turret.api.Ultimate;
import net.minecraft.tags.DamageTypeTags;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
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
 * 영웅 구름학. 가는 검으로 찔러 깃털을 꽂고, 깃털 셋이 모이면 터지며 구름 딛기가 바로 돌아옵니다. 보스에게서는 네 방향의 약점을 찾아냅니다.
 * 무엇을 할지는 {@link CraneBrain}이 정하고, 움직이는 길은 {@link CraneLeap}이 셈합니다.
 */
public class CloudCraneEntity extends AbstractTurretEntity {

    private static final EntityDataAccessor<Integer> TURRET_LEVEL = SynchedEntityData.defineId(CloudCraneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> XP = SynchedEntityData.defineId(CloudCraneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NEEDED_XP = SynchedEntityData.defineId(CloudCraneEntity.class, EntityDataSerializers.INT);
    /** 제자리로 뛰어 돌아가는 중인지 */
    private static final EntityDataAccessor<Boolean> RUNNING = SynchedEntityData.defineId(CloudCraneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> LEAP = SynchedEntityData.defineId(CloudCraneEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 깃털이 꽂힌 적(q: 번호와 개수)과 기절한 적(s: 번호) */
    private static final EntityDataAccessor<CompoundTag> FEATHERS = SynchedEntityData.defineId(CloudCraneEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 보스에게 드러난 네 약점. 비어 있으면 없습니다 */
    private static final EntityDataAccessor<CompoundTag> VITALS = SynchedEntityData.defineId(CloudCraneEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 회복하는 꽃이 핀 자리. 비어 있으면 없습니다 */
    private static final EntityDataAccessor<CompoundTag> BLOOM = SynchedEntityData.defineId(CloudCraneEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> UPGRADES = SynchedEntityData.defineId(CloudCraneEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private static final int DEATH_TICKS = 88;
    /** 쓰러진 뒤 몸이 깃털로 바뀌는 때(틱) */
    public static final int SCATTER_TICK = 54;
    /** 깃털 셋이 터져 구름 딛기가 돌아옴 */
    static final byte EVENT_RESET = 71;
    /** 검을 세워 막기 시작함, 막아 냄 */
    static final byte EVENT_GUARD = 72;
    static final byte EVENT_CLASH = 73;
    /** 찌르는 순간. 셋째 찌르기와 되찌르기는 깊게 */
    static final byte EVENT_THRUST = 74;
    static final byte EVENT_THRUST_UP = 75;
    static final byte EVENT_THRUST_DEEP = 76;

    private final CraneBrain brain = new CraneBrain(this);
    @Nullable
    private BlockPos home;
    @Nullable
    private BlockPos rally;

    @Nullable
    private CraneLeap leap;
    private int leapTick;
    private float leapYaw;
    /** 화면에서만 채웁니다. */
    public final CraneShow show = new CraneShow(this);

    public CloudCraneEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setMaxUpStep(1.1F);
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
        this.entityData.define(RUNNING, false);
        this.entityData.define(LEAP, new CompoundTag());
        this.entityData.define(FEATHERS, new CompoundTag());
        this.entityData.define(VITALS, new CompoundTag());
        this.entityData.define(BLOOM, new CompoundTag());
        this.entityData.define(UPGRADES, new CompoundTag());
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new CalmLookAtPlayerGoal(this, 8.0F));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false,
                target -> Foes.isEnemy(target) && target.distanceToSqr(post()) <= Mth.square(range() + 4.0D)));
    }

    // ── 상태 ──

    public boolean isRunning() { return this.entityData.get(RUNNING); }
    void setRunning(boolean running) { this.entityData.set(RUNNING, running); }
    public int upgrade(CraneUpgrade upgrade) { return this.entityData.get(UPGRADES).getInt(upgrade.id); }
    public double range() { return CraneConfig.RANGE.get(); }
    double thrustDamage() { return CraneConfig.THRUST_DAMAGE.get() + upgrade(CraneUpgrade.THRUST); }
    double featherDamage() { return CraneConfig.FEATHER_DAMAGE.get() + upgrade(CraneUpgrade.FEATHER) * 2.0D; }
    double dashDamage() { return CraneConfig.DASH_DAMAGE.get() * (1.0D + upgrade(CraneUpgrade.DASH) * 0.2D); }
    double riposteDamage() { return CraneConfig.RIPOSTE_DAMAGE.get() * (1.0D + upgrade(CraneUpgrade.RIPOSTE) * 0.25D); }
    double fallDamage() { return CraneConfig.FALL_DAMAGE.get() * (1.0D + upgrade(CraneUpgrade.FALL) * 0.2D); }
    int evadeTicks() { return Math.max(60, CraneConfig.EVADE_COOLDOWN.get() * 20 - upgrade(CraneUpgrade.EVADE) * 20); }
    double vitalDamage() { return CraneConfig.VITAL_DAMAGE.get() * (1.0D + upgrade(CraneUpgrade.VITAL) * 0.2D); }
    double bloomHeal() { return CraneConfig.BLOOM_HEAL.get() + upgrade(CraneUpgrade.VITAL) * 0.05D; }

    // ── 움직이는 길 ──

    /** 지금 움직이는 길. 없으면 null */
    @Nullable
    public CraneLeap leap() { return this.leap; }

    public double leapTick(float partialTick) { return this.leapTick - 1 + partialTick; }

    void leap(CraneLeap next) {
        this.getNavigation().stop();
        this.entityData.set(LEAP, next.save());
        follow(next, -1);
    }

    private void follow(CraneLeap next, int tick) {
        this.leap = next;
        this.leapTick = tick;
        this.leapYaw = this.yBodyRot;
        if (this.level().isClientSide) this.show.leaping(next);
    }

    private void tickLeap() {
        if (this.leap == null) return;
        this.leapTick++;
        Vec3 at = this.leap.at(this.leapTick);
        this.setPos(at);
        this.setDeltaMovement(Vec3.ZERO);
        this.fallDistance = 0.0F;
        float yaw = this.leap.yawAt(this.leapTick, this.leapYaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        this.setYRot(yaw);
        if (this.leapTick >= Math.ceil(this.leap.end()) + 1) this.leap = null;
    }

    /** 길을 따라 움직이는 동안은 스스로 셈한 자리를 믿고, 서버가 보낸 자리는 쓰지 않습니다. */
    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        if (this.leap == null) super.lerpTo(x, y, z, yaw, pitch, steps, teleport);
        else this.lerpSteps = 0;
    }

    // ── 화면에 알리는 것 ──

    void showFeathers(CompoundTag tag) { if (!tag.equals(this.entityData.get(FEATHERS))) this.entityData.set(FEATHERS, tag); }
    void showVitals(CompoundTag tag) { this.entityData.set(VITALS, tag); }
    void showBloom(CompoundTag tag) { this.entityData.set(BLOOM, tag); }

    /** 구름을 밟고 오른 동안과 보스 둘레를 도는 동안은 맞지 않습니다. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !this.level().isClientSide && this.brain.isUntouchable();
    }

    /** 구름 위에 있는 동안 화살은 발밑으로 지나갑니다. */
    @Override
    public boolean isPickable() {
        return super.isPickable() && (this.level().isClientSide || !this.brain.isUntouchable());
    }

    /** 막거나 피할 수 있는 공격이면 맞지 않고 그 기술로 받습니다. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!this.level().isClientSide && this.isAlive() && !this.isInvulnerableTo(source) && this.brain.turnAside(source)) return false;
        return super.hurt(source, amount);
    }

    private void refreshAttributes() {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40.0D + (getTurretLevel() - 1) * 6.0D + upgrade(CraneUpgrade.HEALTH) * 6.0D);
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
        return CraneMove.SET;
    }

    @Override
    public String baseAnimation() {
        return isDeadOrDying() ? "death" : isRunning() ? "walk" : "idle";
    }

    /** 쓰러지는 동작을 한 번짜리 동작으로 직접 틉니다. */
    @Override
    public boolean hasDeathAnimation() {
        return false;
    }

    @Override
    protected void onDamaged() {
        if (!isRunning() && this.brain.isFree()) this.animator.playIfFree(CraneMove.HURT.action);
    }

    @Override
    protected boolean isFighting() {
        return super.isFighting() && !isRunning();
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new Body(this);
    }

    /** 뛰어갈 때는 가는 쪽으로, 서 있을 때는 다른 터렛처럼 */
    private static final class Body extends TurretBodyControl {

        private final CloudCraneEntity hero;

        Body(CloudCraneEntity hero) {
            super(hero);
            this.hero = hero;
        }

        @Override
        public void clientTick() {
            double dx = this.hero.getX() - this.hero.xo;
            double dz = this.hero.getZ() - this.hero.zo;
            if (this.hero.isDeadOrDying() || !this.hero.isRunning() || dx * dx + dz * dz < 6.0E-4D) {
                super.clientTick();
                return;
            }
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            this.hero.yBodyRot = Mth.approachDegrees(this.hero.yBodyRot, yaw, 25.0F);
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
        tickLeap();
        if (this.level().isClientSide) this.show.tick();
    }

    /** 쓰러진 뒤 깃털로 바뀐 정도(0~1) */
    public float scattered(float partialTick) {
        return isDeadOrDying() ? Mth.clamp((this.deathTime + partialTick - SCATTER_TICK) / 6.0F, 0.0F, 1.0F) : 0.0F;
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
        return TurretTradeUtil.boundToken(CraneItems.TOKEN_LOW.get(), this, 1,
                TurretTradeUtil.tr("item.changmin_villager_turret.cloud_crane_point_token_low"), CraneUpgrade.TITLE_COLOR);
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) this.offers = CraneUpgrade.offers(this);
        return this.offers;
    }

    @Override
    protected void onTradeCompleted(MerchantOffer offer) {
        offer.increaseUses();
        if (this.level().isClientSide) return;
        CraneUpgrade upgrade = CraneUpgrade.byId(TurretTradeUtil.upgradeType(offer.getResult()));
        if (upgrade == null || !upgrade.canBuy(this)) return;
        CompoundTag tag = this.entityData.get(UPGRADES).copy();
        tag.putInt(upgrade.id, tag.getInt(upgrade.id) + 1);
        this.entityData.set(UPGRADES, tag);
        refreshAttributes();
        if (upgrade == CraneUpgrade.HEALTH) this.heal(6.0F);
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
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!this.level().isClientSide) return;
        if (LEAP.equals(key)) {
            CompoundTag tag = this.entityData.get(LEAP);
            // 멀리서 다가온 사람에게 이미 지난 돌진을 다시 보이지 않습니다
            if (!tag.isEmpty() && Math.abs(this.level().getGameTime() - tag.getLong("t")) < 12L) follow(CraneLeap.load(tag), -1);
        }
        if (FEATHERS.equals(key)) this.show.feathers(this.entityData.get(FEATHERS));
        if (VITALS.equals(key)) this.show.vitals(this.entityData.get(VITALS));
        if (BLOOM.equals(key)) this.show.bloom(this.entityData.get(BLOOM));
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event >= EVENT_RESET && event <= EVENT_THRUST_DEEP) this.show.event(event);
        else super.handleEntityEvent(event);
    }

    /** 약점과 꽃, 깃털 왕관은 몸에서 멀리 떨어져 있습니다. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(this.show.isBusy() ? 14.0D : isDeadOrDying() ? 4.0D : 1.8D);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        this.leap = null;
        if (this.level().isClientSide) return;
        setRunning(false);
        this.brain.stop();
        this.animator.play(CraneMove.DEATH.action);
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 0.6F);
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime == SCATTER_TICK) {
            this.playSound(SoundEvents.PHANTOM_FLAP, 1.0F, 1.3F);
            if (this.level().isClientSide) CraneFeather.scatter(this.level(), this.position().add(0.0D, 0.6D, 0.0D), 40, 0.25D);
        }
        if (this.deathTime >= DEATH_TICKS && !this.level().isClientSide) this.remove(RemovalReason.KILLED);
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    // ── 저장 ──

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("TurretLevel", getTurretLevel());
        tag.putInt("TurretXP", getXp());
        tag.putInt("NeededXP", getNeededXp());
        tag.put("CraneUpgrades", this.entityData.get(UPGRADES).copy());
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
        this.entityData.set(UPGRADES, tag.getCompound("CraneUpgrades"));
        this.brain.load(tag);
        // 알로 거뒀다가 다시 놓으면 새 영웅이므로 옛 자리는 잊습니다.
        this.home = tag.hasUUID("HomeOwner") && tag.getUUID("HomeOwner").equals(this.getUUID()) ? NbtUtils.readBlockPos(tag.getCompound("Home")) : null;
        refreshAttributes();
        if (tag.contains("Health")) this.setHealth(Math.min(tag.getFloat("Health"), this.getMaxHealth()));
    }

    @Override protected UnitVoice voice() { return UnitVoice.CRANE; }
}
