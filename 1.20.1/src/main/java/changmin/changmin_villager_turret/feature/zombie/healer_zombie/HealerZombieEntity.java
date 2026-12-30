package changmin.changmin_villager_turret.feature.zombie.healer_zombie;

import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.sounds.SoundEvent;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.nbt.CompoundTag; // 🆕 추가
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

public class HealerZombieEntity extends PathfinderMob implements AnimatedUnit, IZombieTribe {
    private static final EntityDataAccessor<Integer> DATA_LEVEL = SynchedEntityData.defineId(HealerZombieEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_XP = SynchedEntityData.defineId(HealerZombieEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ANIMATION = SynchedEntityData.defineId(HealerZombieEntity.class, EntityDataSerializers.INT);

    public static final UUID HEALER_GROWTH_ID = UUID.fromString("2d3e4f5a-6b7c-8d9e-0f1a-2b3c4d5e6f7a");

    static final UnitAction HEAL = new UnitAction("heal", 2.0D);
    private static final UnitAction HURT = new UnitAction("hurt", 1.1D);
    private static final UnitAnimationSet ANIMATIONS = UnitAnimationSet.of(HEAL, HURT);
    /** 쓰러지는 동작 길이. 더 길면 마지막에 벌떡 일어선 모습이 보입니다. */
    private static final int DEATH_TICKS = 84;
    /** 움찔하는 시간(틱). 이만큼 멈칫한 뒤에 달아납니다. */
    private static final int FLINCH_TICKS = 12;

    private final UnitAnimator animator = new UnitAnimator(this, ANIMATION);
    private boolean healing = false;
    private int flinchUntil = 0;

    public HealerZombieEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 20; // 처치 경험치 (플레이어가 잡았을 때 드롭, 바닐라 몬스터 기본값 5)
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0D)
                .add(Attributes.ATTACK_DAMAGE, 0.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.FOLLOW_RANGE, 35.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_LEVEL, 1);
        this.entityData.define(DATA_XP, 0);
        this.entityData.define(ANIMATION, 0);
    }

    @Override
    protected float getJumpPower() {
        return 1.0F;
    }

    /** 힐러 좀비는 두 가지 모습입니다. 태어날 때 정해지고 저장했다가 불러와도 그대로입니다. */
    public boolean isFemale() {
        return (this.getUUID().getLeastSignificantBits() & 1L) == 0L;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);
        // 치유하거나 달아나는 중에는 하던 동작을 이어 갑니다
        if (damaged && !this.level().isClientSide && this.isAlive() && !this.healing && !this.isAggressive()
                && this.tickCount >= this.flinchUntil + 40) {
            this.flinchUntil = this.tickCount + FLINCH_TICKS;
            this.getNavigation().stop();
            this.animator.play(HURT, 1.6D);
        }
        return damaged;
    }

    boolean isFlinching() {
        return this.tickCount < this.flinchUntil;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this)); // 🌊 물에 뜨는 목표 최우선 배치
        this.goalSelector.addGoal(1, new HealerZombiePanicGoal(this, 1.8D));
        this.goalSelector.addGoal(2, new HealerZombieActionGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    // 💡 힐러 저장 데이터를 NBT 파일에 안전하게 기록하는 메서드
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("HealerLevel", this.getHealerLevel());
        tag.putInt("HealerXp", this.getXp());
    }

    // 💡 힐러 불러오기 시 데이터를 복구하고 최대 체력 속성을 계산하는 메서드
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("HealerLevel", 99)) {
            this.setHealerLevel(tag.getInt("HealerLevel"));
        }
        if (tag.contains("HealerXp", 99)) {
            this.setXp(tag.getInt("HealerXp"));
        }
        this.updateMaxHealthAttribute();
    }

    public void addXp(int amount) {
        this.setXp(this.getXp() + amount);
        while (this.getXp() >= this.getNeededXp()) {
            this.setXp(this.getXp() - this.getNeededXp());
            this.setHealerLevel(this.getHealerLevel() + 1);
            this.updateMaxHealthAttribute();
        }
    }

    public void updateMaxHealthAttribute() {
        var attribute = this.getAttribute(Attributes.MAX_HEALTH);
        if (attribute != null) {
            attribute.removeModifier(HEALER_GROWTH_ID);
            double levelBonus = (getHealerLevel() - 1) * 5.0D;
            attribute.addPermanentModifier(new AttributeModifier(HEALER_GROWTH_ID, "Healer Growth", levelBonus, AttributeModifier.Operation.ADDITION));
        }
    }

    void setHealing(boolean healing) {
        this.healing = healing;
        if (healing) this.animator.play(HEAL);
    }

    public boolean isHealing() { return this.healing; }

    public int getHealerLevel() { return this.entityData.get(DATA_LEVEL); }
    public void setHealerLevel(int level) { this.entityData.set(DATA_LEVEL, level); }

    public int getXp() { return this.entityData.get(DATA_XP); }
    public void setXp(int xp) { this.entityData.set(DATA_XP, xp); }

    public int getNeededXp() { return this.getHealerLevel() * 5; }

    public float getHealAmount() { return 5.0F * this.getHealerLevel(); }
    public float getHealRange() { return 10.0F + (this.getHealerLevel() * 0.5F); }

    // ── 새 모습의 동작 ──
    @Override
    public UnitAnimator getAnimator() {
        return this.animator;
    }

    @Override
    public UnitAnimationSet animationSet() {
        return ANIMATIONS;
    }

    @Override
    public String baseAnimation() {
        if (this.walkAnimation.speed() < 0.1F) return "idle";
        return this.isAggressive() ? "flee" : "walk"; // 달아나는 동안만 aggressive
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= DEATH_TICKS && !this.level().isClientSide) {
            this.level().broadcastEntityEvent(this, (byte) 60); // 연기
            this.remove(RemovalReason.KILLED);
        }
    }

    // ── 목소리 ──
    @Override protected SoundEvent getAmbientSound() { return ModSounds.ZOMBIE_COMMON_IDLE.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.ZOMBIE_COMMON_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.ZOMBIE_COMMON_DEATH.get(); }
}
