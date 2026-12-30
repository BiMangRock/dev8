package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import javax.annotation.Nullable;
import java.util.UUID;

/** 주민 허수아비. 둘레의 좀비가 진짜 주민인 줄 알고 이것부터 때립니다. */
public class DecoyDummyEntity extends PathfinderMob implements IAlly, AnimatedUnit {

    private static final EntityDataAccessor<Integer> ANIMATION = SynchedEntityData.defineId(DecoyDummyEntity.class, EntityDataSerializers.INT);
    private static final UnitAction WOBBLE = new UnitAction("use", 1.2D);
    private static final UnitAnimationSet ANIMATIONS = UnitAnimationSet.of(WOBBLE);
    private static final int DEATH_TICKS = 6;

    private final UnitAnimator animator = new UnitAnimator(this, ANIMATION);
    @Nullable
    private UUID maker;

    public DecoyDummyEntity(EntityType<? extends DecoyDummyEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60.0D).add(Attributes.MOVEMENT_SPEED, 0.0D).add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    /** 새로 놓을 때 체력을 설정에 맞춥니다. */
    void stuff(double power) {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(TrapsConfig.DUMMY_HEALTH.get() * power);
        this.setHealth(this.getMaxHealth());
    }

    void madeBy(UUID turret) {
        this.maker = turret;
    }

    @Nullable
    UUID maker() {
        return this.maker;
    }

    @Override
    protected void registerGoals() {}

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.tickCount % 10 != 0) return;
        for (LivingEntity foe : Foes.around(this.level(), this.position(), TrapsConfig.DUMMY_RANGE.get(), 4.0D, true)) {
            if (foe instanceof Mob mob && !Foes.isBoss(mob) && mob.getTarget() != this) mob.setTarget(this);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide) this.animator.tickServer();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && this.level() instanceof ServerLevel level) {
            if (this.isAlive()) this.animator.playIfFree(WOBBLE);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.HAY_BLOCK.defaultBlockState()), this.getX(), this.getY() + 1.0D, this.getZ(), 10, 0.25D, 0.4D, 0.25D, 0.05D);
        }
        return hurt;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown() || !player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (this.level().isClientSide) return InteractionResult.SUCCESS;
        if (!Trap.mayPack(player, this, this.maker != null)) return InteractionResult.FAIL;
        ItemStack stack = new ItemStack(TrapKind.DUMMY.item());
        if (this.getHealth() < this.getMaxHealth()) stack.getOrCreateTag().putInt(TrapItem.LEFT, Math.max(1, Math.round(this.getHealth())));
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        this.playSound(SoundEvents.ITEM_PICKUP, 0.6F, 1.0F);
        this.discard();
        return InteractionResult.CONSUME;
    }

    @Override
    protected void tickDeath() {
        if (++this.deathTime < DEATH_TICKS || !(this.level() instanceof ServerLevel level)) return;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.HAY_BLOCK.defaultBlockState()), this.getX(), this.getY() + 0.9D, this.getZ(), 50, 0.3D, 0.6D, 0.3D, 0.1D);
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.8D, this.getZ(), 10, 0.3D, 0.5D, 0.3D, 0.02D);
        this.remove(RemovalReason.KILLED);
    }

    // ── 모습 ──

    @Override public UnitAnimator getAnimator() { return this.animator; }
    @Override public UnitAnimationSet animationSet() { return ANIMATIONS; }
    @Override public boolean hasDeathAnimation() { return false; }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ANIMATION, 0);
    }

    // ── 몸통 ──

    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.GRASS_BREAK; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.WOOL_BREAK; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.maker != null) tag.putUUID("Maker", this.maker);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Maker")) this.maker = tag.getUUID("Maker");
    }
}
