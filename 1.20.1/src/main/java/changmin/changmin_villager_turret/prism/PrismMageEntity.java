package changmin.changmin_villager_turret.prism;

import changmin.changmin_villager_turret.api.Ultimate;
import net.minecraft.tags.DamageTypeTags;
import changmin.changmin_villager_turret.api.UnitVoice;
import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.banners.BannerEffects;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.animation.CalmLookAtPlayerGoal;
import changmin.changmin_villager_turret.feature.animation.TurretBodyControl;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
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
import java.util.List;

/**
 * 영웅 프리즘 마법사. 눈에서 빛줄기를 쏘고, 색 조각 여섯 개가 다 켜지면 여섯 갈래로 쏩니다. 자랄수록 빛 나누기, 떠다니는 프리즘, 눈부신 섬광과
 * 차례로 바뀌는 궁극기 셋을 배웁니다. 무엇을 할지는 {@link PrismBrain}이 정하고, 빛은 client 패키지가 그립니다.
 */
public class PrismMageEntity extends AbstractTurretEntity {

    private static final EntityDataAccessor<Integer> TURRET_LEVEL = SynchedEntityData.defineId(PrismMageEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> XP = SynchedEntityData.defineId(PrismMageEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NEEDED_XP = SynchedEntityData.defineId(PrismMageEntity.class, EntityDataSerializers.INT);
    /** 옷자락을 끌며 날아가는 중인지 */
    private static final EntityDataAccessor<Boolean> RUNNING = SynchedEntityData.defineId(PrismMageEntity.class, EntityDataSerializers.BOOLEAN);
    /** 켜진 색 조각의 수(0~6) */
    private static final EntityDataAccessor<Integer> LIGHTS = SynchedEntityData.defineId(PrismMageEntity.class, EntityDataSerializers.INT);
    /** 지금 쓰는 스킬 */
    private static final EntityDataAccessor<CompoundTag> SPELL = SynchedEntityData.defineId(PrismMageEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 떠 있는 프리즘 셋(at). 비어 있으면 없습니다 */
    private static final EntityDataAccessor<CompoundTag> PRISMS = SynchedEntityData.defineId(PrismMageEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 불타는 적(b), 얼어붙은 적(f), 눈이 부신 적(d)의 번호 */
    private static final EntityDataAccessor<CompoundTag> MARKS = SynchedEntityData.defineId(PrismMageEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> UPGRADES = SynchedEntityData.defineId(PrismMageEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private static final int DEATH_TICKS = 90;
    /** 쓰러진 뒤 몸이 유리 조각으로 부서지는 때(틱) */
    public static final int SHATTER_TICK = 64;

    private final PrismBrain brain = new PrismBrain(this);
    @Nullable
    private BlockPos home;
    @Nullable
    private BlockPos rally;

    /** 화면 쪽: 지금 스킬과 그 스킬을 시작한 tickCount */
    @Nullable
    private PrismSpell spell;
    private int spellStart;

    public PrismMageEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setMaxUpStep(1.1F);
        this.setPathfindingMalus(BlockPathTypes.WATER, -1.0F);
        this.setPathfindingMalus(BlockPathTypes.DANGER_FIRE, -1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 34.0D)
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
        this.entityData.define(LIGHTS, 0);
        this.entityData.define(SPELL, new CompoundTag());
        this.entityData.define(PRISMS, new CompoundTag());
        this.entityData.define(MARKS, new CompoundTag());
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
    public int upgrade(PrismUpgrade upgrade) { return this.entityData.get(UPGRADES).getInt(upgrade.id); }
    public double range() { return PrismConfig.RANGE.get(); }
    double beamDamage() { return PrismConfig.BEAM_DAMAGE.get() + upgrade(PrismUpgrade.BEAM) * 1.5D; }
    double raysDamage() { return PrismConfig.RAYS_DAMAGE.get() + upgrade(PrismUpgrade.RAYS) * 3.0D; }
    double splitPower() { return 1.0D + upgrade(PrismUpgrade.SPLIT) * 0.2D; }
    double prismsSeconds() { return PrismConfig.PRISMS_SECONDS.get() + upgrade(PrismUpgrade.PRISMS) * 2.0D; }
    double dazeSeconds() { return PrismConfig.DAZE_SECONDS.get() + upgrade(PrismUpgrade.FLASH) * 0.5D; }
    double ultimatePower() { return 1.0D + upgrade(PrismUpgrade.ULTIMATE) * 0.2D; }

    // ── 화면에 알리는 것 ──

    /** 켜진 색 조각의 수 */
    public int lights() { return this.entityData.get(LIGHTS); }
    void setLights(int count) { this.entityData.set(LIGHTS, count); }
    void showSpell(PrismSpell spell) { this.entityData.set(SPELL, spell.save()); }
    void showPrisms(CompoundTag tag) { this.entityData.set(PRISMS, tag); }
    void showMarks(CompoundTag tag) { if (!tag.equals(this.entityData.get(MARKS))) this.entityData.set(MARKS, tag); }

    /** 지금 쓰는(또는 마지막으로 쓴) 스킬 */
    @Nullable
    public PrismSpell spell() { return this.spell; }

    /** 스킬을 시작하고 흐른 시간(초). 몸의 동작과 맞춰져 있습니다. */
    public double spellTime(float partialTick) {
        return (this.tickCount + partialTick - this.spellStart - UnitAnimator.TRANSITION_TICKS) / 20.0D;
    }

    /** 떠 있는 프리즘 셋의 자리. 없으면 빈 목록 */
    public List<Vec3> prisms() { return PrismSpell.unpack(this.entityData.get(PRISMS).getList("at", Tag.TAG_DOUBLE)); }

    public int[] burning() { return this.entityData.get(MARKS).getIntArray("b"); }
    public int[] frozen() { return this.entityData.get(MARKS).getIntArray("f"); }
    public int[] dazed() { return this.entityData.get(MARKS).getIntArray("d"); }

    /** 분신으로 갈라져 몸이 없는 동안인지 */
    public boolean isAway(float partialTick) {
        double t = spellTime(partialTick);
        return this.spell != null && this.spell.kind() == PrismSpell.Kind.CLONE && isAlive() && t > PrismSpell.CLONE_LEAVE && t < PrismSpell.CLONE_JOIN - 0.06D;
    }

    /** 분신이 싸우는 동안은 맞지 않습니다. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !this.level().isClientSide && this.brain.isAway();
    }

    @Override
    public boolean isPickable() {
        return super.isPickable() && (this.level().isClientSide ? !isAway(1.0F) : !this.brain.isAway());
    }

    private void refreshAttributes() {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(34.0D + (getTurretLevel() - 1) * 5.0D + upgrade(PrismUpgrade.HEALTH) * 6.0D);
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
        return PrismMove.SET;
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
        if (!isRunning() && this.brain.isFree()) this.animator.playIfFree(PrismMove.HURT.action);
    }

    @Override
    protected boolean isFighting() {
        return super.isFighting() && !isRunning();
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new Body(this);
    }

    /** 날아갈 때는 가는 쪽으로, 서 있을 때는 다른 터렛처럼 */
    private static final class Body extends TurretBodyControl {

        private final PrismMageEntity hero;

        Body(PrismMageEntity hero) {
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
            this.hero.yBodyRot = Mth.approachDegrees(this.hero.yBodyRot, yaw, 14.0F);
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
        return TurretTradeUtil.boundToken(PrismItems.TOKEN_LOW.get(), this, 1,
                TurretTradeUtil.tr("item.changmin_villager_turret.prism_mage_point_token_low"), PrismUpgrade.TITLE_COLOR);
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) this.offers = PrismUpgrade.offers(this);
        return this.offers;
    }

    @Override
    protected void onTradeCompleted(MerchantOffer offer) {
        offer.increaseUses();
        if (this.level().isClientSide) return;
        PrismUpgrade upgrade = PrismUpgrade.byId(TurretTradeUtil.upgradeType(offer.getResult()));
        if (upgrade == null || !upgrade.canBuy(this)) return;
        CompoundTag tag = this.entityData.get(UPGRADES).copy();
        tag.putInt(upgrade.id, tag.getInt(upgrade.id) + 1);
        this.entityData.set(UPGRADES, tag);
        refreshAttributes();
        if (upgrade == PrismUpgrade.HEALTH) this.heal(6.0F);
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
        if (!SPELL.equals(key)) return;
        CompoundTag tag = this.entityData.get(SPELL);
        if (tag.isEmpty()) return;
        PrismSpell next = PrismSpell.load(tag);
        if (this.spell == null || this.spell.time() != next.time()) {
            // 화면의 시각은 서버보다 조금 늦거나 빠를 수 있습니다. 멀리서 다가온 사람에게는 흐른 만큼 지난 뒤부터 보입니다
            int age = (int) Math.max(0L, this.level().getGameTime() - next.time());
            this.spellStart = this.tickCount - (age < 6 ? 0 : age);
        }
        this.spell = next;
    }

    /** 빛은 몸에서 멀리까지 뻗습니다. */
    @Override
    public AABB getBoundingBoxForCulling() {
        boolean busy = this.spell != null && spellTime(0.0F) < 8.0D || !this.entityData.get(PRISMS).isEmpty() || !this.entityData.get(MARKS).isEmpty();
        return this.getBoundingBox().inflate(busy ? range() + 6.0D : isDeadOrDying() ? 5.0D : 1.5D);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) { return 1.8F; }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level().isClientSide) return;
        setRunning(false);
        this.brain.stop();
        this.animator.play(PrismMove.DEATH.action);
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 0.6F);
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime == SHATTER_TICK) this.playSound(SoundEvents.GLASS_BREAK, 1.2F, 0.8F);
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
        tag.put("PrismUpgrades", this.entityData.get(UPGRADES).copy());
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
        this.entityData.set(UPGRADES, tag.getCompound("PrismUpgrades"));
        this.brain.load(tag);
        // 알로 거뒀다가 다시 놓으면 새 영웅이므로 옛 자리는 잊습니다.
        this.home = tag.hasUUID("HomeOwner") && tag.getUUID("HomeOwner").equals(this.getUUID()) ? NbtUtils.readBlockPos(tag.getCompound("Home")) : null;
        refreshAttributes();
        if (tag.contains("Health")) this.setHealth(Math.min(tag.getFloat("Health"), this.getMaxHealth()));
    }

    @Override protected UnitVoice voice() { return UnitVoice.PRISM; }
}
