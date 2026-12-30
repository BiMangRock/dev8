package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.banners.BannerEffects;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.animation.CalmLookAtPlayerGoal;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** 함정 터렛. 스스로 싸우지 않고 둘레의 아무 칸에나 무작위 함정을 던져 깝니다. 함정이 잡은 적은 이 터렛이 잡은 것으로 칩니다. */
public class TrapTurretEntity extends AbstractTurretEntity {

    private static final EntityDataAccessor<Integer> TURRET_LEVEL = SynchedEntityData.defineId(TrapTurretEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> XP = SynchedEntityData.defineId(TrapTurretEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NEEDED_XP = SynchedEntityData.defineId(TrapTurretEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> UPGRADES = SynchedEntityData.defineId(TrapTurretEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private static final UnitAction TOSS = new UnitAction("toss", 1.5D, 0.9D);
    private static final UnitAnimationSet ANIMATIONS = UnitAnimationSet.turret(List.of(), TOSS);
    /** 놓을 칸을 찾아보는 횟수 */
    private static final int TRIES = 12;
    /** 경사는 길어서 이보다 가까이 놓지 않습니다. */
    private static final double RAMP_ROOM = 1.8D;

    private int cooldown = 30;
    @Nullable
    private TrapKind next;
    private List<Vec3> path = List.of();

    public TrapTurretEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(TURRET_LEVEL, 1);
        this.entityData.define(XP, 0);
        this.entityData.define(NEEDED_XP, 2);
        this.entityData.define(UPGRADES, new CompoundTag());
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new CalmLookAtPlayerGoal(this, 8.0F));
    }

    // ── 상태 ──

    public int upgrade(TrapUpgrade upgrade) { return this.entityData.get(UPGRADES).getInt(upgrade.id); }
    public double range() { return TrapsConfig.TOSS_REACH.get() + upgrade(TrapUpgrade.REACH); }
    private int limit() { return TrapsConfig.TOSS_LIMIT.get() + upgrade(TrapUpgrade.MORE); }
    private int interval() { return Math.max(20, TrapsConfig.TOSS_TICKS.get() - upgrade(TrapUpgrade.QUICK) * 8); }
    /** 던진 함정의 피해 배율 */
    double trapPower() { return 1.0D + upgrade(TrapUpgrade.SHARP) * 0.1D + (getTurretLevel() - 1) * 0.03D; }

    private void refreshAttributes() {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(30.0D + (getTurretLevel() - 1) * 3.0D + upgrade(TrapUpgrade.HEALTH) * 5.0D);
    }

    // ── 던지기 ──

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.animator.released(TOSS)) release();
        if (this.animator.isWindingUp()) face();
        else if (--this.cooldown <= 0) aim();
    }

    private void aim() {
        this.cooldown = 20;
        if (countTraps() >= limit()) return;
        int reach = (int) range();
        for (int i = 0; i < TRIES; i++) {
            BlockPos pos = this.blockPosition().offset(this.random.nextInt(reach * 2 + 1) - reach, 0, this.random.nextInt(reach * 2 + 1) - reach);
            Vec3 tile = TrapKind.floorNear(this.level(), pos);
            if (tile == null || !mayThrowTo(tile, reach)) continue;
            List<Vec3> path = ThrownTrapEntity.plan(this, tile, reach);
            if (path == null) continue;
            this.path = path;
            Vec3 last = path.get(path.size() - 1);
            do this.next = TrapKind.random(this.random, upgrade(TrapUpgrade.FINE));
            while (this.next == TrapKind.BOULDER && last.subtract(this.position()).horizontalDistance() < RAMP_ROOM);
            this.cooldown = interval() - UnitAnimator.leadTicks(TOSS, interval());
            this.animator.begin(TOSS, UnitAnimator.speedFor(TOSS, interval()));
            return;
        }
    }

    private int countTraps() {
        AABB box = this.getBoundingBox().inflate(range() + 4.0D, 6.0D, range() + 4.0D);
        return this.level().getEntitiesOfClass(Entity.class, box, entity -> entity.isAlive()
                && (entity instanceof Trap trap && this.getUUID().equals(trap.maker()) || entity instanceof DecoyDummyEntity dummy && this.getUUID().equals(dummy.maker()))).size();
    }

