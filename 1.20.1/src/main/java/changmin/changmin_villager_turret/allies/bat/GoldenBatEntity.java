package changmin.changmin_villager_turret.allies.bat;

import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.allies.AlliesConfig;
import changmin.changmin_villager_turret.allies.AlliesItems;
import changmin.changmin_villager_turret.allies.gold.GoldRules;
import changmin.changmin_villager_turret.combat.carry.CarryMode;
import changmin.changmin_villager_turret.feature.animation.CalmLookAtPlayerGoal;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.screens.wave.TurretStats;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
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
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;

/**
 * 황금 박쥐 터렛. 횃대 둘레를 날며 적에게 금을 쏘고, 맞은 적은 황금으로 굳습니다.
 * 적이 없으면 횃대에 거꾸로 매달려 잡니다. 레벨이 오르면 네 단계로 자라고, 셋째 단계부터 브레스를 뿜습니다.
 */
public class GoldenBatEntity extends AbstractTurretEntity {

    private static final EntityDataAccessor<Integer> TURRET_LEVEL = SynchedEntityData.defineId(GoldenBatEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> XP = SynchedEntityData.defineId(GoldenBatEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NEEDED_XP = SynchedEntityData.defineId(GoldenBatEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(GoldenBatEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> UPGRADES = SynchedEntityData.defineId(GoldenBatEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Boolean> ASLEEP = SynchedEntityData.defineId(GoldenBatEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<BlockPos> HOME = SynchedEntityData.defineId(GoldenBatEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Float> HOME_YAW = SynchedEntityData.defineId(GoldenBatEntity.class, EntityDataSerializers.FLOAT);
    /** 브레스를 시작한 게임 시각의 아래쪽 자리. 뿜지 않을 때는 -1 */
    private static final EntityDataAccessor<Integer> BREATH_AT = SynchedEntityData.defineId(GoldenBatEntity.class, EntityDataSerializers.INT);
    private static final int TIME_MASK = 0xFFFFFF;

    private static final float SLEEP_HEIGHT = 86.0F / 32.0F;
    private static final double SLEEP_FORWARD = 26.0D / 32.0D;
    private static final double HOVER_FORWARD = 1.7D;
    private static final double LANDING_HEIGHT = 0.9D;
    private static final double MAX_SPEED = 0.42D;
    /** 철 단계는 금화 세 개를 이만큼(틱) 사이를 두고 뱉습니다. */
    private static final int COIN_GAP = 2;
    /** 브레스를 쏠 자리로 가지 못하면 이만큼(틱) 뒤에 포기합니다. */
    private static final int APPROACH_TICKS = 80;

    private int attackCooldown = 0;
    private int breathCooldown = 100;
    private int approachTicks = 0;
    private int calmTicks = 0;
    private int growTicks = 0;
    private int coins = 0;
    private int coinTimer = 0;
    private boolean hasHome = false;
    @Nullable
    private BatBreath breath;
    @Nullable
    private BlockPos rally;

    public GoldenBatEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 14.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(TURRET_LEVEL, 1);
        this.entityData.define(XP, 0);
        this.entityData.define(NEEDED_XP, 2);
        this.entityData.define(STAGE, 0);
        this.entityData.define(UPGRADES, new CompoundTag());
        this.entityData.define(ASLEEP, false);
        this.entityData.define(HOME, BlockPos.ZERO);
        this.entityData.define(HOME_YAW, 0.0F);
        this.entityData.define(BREATH_AT, -1);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new CalmLookAtPlayerGoal(this, 8.0F));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, this::isPrey));
    }

    boolean isPrey(LivingEntity target) {
        return IZombieTribe.isZombieTribe(target) && GoldRules.isEnemy(target);
    }

    // ── 상태 ──

    public BatStage stage() { return BatStage.byIndex(this.entityData.get(STAGE)); }
    public boolean isAsleep() { return this.entityData.get(ASLEEP); }
    public Vec3 home() { return Vec3.atBottomCenterOf(this.entityData.get(HOME)); }
    public float homeYaw() { return this.entityData.get(HOME_YAW); }
    public int upgrade(BatUpgrade upgrade) { return this.entityData.get(UPGRADES).getInt(upgrade.id); }
    public double range() { return AlliesConfig.BAT_RANGE.get() + upgrade(BatUpgrade.RANGE) * 2.0D; }
    public double breathLength() { return stage().breathLength + upgrade(BatUpgrade.BREATH_SIZE); }
    /** 굳지 않는 보스에게 주는 피해 */
    public float bossDamage() { return (float) (AlliesConfig.BAT_BOSS_DAMAGE.get() + upgrade(BatUpgrade.DAMAGE) * 1.5D); }
    public int shotTicks() { return Math.max(10, AlliesConfig.BAT_SHOT_TICKS.get() - upgrade(BatUpgrade.RELOAD) * 2); }
    public int breathTicks() { return Math.max(100, (AlliesConfig.BAT_BREATH_SECONDS.get() - upgrade(BatUpgrade.BREATH_RELOAD) * 2) * 20); }

    /** 브레스를 시작한 뒤 지난 초. 뿜지 않으면 -1 */
    public float breathSeconds(float partialTick) {
        int at = this.entityData.get(BREATH_AT);
        return at < 0 ? -1.0F : ((int) (this.level().getGameTime() - at) & TIME_MASK) / 20.0F + partialTick / 20.0F;
    }

    private double maxHealth() {
        return 20.0D + (getTurretLevel() - 1) * 5.0D + upgrade(BatUpgrade.HEALTH) * 5.0D;
    }

    private void refreshAttributes() {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth());
        this.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(range());
    }

    @Override
    public UnitAnimationSet animationSet() {
        return stage().animations;
    }

    @Override
    public String baseAnimation() {
        return isAsleep() ? "sleep" : "idle";
    }

    @Override
    protected void onDamaged() {
        this.animator.playIfFree(stage().hurt);
        if (isAsleep()) wakeUp();
        this.calmTicks = 0;
    }

    // ── 매 틱 ──

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!this.hasHome) settle();
        if (this.attackCooldown > 0) this.attackCooldown--;
        if (this.breathCooldown > 0) this.breathCooldown--;
        spitCoins();
        if (this.growTicks > 0) {
            grow();
            flyTo(hoverSpot(null));
            return;
        }
        if (this.breath != null) {
            breathe();
            return;
        }
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            rest();
            return;
        }
        this.calmTicks = 0;
        if (isAsleep()) wakeUp();
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (wantsBreath()) {
            approach(target);
            return;
        }
        this.approachTicks = 0;
        flyTo(hoverSpot(target));
        if (this.animator.attack(stage().shoot, this.attackCooldown, shotTicks())) {
            this.attackCooldown = shotTicks();
            spit(target);
            if (stage() == BatStage.IRON) {
                this.coins = 2;
                this.coinTimer = COIN_GAP;
            }
        }
    }

    /** 처음 놓인 자리가 횃대 자리가 됩니다. 놓은 사람이 보던 쪽을 봅니다. */
    private void settle() {
        Player placer = this.level().getNearestPlayer(this, 8.0D);
        float yaw = placer == null ? this.getYRot() : placer.getYRot();
        this.entityData.set(HOME, BlockPos.containing(this.getX(), this.getY() + 0.1D, this.getZ()));
        this.entityData.set(HOME_YAW, yaw);
        this.hasHome = true;
        face(yaw);
        refreshAttributes();
    }

    private void face(float yaw) {
        this.setYRot(yaw);
        this.setYHeadRot(yaw);
        this.setYBodyRot(yaw);
    }

    // ── 날기 ──

    private Vec3 homeSpot(double forward, double height) {
        float yaw = homeYaw() * Mth.DEG_TO_RAD;
        return home().add(-Mth.sin(yaw) * forward, height, Mth.cos(yaw) * forward);
    }

    /** 횃대 앞에서 천천히 흔들리며 떠 있습니다. 적이 있으면 그쪽으로 조금 나갑니다. */
    private Vec3 hoverSpot(@Nullable LivingEntity target) {
        double t = this.tickCount / 20.0D;
        Vec3 spot = this.rally == null ? homeSpot(HOVER_FORWARD, stage().altitude)
                : Vec3.atBottomCenterOf(this.rally).add(0.0D, stage().altitude, 0.0D);
        if (target != null) {
            Vec3 way = target.position().subtract(spot).multiply(1.0D, 0.0D, 1.0D);
            double follow = CarryMode.isOn(this) ? CarryMode.range(this) : 2.0D;
            spot = spot.add(way.normalize().scale(Mth.clamp(way.length() - 4.0D, 0.0D, follow)));
        }
        return spot.add(Math.sin(t * 0.8D) * 0.9D, Math.sin(t * 1.25D) * 0.2D, Math.sin(t * 1.6D) * 0.3D);
    }

    private void flyTo(Vec3 spot) {
        Vec3 way = spot.subtract(this.position());
        double distance = way.length();
        Vec3 wanted = distance < 0.01D ? Vec3.ZERO : way.scale(Math.min(MAX_SPEED, distance * 0.2D) / distance);
        this.setDeltaMovement(this.getDeltaMovement().lerp(wanted, 0.3D));
    }

    /** 살아 있는 동안에는 스스로 정한 속도로만 움직이고, 쓰러지면 땅으로 떨어집니다. */
    @Override
    public void travel(Vec3 input) {
        if (this.isDeadOrDying()) {
            super.travel(input);
        } else if (this.isEffectiveAi()) {
            this.move(MoverType.SELF, this.getDeltaMovement());
        }
    }

    /** 이동 모드일 때 지휘 깃발이 부르면 횃대 대신 그 자리 위를 납니다. */
    @Override
    public boolean rallyTo(BlockPos pos) {
        if (!super.rallyTo(pos)) return false;
        this.rally = pos.immutable();
        return true;
    }

    @Override
    public void stopRally() {
        super.stopRally();
        this.rally = null;
        this.calmTicks = 0;
    }

    // ── 쉬기 ──

    private void rest() {
        this.approachTicks = 0;
        if (isAsleep()) {
            this.setDeltaMovement(Vec3.ZERO);
            if (this.rally != null) wakeUp();
            return;
        }
        if (this.rally != null || ++this.calmTicks < AlliesConfig.BAT_SLEEP_SECONDS.get() * 20 || this.getTradingPlayer() != null) {
            flyTo(hoverSpot(null));
            return;
        }
        Vec3 landing = homeSpot(SLEEP_FORWARD, LANDING_HEIGHT);
        flyTo(landing);
        // 길이 막혀 돌아가지 못하면 10초 뒤에 그냥 횃대로 옮깁니다.
        boolean stuck = this.calmTicks > AlliesConfig.BAT_SLEEP_SECONDS.get() * 20 + 200;
        if (stuck || this.position().distanceTo(landing) < 0.2D) {
            this.entityData.set(ASLEEP, true);
            this.setDeltaMovement(Vec3.ZERO);
            this.setPos(homeSpot(SLEEP_FORWARD, SLEEP_HEIGHT));
            face(homeYaw());
        }
    }

    private void wakeUp() {
        this.entityData.set(ASLEEP, false);
        this.setPos(homeSpot(SLEEP_FORWARD, LANDING_HEIGHT));
        this.playSound(SoundEvents.BAT_TAKEOFF, 0.8F, 0.8F);
    }

    // ── 금 쏘기 ──

    private void spit(LivingEntity target) {
        BatStage stage = stage();
        GoldShotEntity shot = new GoldShotEntity(this.level(), this, stage, target);
        Vec3 mouth = stage.mouth(this.position(), this.yBodyRot);
        shot.setPos(mouth.x, mouth.y, mouth.z);
        shot.aim();
        this.level().addFreshEntity(shot);
        this.playSound(SoundEvents.LLAMA_SPIT, 0.8F, 1.3F);
        this.playSound(SoundEvents.ARMOR_EQUIP_GOLD, 1.0F, 1.4F);
    }

    /** 뒤따르는 금화는 아직 굳지 않은 다른 적을 먼저 노립니다. */
    private void spitCoins() {
        if (this.coins <= 0 || --this.coinTimer > 0) return;
        this.coinTimer = COIN_GAP;
        int order = 3 - this.coins--;
        List<LivingEntity> prey = this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(range(), 4.0D, range()),
                e -> isPrey(e) && this.getSensing().hasLineOfSight(e));
        if (prey.isEmpty()) return;
        prey.sort(Comparator.comparingDouble(this::distanceToSqr));
        spit(prey.get(Math.min(order, prey.size() - 1)));
    }

    /** 황금으로 굳힌 적은 잡은 것으로 칩니다. */
    boolean gild(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel server) || !GoldRules.gild(server, target, upgrade(BatUpgrade.GOLD))) return false;
        TurretStats.add(this, TurretStats.KILLS, 1.0F);
        addXp(1);
        return true;
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity victim) {
        boolean killed = super.killedEntity(level, victim);
        if (isPrey(victim) || IZombieTribe.isZombieTribe(victim)) addXp(1);
        return killed;
    }

    // ── 브레스 ──

    private boolean wantsBreath() {
        return stage().hasBreath() && this.breathCooldown <= 0 && !this.animator.isWindingUp();
    }

    /** 적과 그 뒤쪽까지 불길이 닿는 자리로 갑니다. */
    private void approach(LivingEntity target) {
        double reach = breathLength() - 3.0D;
        Vec3 away = this.position().subtract(target.position()).multiply(1.0D, 0.0D, 1.0D);
        double distance = away.length();
        Vec3 spot = distance < 0.1D ? this.position() : target.position().add(away.scale(Mth.clamp(distance, 2.5D, reach) / distance));
        Vec3 post = this.rally == null ? home() : Vec3.atBottomCenterOf(this.rally);
        Vec3 leash = spot.subtract(post).multiply(1.0D, 0.0D, 1.0D);
        double limit = Math.max(range() * 0.6D, CarryMode.isOn(this) ? CarryMode.range(this) : 0.0D);
        if (leash.length() > limit) spot = post.add(leash.normalize().scale(limit));
        flyTo(new Vec3(spot.x, Math.max(target.getY(), post.y - 2.0D) + stage().altitude, spot.z));
        float wanted = (float) (Mth.atan2(-away.z, -away.x) * Mth.RAD_TO_DEG) - 90.0F;
        boolean facing = Math.abs(Mth.wrapDegrees(this.yBodyRot - wanted)) < 12.0F;
        if (distance <= reach + 1.0D && facing) {
            this.breath = new BatBreath(this, wanted);
            this.animator.play(stage().breath);
            this.entityData.set(BREATH_AT, (int) (this.level().getGameTime() & TIME_MASK));
            this.breathCooldown = breathTicks();
            this.approachTicks = 0;
            this.playSound(SoundEvents.ENDER_DRAGON_GROWL, 0.35F, 1.7F);
        } else if (++this.approachTicks > APPROACH_TICKS) {
            this.approachTicks = 0;
            this.breathCooldown = 100;
        }
    }

    private void breathe() {
        this.setDeltaMovement(this.getDeltaMovement().scale(0.7D));
        Vec3 ahead = this.breath.ahead(12.0D);
        this.getLookControl().setLookAt(ahead.x, this.getEyeY() - 0.8D, ahead.z, 30.0F, 30.0F);
        if (this.breath.tick()) return;
        this.breath = null;
        this.entityData.set(BREATH_AT, -1);
        this.attackCooldown = 20;
    }

    @Override
    protected boolean isFighting() {
        return super.isFighting() || this.breath != null;
    }

    // ── 자라기 ──

    @Override
    public void addXp(int amount) {
        amount = changmin.changmin_villager_turret.banners.BannerEffects.xp(this, amount);
        int xp = getXp() + amount;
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
        if (BatStage.forLevel(level) != stage()) startGrowing();
    }

    /** 금실로 몸을 감쌌다가 더 큰 모습으로 터져 나옵니다. */
    private void startGrowing() {
        if (this.growTicks > 0) return;
        if (isAsleep()) wakeUp();
        this.animator.play(stage().cocoon);
        this.growTicks = 28;
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 0.7F);
    }

    private void grow() {
        ServerLevel server = (ServerLevel) this.level();
        server.sendParticles(ParticleTypes.WAX_ON, this.getX(), this.getY(0.5D), this.getZ(), 3, 0.5D, 0.6D, 0.5D, 0.0D);
        if (--this.growTicks > 0) return;
        BatStage next = BatStage.forLevel(getTurretLevel());
        this.entityData.set(STAGE, next.ordinal());
        this.animator.play(next.burst);
        this.attackCooldown = (int) (next.burst.seconds() * 20.0D);
        this.breathCooldown = Math.min(this.breathCooldown, this.attackCooldown + 40);
        server.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, this.getX(), this.getY(0.5D), this.getZ(), 50, 0.5D, 0.6D, 0.5D, 0.4D);
        this.playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 1.5F, 0.8F);
        this.playSound(SoundEvents.TOTEM_USE, 0.5F, 1.4F);
    }

    // ── 업그레이드 ──

    public ItemStack lowToken() {
        return TurretTradeUtil.boundToken(AlliesItems.BAT_TOKEN_LOW.get(), this, 1,
                TurretTradeUtil.tr("item.changmin_villager_turret.golden_bat_point_token_low"), 0xFFD75E);
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) this.offers = BatUpgrade.offers(this);
        return this.offers;
    }

    @Override
    protected void onTradeCompleted(MerchantOffer offer) {
        offer.increaseUses();
        if (this.level().isClientSide) return;
        BatUpgrade upgrade = BatUpgrade.byId(TurretTradeUtil.upgradeType(offer.getResult()));
        if (upgrade == null || !upgrade.canBuy(this)) return;
        CompoundTag tag = this.entityData.get(UPGRADES).copy();
        tag.putInt(upgrade.id, tag.getInt(upgrade.id) + 1);
        this.entityData.set(UPGRADES, tag);
        refreshAttributes();
        if (upgrade == BatUpgrade.HEALTH) this.heal(5.0F);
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

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return stage().size;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STAGE.equals(key)) this.refreshDimensions();
        if (ASLEEP.equals(key)) this.setBoundingBox(this.makeBoundingBox());
    }

    /** 매달려 잘 때는 몸이 발 아래쪽에 있습니다. */
    @Override
    protected AABB makeBoundingBox() {
        AABB box = super.makeBoundingBox();
        return this.entityData != null && isAsleep() ? box.move(0.0D, -box.getYsize(), 0.0D) : box;
    }

    /** 횃대와 불길이 보이면 박쥐가 화면 밖에 있어도 그립니다. */
    @Override
    public AABB getBoundingBoxForCulling() {
        Vec3 home = home();
        AABB box = this.getBoundingBox().inflate(breathSeconds(0.0F) >= 0.0F ? 10.0D : 2.0D);
        return home.distanceToSqr(this.position()) > 4096.0D ? box : box.minmax(new AABB(home.x - 1.0D, home.y, home.z - 1.0D, home.x + 1.0D, home.y + 3.0D, home.z + 1.0D));
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        this.setNoGravity(false);
        this.breath = null;
        this.entityData.set(BREATH_AT, -1);
        if (isAsleep()) wakeUp();
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected SoundEvent getAmbientSound() { return isAsleep() ? null : SoundEvents.BAT_AMBIENT; }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.BAT_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.BAT_DEATH; }
    @Override public float getVoicePitch() { return 1.1F - stage().ordinal() * 0.15F; }

    // ── 저장 ──

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("TurretLevel", getTurretLevel());
        tag.putInt("TurretXP", getXp());
        tag.putInt("NeededXP", getNeededXp());
        tag.put("BatUpgrades", this.entityData.get(UPGRADES).copy());
        tag.putInt("BreathCooldown", this.breathCooldown);
        tag.putBoolean("Asleep", isAsleep());
        if (this.hasHome) {
            tag.put("Home", NbtUtils.writeBlockPos(this.entityData.get(HOME)));
            tag.putFloat("HomeYaw", homeYaw());
            tag.putUUID("HomeOwner", this.getUUID());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("TurretLevel")) this.entityData.set(TURRET_LEVEL, tag.getInt("TurretLevel"));
        if (tag.contains("TurretXP")) this.entityData.set(XP, tag.getInt("TurretXP"));
        if (tag.contains("NeededXP")) this.entityData.set(NEEDED_XP, tag.getInt("NeededXP"));
        if (tag.contains("BreathCooldown")) this.breathCooldown = tag.getInt("BreathCooldown");
        this.entityData.set(UPGRADES, tag.getCompound("BatUpgrades"));
        this.entityData.set(STAGE, BatStage.forLevel(getTurretLevel()).ordinal());
        // 알로 거뒀다가 다시 놓으면 새 박쥐이므로 옛 횃대 자리는 잊습니다.
        this.hasHome = tag.hasUUID("HomeOwner") && tag.getUUID("HomeOwner").equals(this.getUUID());
        if (this.hasHome) {
            this.entityData.set(HOME, NbtUtils.readBlockPos(tag.getCompound("Home")));
            this.entityData.set(HOME_YAW, tag.getFloat("HomeYaw"));
        }
        this.entityData.set(ASLEEP, this.hasHome && tag.getBoolean("Asleep"));
        refreshAttributes();
        if (tag.contains("Health")) this.setHealth(Math.min(tag.getFloat("Health"), this.getMaxHealth()));
    }
}
