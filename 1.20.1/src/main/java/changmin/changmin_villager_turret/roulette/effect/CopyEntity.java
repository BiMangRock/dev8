package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;

/** 도장을 찍은 사람의 분신. 싸우지 않고 적을 끌고 다니며, 저장하지 않습니다. */
public class CopyEntity extends PathfinderMob implements IAlly {

    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(CopyEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final double LURE = 14.0D;

    public CopyEntity(EntityType<? extends CopyEntity> type, Level level) {
        super(type, level);
        this.setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0D).add(Attributes.MOVEMENT_SPEED, 0.32D);
    }

    /** 주인과 똑같이 차려입습니다. */
    void dressAs(ServerPlayer player) {
        this.entityData.set(OWNER, Optional.of(player.getUUID()));
        this.setCustomName(player.getName());
        this.setCustomNameVisible(true);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setItemSlot(slot, player.getItemBySlot(slot).copy());
            this.setDropChance(slot, 0.0F);
        }
    }

    public Optional<UUID> owner() {
        return this.entityData.get(OWNER);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(OWNER, Optional.empty());
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, LivingEntity.class, 5.0F, 1.0D, 1.25D, Foes::isEnemy));
        this.goalSelector.addGoal(2, new RandomStrollGoal(this, 1.0D, 20));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.tickCount % 20 != 0) return;
        for (LivingEntity foe : Foes.around(this.level(), this.position(), LURE, 6.0D, true)) {
            if (foe instanceof Mob mob && !Foes.isBoss(foe) && !(mob.getTarget() instanceof CopyEntity)) mob.setTarget(this);
        }
    }

    @Override
    public void die(DamageSource source) {
        this.vanish();
    }

    /** 연기로 사라집니다. */
    void vanish() {
        if (this.level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 1.0D, this.getZ(), 24, 0.3D, 0.6D, 0.3D, 0.05D);
        this.discard();
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean shouldBeSaved() { return false; }
}
