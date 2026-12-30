package changmin.changmin_villager_turret.rock;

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
 * 영웅 바우. 돌을 던지고, 돌탑을 세워 두고 적을 그쪽으로 튕겨 내 터뜨립니다. 싸우지 않을 때는 돌 물결을 타고 다닙니다.
 * 무엇을 할지는 {@link RockBrain}이 정하고, 돌로 된 스킬은 저마다 {@link RockProp}입니다.
 */
public class RockKidEntity extends AbstractTurretEntity {

    private static final EntityDataAccessor<Integer> TURRET_LEVEL = SynchedEntityData.defineId(RockKidEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> XP = SynchedEntityData.defineId(RockKidEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NEEDED_XP = SynchedEntityData.defineId(RockKidEntity.class, EntityDataSerializers.INT);
    /** 제자리로 뛰어 돌아가는 중인지 */
    private static final EntityDataAccessor<Boolean> RUNNING = SynchedEntityData.defineId(RockKidEntity.class, EntityDataSerializers.BOOLEAN);
    /** 돌 물결을 타고 있는지 */
    private static final EntityDataAccessor<Boolean> SURFING = SynchedEntityData.defineId(RockKidEntity.class, EntityDataSerializers.BOOLEAN);
    /** 산봉우리에 올라선 자리(x, y, z)와 솟기 시작한 때(t), 버티는 틱(n). 비어 있으면 땅에 있습니다 */
    private static final EntityDataAccessor<CompoundTag> PERCH = SynchedEntityData.defineId(RockKidEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> UPGRADES = SynchedEntityData.defineId(RockKidEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private static final int DEATH_TICKS = 82;
    /** 쓰러진 뒤 몸이 돌로 흩어지는 때(틱). 쓰러지는 동작이 끝나기 전이어야 합니다 */
    public static final int SCATTER_TICK = 48;
    /** 주먹이 땅에 닿음, 돌을 던짐 */
    static final byte EVENT_FIST = 71;
    static final byte EVENT_THROW = 72;
    /** 올라선 봉우리의 높이와, 그 봉우리가 땅속에서 올라오는 길이(블록) */
    private static final double PEAK_TOP = 37.2D / 16.0D * RockRidgeEntity.SCALE;
    private static final double PEAK_TRAVEL = 44.0D / 16.0D * RockRidgeEntity.SCALE;

    private final RockBrain brain = new RockBrain(this);
    @Nullable
    private BlockPos home;
    @Nullable
    private BlockPos rally;

    /** 화면에서만 채웁니다. */
    public final RockShow show = new RockShow(this);
    private float surfRise;
    private float surfRiseBefore;

    public RockKidEntity(EntityType<? extends PathfinderMob> type, Level level) {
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
        this.entityData.define(SURFING, false);
        this.entityData.define(PERCH, new CompoundTag());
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
    public int upgrade(RockUpgrade upgrade) { return this.entityData.get(UPGRADES).getInt(upgrade.id); }
    public double range() { return RockConfig.RANGE.get(); }
    double stoneDamage() { return RockConfig.STONE_DAMAGE.get() + upgrade(RockUpgrade.STONE); }
    double slamDamage() { return RockConfig.SLAM_DAMAGE.get() * (1.0D + upgrade(RockUpgrade.SLAM) * 0.2D); }
    double cairnDamage() { return RockConfig.CAIRN_DAMAGE.get() * (1.0D + upgrade(RockUpgrade.CAIRN) * 0.2D); }
    double boulderDamage() { return RockConfig.BOULDER_DAMAGE.get() * (1.0D + upgrade(RockUpgrade.BOULDER) * 0.2D); }
    double ridgeDamage() { return RockConfig.RIDGE_DAMAGE.get() * (1.0D + upgrade(RockUpgrade.RIDGE) * 0.25D); }
    int ridgeTicks() { return RockConfig.RIDGE_SECONDS.get() * 20 + upgrade(RockUpgrade.RIDGE) * 10; }
    /** 기술의 쉬는 시간(틱). 빠른 손 업그레이드마다 5%씩 줄어듭니다. */
    int cooldown(int seconds) { return (int) Math.round(seconds * 20.0D * (1.0D - upgrade(RockUpgrade.QUICK) * 0.05D)); }

    // ── 돌 물결 ──

    public boolean isSurfing() { return this.entityData.get(SURFING); }
    void setSurfing(boolean surfing) { this.entityData.set(SURFING, surfing); }

    /** 화면: 돌 물결이 솟은 정도(0~1) */
    public float surfRise(float partialTick) { return Mth.lerp(partialTick, this.surfRiseBefore, this.surfRise); }

    // ── 산봉우리 ──

    public boolean isPerched() { return !this.entityData.get(PERCH).isEmpty(); }

    void perch(Vec3 base, int stand) {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("x", base.x);
        tag.putDouble("y", base.y);
        tag.putDouble("z", base.z);
        tag.putLong("t", this.level().getGameTime());
        tag.putInt("n", stand);
        this.entityData.set(PERCH, tag);
    }

    /** 봉우리가 바로 가라앉기 시작합니다. */
    void stepDown() {
        CompoundTag tag = this.entityData.get(PERCH);
        int age = (int) (this.level().getGameTime() - tag.getLong("t"));
        if (tag.isEmpty() || age >= tag.getInt("n")) return;
        tag = tag.copy();
        tag.putInt("n", age);
        this.entityData.set(PERCH, tag);
    }

    /** 봉우리 꼭대기의 높이는 흐른 때로만 셈하므로 서버와 화면이 늘 같습니다. */
    private void tickPerch() {
        CompoundTag tag = this.entityData.get(PERCH);
        if (tag.isEmpty()) return;
        double t = (this.level().getGameTime() - tag.getLong("t")) / 20.0D, sink = t - tag.getInt("n") / 20.0D;
        double up = sink < 0.0D ? ease(t / 0.55D) : ease(tag.getInt("n") / 11.0D) * (1.0D - ease((sink - 0.2D) / 0.5D));
        this.setPos(tag.getDouble("x"), tag.getDouble("y") + Math.max(0.0D, PEAK_TOP - PEAK_TRAVEL * (1.0D - up)), tag.getDouble("z"));
        this.setDeltaMovement(Vec3.ZERO);
        this.fallDistance = 0.0F;
        if (!this.level().isClientSide && sink > 0.7D) this.entityData.set(PERCH, new CompoundTag());
    }

    private static double ease(double k) {
        k = Mth.clamp(k, 0.0D, 1.0D);
        return k * k * (3.0D - 2.0D * k);
    }

    /** 봉우리에 있는 동안은 스스로 셈한 자리를 믿고, 서버가 보낸 자리는 쓰지 않습니다. */
    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        if (!isPerched()) super.lerpTo(x, y, z, yaw, pitch, steps, teleport);
        else this.lerpSteps = 0;
    }

    private void refreshAttributes() {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40.0D + (getTurretLevel() - 1) * 6.0D + upgrade(RockUpgrade.HEALTH) * 6.0D);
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
        return RockMove.SET;
    }

    @Override
    public String baseAnimation() {
        return isDeadOrDying() ? "death" : isSurfing() ? "surf" : isRunning() ? "walk" : "idle";
    }

    /** 쓰러지는 동작을 한 번짜리 동작으로 직접 틉니다. */
    @Override
    public boolean hasDeathAnimation() {
        return false;
    }

    @Override
    protected void onDamaged() {
        if (!isRunning() && this.brain.isFree()) this.animator.playIfFree(RockMove.HURT.action);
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

        private final RockKidEntity hero;

        Body(RockKidEntity hero) {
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
        tickPerch();
        if (!this.level().isClientSide) return;
        this.show.tick();
        this.surfRiseBefore = this.surfRise;
        this.surfRise = Mth.approach(this.surfRise, isSurfing() && isAlive() ? 1.0F : 0.0F, 0.2F);
        if (isSurfing()) spray();
    }

    /** 화면: 물결 머리에서 튀는 돌과 뒤에 남는 먼지 */
    private void spray() {
        Vec3 way = new Vec3(this.getX() - this.xo, 0.0D, this.getZ() - this.zo);
        if (way.lengthSqr() < 0.01D) return;
        way = way.normalize();
        Vec3 side = new Vec3(-way.z, 0.0D, way.x), here = this.position();
        this.show.chips(here.add(way.scale(0.7D)).add(side.scale(this.show.next(-0.7D, 0.7D))).add(0.0D, 0.2D, 0.0D), 2, 1.0D, 2.5D, 0.16D, 0.7D);
        this.show.dust(here.subtract(way.scale(this.show.next(0.3D, 2.0D))).add(side.scale(this.show.next(-0.7D, 0.7D))), 2, 0.6D, 0.28D, 0.8D);
    }

    /** 쓰러진 뒤 돌로 흩어진 정도(0~1) */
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
        return TurretTradeUtil.boundToken(RockItems.TOKEN_LOW.get(), this, 1,
                TurretTradeUtil.tr("item.changmin_villager_turret.rock_kid_point_token_low"), RockUpgrade.TITLE_COLOR);
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) this.offers = RockUpgrade.offers(this);
        return this.offers;
    }

    @Override
    protected void onTradeCompleted(MerchantOffer offer) {
        offer.increaseUses();
        if (this.level().isClientSide) return;
        RockUpgrade upgrade = RockUpgrade.byId(TurretTradeUtil.upgradeType(offer.getResult()));
        if (upgrade == null || !upgrade.canBuy(this)) return;
        CompoundTag tag = this.entityData.get(UPGRADES).copy();
        tag.putInt(upgrade.id, tag.getInt(upgrade.id) + 1);
        this.entityData.set(UPGRADES, tag);
        refreshAttributes();
        if (upgrade == RockUpgrade.HEALTH) this.heal(6.0F);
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
    public void handleEntityEvent(byte event) {
        Vec3 way = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        if (event == EVENT_FIST) {
            Vec3 at = this.position().add(way.scale(0.75D)).add(0.0D, 0.06D, 0.0D);
            this.show.chips(at, 14, 1.9D, 2.5D, 0.16D, 0.8D);
            this.show.dust(at, 16, 2.2D, 0.28D, 0.8D);
            this.show.sparks(at, 14, 2.1D, 0.1D, 0.5D);
        } else if (event == EVENT_THROW) this.show.dust(this.position().add(way.scale(0.9D)).add(0.0D, 1.3D, 0.0D), 3, 0.6D, 0.12D, 0.35D);
        else super.handleEntityEvent(event);
    }

    /** 돌 물결과 튀는 돌은 몸보다 넓습니다. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(3.5D);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level().isClientSide) return;
        setRunning(false);
        setSurfing(false);
        this.brain.stop();
        this.animator.play(RockMove.DEATH.action);
        this.playSound(SoundEvents.BASALT_BREAK, 1.6F, 0.6F);
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime == SCATTER_TICK) {
            this.playSound(SoundEvents.STONE_BREAK, 1.6F, 0.7F);
            if (this.level().isClientSide) {
                Vec3 at = this.position().add(0.0D, 0.5D, 0.0D);
                this.show.chips(at, 34, 1.8D, 2.6D, 0.17D, 1.2D);
                this.show.dust(this.position(), 16, 1.4D, 0.3D, 0.9D);
                this.show.sparks(at, 22, 2.2D, 0.1D, 0.8D);
            }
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
        tag.put("RockUpgrades", this.entityData.get(UPGRADES).copy());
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
        this.entityData.set(UPGRADES, tag.getCompound("RockUpgrades"));
        this.brain.load(tag);
        // 알로 거뒀다가 다시 놓으면 새 영웅이므로 옛 자리는 잊습니다.
        this.home = tag.hasUUID("HomeOwner") && tag.getUUID("HomeOwner").equals(this.getUUID()) ? NbtUtils.readBlockPos(tag.getCompound("Home")) : null;
        refreshAttributes();
        if (tag.contains("Health")) this.setHealth(Math.min(tag.getFloat("Health"), this.getMaxHealth()));
    }

    @Override protected UnitVoice voice() { return UnitVoice.ROCK; }
}
