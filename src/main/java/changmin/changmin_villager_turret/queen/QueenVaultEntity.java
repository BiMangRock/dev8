package changmin.changmin_villager_turret.queen;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/** 하늘에서 떨어지는 황금 금고. 땅에 닿을 때 깔린 적이 크게 다치고, 문이 열려 금화가 쏟아진 뒤 사라집니다. */
public class QueenVaultEntity extends Entity {

    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(QueenVaultEntity.class, EntityDataSerializers.FLOAT);
    private static final int LAND_TICKS = 8;
    private static final int OPEN_TICKS = 24;
    private static final int LIFE_TICKS = 70;
    private static final double RADIUS = 74.0D / 32.0D;
    /** 금고에 깔려 쓰러지는 중인지. 그런 적은 금을 떨어뜨리지 않습니다. */
    private static boolean crushing;

    @Nullable
    private GoldenQueenEntity queen;
    private double damage;

    public QueenVaultEntity(EntityType<? extends QueenVaultEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    static QueenVaultEntity over(GoldenQueenEntity queen, Vec3 at, float size, double damage) {
        QueenVaultEntity vault = new QueenVaultEntity(QueenEntities.VAULT.get(), queen.level);
        vault.queen = queen;
        vault.damage = damage;
        vault.entityData.set(SIZE, size);
        vault.moveTo(at.x, at.y, at.z, queen.yBodyRot + 180.0F + 25.0F, 0.0F);
        return vault;
    }

    static boolean isCrushing() { return crushing; }
    public float size() { return this.entityData.get(SIZE); }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level instanceof ServerLevel server)) return;
        if (this.tickCount == LAND_TICKS) land(server);
        if (this.tickCount == OPEN_TICKS) {
            this.playSound(SoundEvents.IRON_DOOR_OPEN, 1.4F, 0.7F);
            this.playSound(SoundEvents.CHAIN_FALL, 1.6F, 1.5F);
        }
        if (this.tickCount >= LIFE_TICKS) this.discard();
    }

    private void land(ServerLevel server) {
        this.playSound(SoundEvents.ANVIL_LAND, 1.6F, 0.55F);
        this.playSound(SoundEvents.GENERIC_EXPLODE, 0.7F, 1.3F);
        double radius = RADIUS * size();
        BlockState ground = server.getBlockState(new net.minecraft.core.BlockPos(this.getX(), this.getY() - 0.3D, this.getZ()));
        if (ground.isAir()) ground = Blocks.GOLD_BLOCK.defaultBlockState();
        for (int i = 0; i < 28; i++) {
            double angle = i * Math.PI * 2.0D / 28.0D;
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, i % 2 == 0 ? ground : Blocks.GOLD_BLOCK.defaultBlockState()),
                    this.getX() + Math.cos(angle) * radius * 0.8D, this.getY() + 0.15D, this.getZ() + Math.sin(angle) * radius * 0.8D, 3, 0.15D, 0.1D, 0.15D, 0.2D);
        }
        crushing = true;
        try {
            for (LivingEntity foe : Foes.around(server, this.position(), radius, 4.0D, true)) {
                Foes.hurt(foe, this, this.queen, this.damage);
                if (foe.isAlive() && !Foes.isBoss(foe)) Foes.fling(foe, this.position(), 0.5D, 0.35D);
            }
        } finally {
            crushing = false;
        }
    }

    @Override public AABB getBoundingBoxForCulling() { return this.getBoundingBox().inflate(4.0D, 12.0D, 4.0D); }
    @Override protected void defineSynchedData() { this.entityData.define(SIZE, 1.0F); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public Packet<?> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isAttackable() { return false; }
}
