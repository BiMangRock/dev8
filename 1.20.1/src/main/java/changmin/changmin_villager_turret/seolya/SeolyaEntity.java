package changmin.changmin_villager_turret.seolya;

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
 * 영웅 설야. 다리 없이 얼음 위를 스르륵 미끄러지는 얼음 마녀입니다. 지나간 자리에는 얼음이 솟아 잠시 남습니다.
 * 무엇을 할지는 {@link SeolyaBrain}이 정하고, 화면에 보이는 효과는 {@link SeolyaShow}가 맡습니다.
 */
public class SeolyaEntity extends AbstractTurretEntity {

    private static final EntityDataAccessor<Integer> TURRET_LEVEL = SynchedEntityData.defineId(SeolyaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> XP = SynchedEntityData.defineId(SeolyaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NEEDED_XP = SynchedEntityData.defineId(SeolyaEntity.class, EntityDataSerializers.INT);
    /** 제자리로 미끄러져 움직이는 중인지 */
    private static final EntityDataAccessor<Boolean> RUNNING = SynchedEntityData.defineId(SeolyaEntity.class, EntityDataSerializers.BOOLEAN);
    /** 지금 쓰는 기술: 번호, 보는 쪽, 시작한 때 */
    private static final EntityDataAccessor<CompoundTag> SKILL = SynchedEntityData.defineId(SeolyaEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 방금 던진 고드름: 맞을 적, 날아가는 틱, 튄 조각에 맞을 적들 */
    private static final EntityDataAccessor<CompoundTag> THROW = SynchedEntityData.defineId(SeolyaEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 땅에서 솟은 손: 붙잡을 적들과 솟는 때 */
    private static final EntityDataAccessor<CompoundTag> HANDS = SynchedEntityData.defineId(SeolyaEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 첫눈이 내리는 자리와 반지름, 시작한 때, 녹는 때 */
    private static final EntityDataAccessor<CompoundTag> SNOW = SynchedEntityData.defineId(SeolyaEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 작은 동백으로 감쌀 터렛들과 꽃이 핀 때 */
    private static final EntityDataAccessor<CompoundTag> MEND = SynchedEntityData.defineId(SeolyaEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 겨울이 덮인 자리와 반지름, 시작한 때, 끝나는 때 */
    private static final EntityDataAccessor<CompoundTag> WINTER = SynchedEntityData.defineId(SeolyaEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 눈 위에 있는 적들과 눈에 닿은 때 */
    private static final EntityDataAccessor<CompoundTag> COLD = SynchedEntityData.defineId(SeolyaEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 얼어붙은 적들과 언 때 */
    private static final EntityDataAccessor<CompoundTag> ICED = SynchedEntityData.defineId(SeolyaEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** 빙판에서 넘어진 적들과 넘어진 때 */
    private static final EntityDataAccessor<CompoundTag> FALLEN = SynchedEntityData.defineId(SeolyaEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> UPGRADES = SynchedEntityData.defineId(SeolyaEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private static final int DEATH_TICKS = 86;
    /** 쓰러진 뒤 언 몸이 부서지는 때(틱) */
    public static final int SHATTER_TICK = 68;

    /** 서리가 퍼져 나감 */
    static final byte EVENT_FROST = 71;

    private final SeolyaBrain brain = new SeolyaBrain(this);
    @Nullable
    private BlockPos home;
    @Nullable
    private BlockPos rally;

    /** 화면에서만 채웁니다. */
    public final SeolyaShow show = new SeolyaShow(this);

    public SeolyaEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setMaxUpStep(1.1F);
        this.setPathfindingMalus(BlockPathTypes.WATER, -1.0F);
        this.setPathfindingMalus(BlockPathTypes.DANGER_FIRE, -1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 38.0D)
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
        this.entityData.define(SKILL, new CompoundTag());
        this.entityData.define(THROW, new CompoundTag());
        this.entityData.define(HANDS, new CompoundTag());
        this.entityData.define(SNOW, new CompoundTag());
        this.entityData.define(MEND, new CompoundTag());
        this.entityData.define(WINTER, new CompoundTag());
        this.entityData.define(COLD, new CompoundTag());
        this.entityData.define(ICED, new CompoundTag());
        this.entityData.define(FALLEN, new CompoundTag());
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
    public int upgrade(SeolyaUpgrade upgrade) { return this.entityData.get(UPGRADES).getInt(upgrade.id); }
    public double range() { return SeolyaConfig.RANGE.get(); }
    double icicleDamage() { return SeolyaConfig.ICICLE_DAMAGE.get() + upgrade(SeolyaUpgrade.ICICLE); }
    double frostDamage() { return SeolyaConfig.FROST_DAMAGE.get() + upgrade(SeolyaUpgrade.FROST) * 2.0D; }
    double handDamage() { return SeolyaConfig.HAND_DAMAGE.get() * (1.0D + upgrade(SeolyaUpgrade.HAND) * 0.2D); }
    double snowDamage() { return SeolyaConfig.SNOW_DAMAGE.get() * (1.0D + upgrade(SeolyaUpgrade.SNOW) * 0.2D); }
    int iceTicks() { return SeolyaConfig.SNOW_ICE.get() * 20 + Math.min(20, upgrade(SeolyaUpgrade.SNOW)) * 10; }
    double budHeal() { return SeolyaConfig.BUD_HEAL.get() + upgrade(SeolyaUpgrade.BUD) * 0.03D; }
    double budMend() { return SeolyaConfig.BUD_MEND.get() + upgrade(SeolyaUpgrade.BUD) * 0.03D; }
    double chill() { return SeolyaConfig.WINTER_CHILL.get() * (1.0D + upgrade(SeolyaUpgrade.WINTER) * 0.2D); }
    double winterDamage() { return SeolyaConfig.WINTER_DAMAGE.get() * (1.0D + upgrade(SeolyaUpgrade.WINTER) * 0.2D); }

    // ── 화면에 알리는 것 ──

    void showSkill(CompoundTag tag) { show(SKILL, tag); }
    void showThrow(CompoundTag tag) { show(THROW, tag); }
    void showHands(CompoundTag tag) { show(HANDS, tag); }
    void showSnow(CompoundTag tag) { show(SNOW, tag); }
    void showMend(CompoundTag tag) { show(MEND, tag); }
    void showWinter(CompoundTag tag) { show(WINTER, tag); }
    void showCold(CompoundTag tag) { show(COLD, tag); }
    void showIced(CompoundTag tag) { show(ICED, tag); }
    void showFallen(CompoundTag tag) { show(FALLEN, tag); }

    private void show(EntityDataAccessor<CompoundTag> key, CompoundTag tag) {
        if (!tag.equals(this.entityData.get(key))) this.entityData.set(key, tag);
    }

    /** 기술을 쓰는 동안은 효과와 몸이 어긋나지 않게 정해 둔 쪽만 봅니다. */
    private void faceSkill() {
        CompoundTag tag = this.entityData.get(SKILL);
        if (tag.isEmpty() || !this.isAlive()) return;
        long age = this.level().getGameTime() - tag.getLong("t");
        if (age < -5L || age >= SeolyaMove.values()[tag.getByte("k")].ticks() - 4) return;
        float yaw = Mth.approachDegrees(this.yBodyRot, tag.getFloat("y"), 45.0F);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        this.setYRot(yaw);
    }

    /** 동백 속에 있는 동안은 맞지 않습니다. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !this.level().isClientSide && this.brain.isAsleep();
    }

    private void refreshAttributes() {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(38.0D + (getTurretLevel() - 1) * 5.0D + upgrade(SeolyaUpgrade.HEALTH) * 6.0D);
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
        return SeolyaMove.SET;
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
        if (!isRunning() && this.brain.isFree()) this.animator.playIfFree(SeolyaMove.HURT.action);
    }

    @Override
    protected boolean isFighting() {
        return super.isFighting() && !isRunning();
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new Body(this);
    }

    /** 미끄러져 갈 때는 가는 쪽으로, 서 있을 때는 다른 터렛처럼 */
    private static final class Body extends TurretBodyControl {

        private final SeolyaEntity hero;

        Body(SeolyaEntity hero) {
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
            this.hero.yBodyRot = Mth.approachDegrees(this.hero.yBodyRot, yaw, 16.0F);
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
        faceSkill();
        if (this.level().isClientSide) this.show.tick();
    }

    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        if (this.level().isClientSide) this.show.clear();
    }

    /** 쓰러진 뒤 언 몸이 부서졌는지 */
    public boolean isShattered() {
        return isDeadOrDying() && this.deathTime >= SHATTER_TICK;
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
        return TurretTradeUtil.boundToken(SeolyaItems.TOKEN_LOW.get(), this, 1,
                TurretTradeUtil.tr("item.changmin_villager_turret.seolya_mage_point_token_low"), SeolyaUpgrade.TITLE_COLOR);
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) this.offers = SeolyaUpgrade.offers(this);
        return this.offers;
    }

    @Override
    protected void onTradeCompleted(MerchantOffer offer) {
        offer.increaseUses();
        if (this.level().isClientSide) return;
        SeolyaUpgrade upgrade = SeolyaUpgrade.byId(TurretTradeUtil.upgradeType(offer.getResult()));
        if (upgrade == null || !upgrade.canBuy(this)) return;
        CompoundTag tag = this.entityData.get(UPGRADES).copy();
        tag.putInt(upgrade.id, tag.getInt(upgrade.id) + 1);
        this.entityData.set(UPGRADES, tag);
        refreshAttributes();
        if (upgrade == SeolyaUpgrade.HEALTH) this.heal(6.0F);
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
        if (SKILL.equals(key)) this.show.skill(this.entityData.get(SKILL));
        if (THROW.equals(key)) this.show.thrown(this.entityData.get(THROW));
        if (HANDS.equals(key)) this.show.hands(this.entityData.get(HANDS));
        if (SNOW.equals(key)) this.show.snow(this.entityData.get(SNOW));
        if (MEND.equals(key)) this.show.mend(this.entityData.get(MEND));
        if (WINTER.equals(key)) this.show.winter(this.entityData.get(WINTER));
        if (COLD.equals(key)) this.show.cold(this.entityData.get(COLD));
        if (ICED.equals(key)) this.show.iced(this.entityData.get(ICED));
        if (FALLEN.equals(key)) this.show.fallen(this.entityData.get(FALLEN));
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == EVENT_FROST) this.show.frost();
        else super.handleEntityEvent(event);
    }

    /** 눈과 구름, 솟은 손은 몸에서 멀리 떨어져 있습니다. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(this.show.isBusy() ? 26.0D : isDeadOrDying() ? 5.0D : 1.8D);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level().isClientSide) return;
        setRunning(false);
        this.brain.stop();
        this.animator.play(SeolyaMove.DEATH.action);
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 0.6F);
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime == SHATTER_TICK) {
            this.playSound(SoundEvents.GLASS_BREAK, 1.4F, 0.7F);
            if (this.level().isClientSide) this.show.shatter();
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
        tag.put("SeolyaUpgrades", this.entityData.get(UPGRADES).copy());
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
        this.entityData.set(UPGRADES, tag.getCompound("SeolyaUpgrades"));
        this.brain.load(tag);
        // 알로 거뒀다가 다시 놓으면 새 영웅이므로 옛 자리는 잊습니다.
        this.home = tag.hasUUID("HomeOwner") && tag.getUUID("HomeOwner").equals(this.getUUID()) ? NbtUtils.readBlockPos(tag.getCompound("Home")) : null;
        refreshAttributes();
        if (tag.contains("Health")) this.setHealth(Math.min(tag.getFloat("Health"), this.getMaxHealth()));
    }

    @Override protected UnitVoice voice() { return UnitVoice.SEOLYA; }
}
