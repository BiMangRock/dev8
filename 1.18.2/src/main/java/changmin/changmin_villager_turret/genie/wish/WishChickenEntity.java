package changmin.changmin_villager_turret.genie.wish;

import changmin.changmin_villager_turret.api.WaveMobs;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.genie.GenieConfig;
import changmin.changmin_villager_turret.genie.GenieModule;
import changmin.changmin_villager_turret.genie.GeniePropEntity;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType.EDefaultLoopTypes;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.util.GeckoLibUtil;

import javax.annotation.Nullable;

/**
 * 소원 때문에 닭이 된 적. 보통 닭은 우왕좌왕할 뿐이고, 거대 닭은 터렛을 쪼러 옵니다.
 *
 * 웨이브가 막히지 않도록 보통 닭은 남은 좀비로 세지 않고, 모든 닭은 정해진 시간이 지나면 저절로 사라집니다.
 */
public class WishChickenEntity extends Monster implements IZombieTribe, IAnimatable {

    public static final float GIANT_SCALE = 3.1F;
    private static final EntityDataAccessor<Boolean> GIANT = SynchedEntityData.defineId(WishChickenEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimationFactory factory = GeckoLibUtil.createFactory(this);
    private int left = 1200;

    public WishChickenEntity(EntityType<? extends WishChickenEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 4.0D).add(Attributes.MOVEMENT_SPEED, 0.27D)
                .add(Attributes.ATTACK_DAMAGE, 1.0D).add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    /** 적을 없애고 그 자리에 닭을 놓습니다. 어느 웨이브의 적인지는 그대로 물려받습니다. */
    static WishChickenEntity replace(ServerLevel level, Mob victim, boolean giant) {
        WishChickenEntity chicken = new WishChickenEntity(GenieModule.CHICKEN.get(), level);
        chicken.moveTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), 0.0F);
        chicken.yBodyRot = chicken.yHeadRot = victim.yBodyRot;
        CompoundTag data = victim.getPersistentData().copy();
        for (Mark mark : Mark.values()) mark.forget(data);
        chicken.getPersistentData().merge(data);
        chicken.setGiant(giant);
        chicken.left = GenieConfig.CHICKEN_SECONDS.get() * 20;
        victim.ejectPassengers();
        victim.stopRiding();
        victim.discard();
        level.addFreshEntity(chicken);
        return chicken;
    }

    private void setGiant(boolean giant) {
        this.entityData.set(GIANT, giant);
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(giant ? GenieConfig.GIANT_CHICKEN_HEALTH.get() : GenieConfig.CHICKEN_HEALTH.get());
        this.setHealth(this.getMaxHealth());
        this.xpReward = giant ? 20 : 3;
        if (giant) {
            this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(GenieConfig.GIANT_CHICKEN_DAMAGE.get());
            this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.2D);
            this.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.8D);
        }
        WaveMobs.setNotCounted(this, !giant);
    }

    public boolean isGiant() {
        return this.entityData.get(GIANT);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(GIANT, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (GIANT.equals(key)) this.refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isGiant() ? super.getDimensions(pose).scale(GIANT_SCALE) : super.getDimensions(pose);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0D, true));
        this.goalSelector.addGoal(2, new RandomStrollGoal(this, 1.2D, 15));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false,
                target -> this.isGiant() && (TurretOwnership.isOwnable(target) || target instanceof Player)));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level instanceof ServerLevel level && this.isAlive() && --this.left <= 0) {
            GeniePropEntity.poof(level, this.position().add(0.0D, this.getBbHeight() * 0.4D, 0.0D), this.isGiant() ? 1.9F : 0.9F);
            this.discard();
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean byPlayer) {
        super.dropCustomDeathLoot(source, looting, byPlayer);
        this.spawnAtLocation(new ItemStack(Items.FEATHER, this.isGiant() ? 6 : 1));
        int emeralds = this.isGiant() ? GenieConfig.GIANT_CHICKEN_EMERALDS.get() : 0;
        if (emeralds > 0) this.spawnAtLocation(new ItemStack(Items.EMERALD, emeralds));
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Nullable @Override protected SoundEvent getAmbientSound() { return SoundEvents.CHICKEN_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.CHICKEN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.CHICKEN_DEATH; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * (this.isGiant() ? 0.5F : 1.1F); }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Giant", this.isGiant());
        tag.putInt("TicksLeft", this.left);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(GIANT, tag.getBoolean("Giant"));
        if (tag.contains("TicksLeft")) this.left = tag.getInt("TicksLeft");
    }

    @Override
    public void registerControllers(AnimationData data) {
        data.addAnimationController(new AnimationController<>(this, "main", 2, event -> {
            if (!event.isMoving()) return PlayState.STOP;
            event.getController().setAnimation(new AnimationBuilder().addAnimation("walk", EDefaultLoopTypes.LOOP));
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimationFactory getFactory() {
        return this.factory;
    }
}
