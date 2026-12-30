package changmin.changmin_villager_turret.tide;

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
 * 영웅 너울. 무거운 닻을 휘두르고, 땅에서 솟은 촉수들이 곁의 적을 스스로 내리칩니다.
 * 무엇을 할지는 {@link TideBrain}이, 촉수는 {@link TideArms}가 정하고, 움직이는 길은 {@link TideLeap}이 셈합니다.
 */
public class TideAnchorEntity extends AbstractTurretEntity {

    private static final EntityDataAccessor<Integer> TURRET_LEVEL = SynchedEntityData.defineId(TideAnchorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> XP = SynchedEntityData.defineId(TideAnchorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NEEDED_XP = SynchedEntityData.defineId(TideAnchorEntity.class, EntityDataSerializers.INT);
    /** 제자리로 뛰어 돌아가는 중인지 */
    private static final EntityDataAccessor<Boolean> RUNNING = SynchedEntityData.defineId(TideAnchorEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> LEAP = SynchedEntityData.defineId(TideAnchorEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 서 있는 촉수들. 비어 있으면 없습니다 */
    private static final EntityDataAccessor<CompoundTag> ARMS = SynchedEntityData.defineId(TideAnchorEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 영혼을 낚는 적과 영혼의 자리. 비어 있으면 없습니다 */
    private static final EntityDataAccessor<CompoundTag> SOUL = SynchedEntityData.defineId(TideAnchorEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> UPGRADES = SynchedEntityData.defineId(TideAnchorEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private static final int DEATH_TICKS = 90;
    /** 쓰러진 뒤 몸이 물로 흩어지는 때(틱) */
    public static final int MELT_TICK = 62;
    /** 닻으로 휩쓸기, 내리찍기, 뛰어들어 내리치기, 땅 찍기 */
    static final byte EVENT_SWEEP = 71;
    static final byte EVENT_SLAM = 72;
    static final byte EVENT_LEAP_SLAM = 73;
    static final byte EVENT_THUMP = 74;
    /** 큰 촉수로 체력을 돌려받음 */
    static final byte EVENT_HEAL = 75;
    /** 해일을 부르려고 뛰어오름, 닻을 꽂음 */
    static final byte EVENT_RISE = 76;
    static final byte EVENT_WAVE = 77;
    /** 끌려 나온 영혼이 맞음 */
    static final byte EVENT_SOUL_HIT = 78;

    private final TideBrain brain = new TideBrain(this);
    @Nullable
    private BlockPos home;
    @Nullable
    private BlockPos rally;

    @Nullable
    private TideLeap leap;
    private int leapTick;
    private float leapYaw;
    /** 화면에서만 채웁니다. */
    public final TideShow show = new TideShow(this);

    public TideAnchorEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setMaxUpStep(1.1F);
        this.setPathfindingMalus(BlockPathTypes.WATER, -1.0F);
        this.setPathfindingMalus(BlockPathTypes.DANGER_FIRE, -1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 50.0D)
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
        this.entityData.define(ARMS, new CompoundTag());
        this.entityData.define(SOUL, new CompoundTag());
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
    public int upgrade(TideUpgrade upgrade) { return this.entityData.get(UPGRADES).getInt(upgrade.id); }
    public double range() { return TideConfig.RANGE.get(); }
    double anchorDamage() { return TideConfig.ANCHOR_DAMAGE.get() + upgrade(TideUpgrade.ANCHOR); }
    double armDamage() { return TideConfig.ARM_DAMAGE.get() + upgrade(TideUpgrade.ARM); }
    int armCount() { return TideConfig.ARM_COUNT.get() + upgrade(TideUpgrade.COUNT); }
    double callDamage() { return TideConfig.CALL_DAMAGE.get() * (1.0D + upgrade(TideUpgrade.CALL) * 0.2D); }
    double leapDamage() { return TideConfig.LEAP_DAMAGE.get() * (1.0D + upgrade(TideUpgrade.LEAP) * 0.2D); }
    double soulDamage() { return TideConfig.SOUL_DAMAGE.get() * (1.0D + upgrade(TideUpgrade.SOUL) * 0.2D); }
    double soulShare() { return TideConfig.SOUL_SHARE.get() + upgrade(TideUpgrade.SOUL) * 0.1D; }
    double waveDamage() { return TideConfig.WAVE_DAMAGE.get() * (1.0D + upgrade(TideUpgrade.WAVE) * 0.2D); }

    // ── 움직이는 길 ──

    /** 지금 움직이는 길. 없으면 null */
    @Nullable
    public TideLeap leap() { return this.leap; }

    public double leapTick(float partialTick) { return this.leapTick - 1 + partialTick; }

    void leap(TideLeap next) {
        this.getNavigation().stop();
        this.entityData.set(LEAP, next.save());
        follow(next, -1);
    }

    private void follow(TideLeap next, int tick) {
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

    void showArms(CompoundTag tag) { this.entityData.set(ARMS, tag); }
    void showSoul(CompoundTag tag) { this.entityData.set(SOUL, tag); }

    private void refreshAttributes() {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(50.0D + (getTurretLevel() - 1) * 7.0D + upgrade(TideUpgrade.HEALTH) * 7.0D);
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
        return TideMove.SET;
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
        if (!isRunning() && this.brain.isFree()) this.animator.playIfFree(TideMove.HURT.action);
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

        private final TideAnchorEntity hero;

        Body(TideAnchorEntity hero) {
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

    /** 쓰러진 뒤 물로 흩어진 정도(0~1) */
    public float melted(float partialTick) {
        return isDeadOrDying() ? Mth.clamp((this.deathTime + partialTick - MELT_TICK) / 7.0F, 0.0F, 1.0F) : 0.0F;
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
        return TurretTradeUtil.boundToken(TideItems.TOKEN_LOW.get(), this, 1,
                TurretTradeUtil.tr("item.changmin_villager_turret.tide_anchor_point_token_low"), TideUpgrade.TITLE_COLOR);
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) this.offers = TideUpgrade.offers(this);
        return this.offers;
    }

    @Override
    protected void onTradeCompleted(MerchantOffer offer) {
        offer.increaseUses();
        if (this.level().isClientSide) return;
        TideUpgrade upgrade = TideUpgrade.byId(TurretTradeUtil.upgradeType(offer.getResult()));
        if (upgrade == null || !upgrade.canBuy(this)) return;
        CompoundTag tag = this.entityData.get(UPGRADES).copy();
        tag.putInt(upgrade.id, tag.getInt(upgrade.id) + 1);
        this.entityData.set(UPGRADES, tag);
        refreshAttributes();
        if (upgrade == TideUpgrade.HEALTH) this.heal(7.0F);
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
            if (!tag.isEmpty() && Math.abs(this.level().getGameTime() - tag.getLong("t")) < 12L) follow(TideLeap.load(tag), -1);
        }
        if (ARMS.equals(key)) this.show.arms(this.entityData.get(ARMS));
        if (SOUL.equals(key)) this.show.soul(this.entityData.get(SOUL));
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event >= EVENT_SWEEP && event <= EVENT_SOUL_HIT) this.show.event(event);
        else super.handleEntityEvent(event);
    }

    /** 촉수와 해일은 몸에서 멀리 떨어져 있습니다. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(this.show.isBusy() ? 15.0D : isDeadOrDying() ? 4.0D : 2.4D);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        this.leap = null;
        if (this.level().isClientSide) return;
        setRunning(false);
        this.brain.stop();
        this.animator.play(TideMove.DEATH.action);
        this.playSound(SoundEvents.TRIDENT_RETURN, 1.4F, 0.5F);
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime == MELT_TICK) {
            this.playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.0F, 0.8F);
            if (this.level().isClientSide) this.show.melt();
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
        tag.put("TideUpgrades", this.entityData.get(UPGRADES).copy());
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
        this.entityData.set(UPGRADES, tag.getCompound("TideUpgrades"));
        this.brain.load(tag);
        // 알로 거뒀다가 다시 놓으면 새 영웅이므로 옛 자리는 잊습니다.
        this.home = tag.hasUUID("HomeOwner") && tag.getUUID("HomeOwner").equals(this.getUUID()) ? NbtUtils.readBlockPos(tag.getCompound("Home")) : null;
        refreshAttributes();
        if (tag.contains("Health")) this.setHealth(Math.min(tag.getFloat("Health"), this.getMaxHealth()));
    }

    @Override protected UnitVoice voice() { return UnitVoice.TIDE; }
}