    /** 닿는 거리이고, 이 터렛이나 다른 아군이 선 칸이 아닌지 */
    boolean mayThrowTo(Vec3 tile, int reach) {
        if (Math.max(Math.abs(tile.x - this.getX()), Math.abs(tile.z - this.getZ())) > reach + 0.6D) return false;
        AABB box = new AABB(tile.x - 0.4D, tile.y, tile.z - 0.4D, tile.x + 0.4D, tile.y + 1.5D, tile.z + 0.4D);
        return this.level().getEntitiesOfClass(LivingEntity.class, box, other -> !(other instanceof DecoyDummyEntity) && !(other instanceof Player) && Foes.isAlly(other)).isEmpty();
    }

    /** 던질 쪽을 봅니다. */
    private void face() {
        if (this.path.isEmpty()) return;
        Vec3 to = this.path.get(0).subtract(this.position());
        float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
        this.yHeadRot = Mth.approachDegrees(this.yHeadRot, yaw, 25.0F);
        this.setYRot(this.yHeadRot);
        this.yBodyRot = this.yHeadRot;
    }

    private void release() {
        if (this.next == null || this.path.isEmpty()) return;
        Vec3 way = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        ThrownTrapEntity.toss(this, this.next, this.position().add(way.scale(0.7D)).add(0.0D, 1.5D, 0.0D), this.path);
        this.playSound(SoundEvents.WITCH_THROW, 1.0F, 0.8F);
        this.next = null;
        this.path = List.of();
    }

    @Override public UnitAnimationSet animationSet() { return ANIMATIONS; }

    // ── 자라기 ──

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity victim) {
        boolean killed = super.killedEntity(level, victim);
        if (IZombieTribe.isZombieTribe(victim)) addXp(1);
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
        this.playSound(ModSounds.TURRET_COMMON_LEVEL_UP.get(), 1.0F, 1.0F);
        this.celebrateLevelUp(level);
        this.spawnAtLocation(lowToken(), 0.5F);
    }

    // ── 업그레이드 ──

    public ItemStack lowToken() {
        return TurretTradeUtil.boundToken(TrapsItems.TOKEN_LOW.get(), this, 1,
                TurretTradeUtil.tr("item.changmin_villager_turret.trap_turret_point_token_low"), TrapUpgrade.TITLE_COLOR);
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.offers == null) this.offers = TrapUpgrade.offers(this);
        return this.offers;
    }

    @Override
    protected void onTradeCompleted(MerchantOffer offer) {
        offer.increaseUses();
        if (this.level().isClientSide) return;
        TrapUpgrade upgrade = TrapUpgrade.byId(TurretTradeUtil.upgradeType(offer.getResult()));
        if (upgrade == null || !upgrade.canBuy(this)) return;
        CompoundTag tag = this.entityData.get(UPGRADES).copy();
        tag.putInt(upgrade.id, tag.getInt(upgrade.id) + 1);
        this.entityData.set(UPGRADES, tag);
        refreshAttributes();
        if (upgrade == TrapUpgrade.HEALTH) this.heal(5.0F);
        this.playSound(ModSounds.TURRET_COMMON_UPGRADE.get(), 1.0F, 1.0F);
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

    // ── 저장 ──

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("TurretLevel", getTurretLevel());
        tag.putInt("TurretXP", getXp());
        tag.putInt("NeededXP", getNeededXp());
        tag.put("TrapUpgrades", this.entityData.get(UPGRADES).copy());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("TurretLevel")) this.entityData.set(TURRET_LEVEL, tag.getInt("TurretLevel"));
        if (tag.contains("TurretXP")) this.entityData.set(XP, tag.getInt("TurretXP"));
        if (tag.contains("NeededXP")) this.entityData.set(NEEDED_XP, tag.getInt("NeededXP"));
        this.entityData.set(UPGRADES, tag.getCompound("TrapUpgrades"));
        refreshAttributes();
        if (tag.contains("Health")) this.setHealth(Math.min(tag.getFloat("Health"), this.getMaxHealth()));
    }
}
