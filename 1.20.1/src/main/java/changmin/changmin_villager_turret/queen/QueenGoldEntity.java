package changmin.changmin_villager_turret.queen;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.Comparator;

/** 여왕 가까이에서 쓰러진 적이 떨어뜨린 금. 여왕만 주울 수 있습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public class QueenGoldEntity extends Entity {

    private static final EntityDataAccessor<Boolean> INGOT = SynchedEntityData.defineId(QueenGoldEntity.class, EntityDataSerializers.BOOLEAN);
    /** 이 거리(칸) 안에 여왕이 있을 때만 금이 떨어집니다. */
    private static final double QUEEN_NEAR = 18.0D;
    private static final int FLY_TICKS = 11;

    private int worth = 1;
    @Nullable
    private GoldenQueenEntity taker;
    private Vec3 from = Vec3.ZERO;
    private int flown;

    public QueenGoldEntity(EntityType<? extends QueenGoldEntity> type, Level level) {
        super(type, level);
    }

    static QueenGoldEntity at(ServerLevel level, Vec3 pos, boolean ingot) {
        QueenGoldEntity coin = new QueenGoldEntity(QueenEntities.GOLD.get(), level);
        coin.setPos(pos);
        coin.entityData.set(INGOT, ingot);
        return coin;
    }

    public boolean isIngot() { return this.entityData.get(INGOT); }
    void setWorth(int worth) { this.worth = worth; }

    /** 땅에 내려앉아 주울 수 있는지 */
    boolean isReady() {
        return this.taker == null && this.isAlive() && this.tickCount > 14;
    }

    void flyTo(GoldenQueenEntity queen) {
        this.taker = queen;
        this.from = this.position();
        this.flown = -this.random.nextInt(4);
        this.noPhysics = true;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;
        if (this.taker != null) {
            fly();
            return;
        }
        if (!this.onGround()) this.setDeltaMovement(this.getDeltaMovement().add(0.0D, -0.05D, 0.0D));
        double fall = this.getDeltaMovement().y;
        this.move(MoverType.SELF, this.getDeltaMovement());
        if (this.onGround()) this.setDeltaMovement(this.getDeltaMovement().multiply(0.6D, 0.0D, 0.6D).add(0.0D, fall < -0.2D ? -fall * 0.35D : 0.0D, 0.0D));
        if (this.tickCount > QueenConfig.GOLD_SECONDS.get() * 20 || this.getY() < this.level().getMinBuildHeight() - 16) this.discard();
    }

    private void fly() {
        if (!this.taker.isAlive()) {
            this.taker = null;
            this.noPhysics = false;
            return;
        }
        if (++this.flown < 0) return;
        double along = Math.min(1.0D, this.flown / (double) FLY_TICKS);
        double eased = along * along * (3.0D - 2.0D * along);
        Vec3 to = this.taker.position().add(0.0D, this.taker.isRiding() ? 1.9D : this.taker.isAwake() ? 2.3D : 0.9D, 0.0D);
        this.setPos(this.from.add(to.subtract(this.from).scale(eased)).add(0.0D, Math.sin(eased * Math.PI) * 1.1D, 0.0D));
        if (along < 1.0D) return;
        this.taker.setGold(this.taker.gold() + this.worth);
        this.taker.heal(1.0F);
        this.level().playSound(null, this.taker, SoundEvents.CHAIN_STEP, this.taker.getSoundSource(), 0.7F, 1.6F + this.random.nextFloat() * 0.3F);
        this.discard();
    }

    // ── 쓰러진 적에게서 떨어지기 ──

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        // 금고에 깔린 적은 금을 남기지 않습니다. 다 쓴 금이 그대로 돌아오지 않게 합니다.
        if (!(victim.level() instanceof ServerLevel level) || QueenVaultEntity.isCrushing()
                || !changmin.changmin_villager_turret.zombieTribe.IZombieTribe.isZombieTribe(victim)) return;
        GoldenQueenEntity queen = level.getEntitiesOfClass(GoldenQueenEntity.class, victim.getBoundingBox().inflate(QUEEN_NEAR), LivingEntity::isAlive).stream()
                .min(Comparator.comparingDouble(victim::distanceToSqr)).orElse(null);
        if (queen == null) return;
        int count = QueenConfig.GOLD_PER_KILL.get() + queen.upgrade(QueenUpgrade.GOLD) + (Foes.isBoss(victim) ? 8 : 0);
        for (int i = 0; i < count; i++) {
            QueenGoldEntity coin = at(level, victim.position().add(0.0D, victim.getBbHeight() * 0.4D, 0.0D), i % 3 == 2);
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            double out = 0.06D + level.random.nextDouble() * 0.07D;
            coin.setDeltaMovement(Math.cos(angle) * out, 0.32D, Math.sin(angle) * out);
            coin.setYRot(level.random.nextFloat() * 360.0F);
            level.addFreshEntity(coin);
        }
    }

    @Override protected void defineSynchedData() { this.entityData.define(INGOT, false); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isAttackable() { return false; }
    @Override protected MovementEmission getMovementEmission() { return MovementEmission.NONE; }
}
