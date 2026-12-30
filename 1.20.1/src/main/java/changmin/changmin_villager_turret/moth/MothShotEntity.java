package changmin.changmin_villager_turret.moth;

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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;

/** 빛나방. 작은 나방은 적을 쫓아가 맞고, 큰 나방은 곧게 날며 지나간 적을 모두 꿰뚫습니다. */
public class MothShotEntity extends Entity {

    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(MothShotEntity.class, EntityDataSerializers.FLOAT);
    private static final double SPEED = 0.55D;
    private static final double BIG_SPEED = 0.95D;
    private static final int BIG_TICKS = 17;
    private static final double BIG_REACH = 1.7D;
    static final float SMALL_SIZE = 1.3F;
    static final float BIG_SIZE = 4.6F;

    @Nullable
    private MothWitchEntity witch;
    @Nullable
    private LivingEntity target;
    /** 큰 나방이 가는 쪽. 작은 나방이면 null */
    @Nullable
    private Vec3 way;
    private Vec3 from = Vec3.ZERO;
    private Vec3 to = Vec3.ZERO;
    private double side;
    private double damage;
    private int flown;
    private int length = 1;
    private final Set<LivingEntity> touched = new HashSet<>();

    public MothShotEntity(EntityType<? extends MothShotEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static void small(MothWitchEntity witch, Vec3 from, LivingEntity target, double side) {
        MothShotEntity moth = make(witch, from, SMALL_SIZE, witch.mothDamage());
        moth.target = target;
        moth.side = side;
        moth.to = chest(target);
        moth.length = Math.max(6, Math.min(24, (int) Math.round(from.distanceTo(moth.to) / SPEED)));
        witch.level().addFreshEntity(moth);
    }

    static void big(MothWitchEntity witch, Vec3 from, Vec3 way) {
        MothShotEntity moth = make(witch, from, BIG_SIZE, witch.mothDamage() * MothConfig.BIG_MOTH_DAMAGE.get());
        moth.way = way.normalize().scale(BIG_SPEED);
        witch.level().addFreshEntity(moth);
    }

    private static MothShotEntity make(MothWitchEntity witch, Vec3 from, float size, double damage) {
        MothShotEntity moth = new MothShotEntity(MothEntities.SHOT.get(), witch.level());
        moth.witch = witch;
        moth.from = from;
        moth.damage = damage;
        moth.entityData.set(SIZE, size);
        moth.setPos(from);
        return moth;
    }

    public float size() { return this.entityData.get(SIZE); }

    static Vec3 chest(LivingEntity target) {
        return target.position().add(0.0D, target.getBbHeight() * 0.6D, 0.0D);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            boolean big = size() > 2.0F;
            for (int i = 0; i < (big ? 4 : 1); i++) {
                this.level().addParticle(i % 2 == this.tickCount % 2 ? MothDust.GOLD.get() : MothDust.LILAC.get(), getX() + this.random.nextGaussian() * size() * 0.15D,
                        getY() + this.random.nextGaussian() * 0.1D, getZ() + this.random.nextGaussian() * size() * 0.15D, 0.0D, 0.0D, 0.0D);
            }
            return;
        }
        if (this.witch == null) this.discard();
        else if (this.way != null) sweep((ServerLevel) this.level());
        else chase((ServerLevel) this.level());
    }

    private void chase(ServerLevel level) {
        if (this.target != null && this.target.isAlive()) this.to = chest(this.target);
        double along = Math.min(1.0D, ++this.flown / (double) this.length);
        Vec3 line = this.to.subtract(this.from);
        double flat = Math.max(0.01D, line.horizontalDistance()), arc = Math.sin(along * Math.PI);
        this.setPos(this.from.add(line.scale(along)).add(-line.z / flat * this.side * arc, arc * 0.7D + Math.sin(along * 14.0D) * 0.12D * arc, line.x / flat * this.side * arc));
        if (along < 1.0D) return;
        if (this.target != null && Foes.isEnemy(this.target)) {
            Foes.hurt(this.target, this, this.witch, this.damage);
            MothChainEntity.echo(this.target);
            this.playSound(SoundEvents.AMETHYST_BLOCK_HIT, 0.8F, 1.7F);
        }
        MothDust.burst(level, this.position(), 12, 0.2D);
        this.discard();
    }

    private void sweep(ServerLevel level) {
        Vec3 next = this.position().add(this.way);
        boolean blocked = level.clip(new ClipContext(this.position(), next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
        this.setPos(next);
        for (LivingEntity foe : Foes.around(level, next.add(0.0D, -1.6D, 0.0D), BIG_REACH, 3.2D, true)) {
            if (!this.touched.add(foe)) continue;
            Foes.hurt(foe, this, this.witch, this.damage);
            MothChainEntity.echo(foe);
            if (!Foes.isBoss(foe) && !MothChainEntity.isBound(foe)) Foes.fling(foe, next.subtract(this.way.scale(2.0D)), 0.3D, 0.2D);
            MothDust.burst(level, chest(foe), 16, 0.3D);
            this.playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 1.0F, 1.2F);
        }
        if (++this.flown < BIG_TICKS && !blocked) return;
        MothDust.burst(level, next, 40, 0.6D);
        this.discard();
    }

    @Override protected void defineSynchedData() { this.entityData.define(SIZE, SMALL_SIZE); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isAttackable() { return false; }
}
