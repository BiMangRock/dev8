package changmin.changmin_villager_turret.queen;

import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

/** 여왕이 던진 것. 금화와 금괴는 적에게 맞고 다음 적으로 두 번 더 튕기고, 돈주머니는 적을 매수합니다. */
public class QueenShotEntity extends Entity {

    public static final int COIN = 0;
    public static final int INGOT = 1;
    public static final int PURSE = 2;

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(QueenShotEntity.class, EntityDataSerializers.INT);
    private static final double BOUNCE_RANGE = 5.0D;
    /** 한 틱에 가는 거리(칸) */
    private static final double SPEED = 0.62D;
    private static final int FALL_TICKS = 12;

    @Nullable
    private GoldenQueenEntity queen;
    @Nullable
    private LivingEntity target;
    private Vec3 from = Vec3.ZERO;
    private Vec3 to = Vec3.ZERO;
    private double side;
    private int wait;
    private int flown;
    private int length;
    private int bounces;
    private int falling = -1;
    private final Set<LivingEntity> touched = new HashSet<>();

    public QueenShotEntity(EntityType<? extends QueenShotEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static QueenShotEntity coin(GoldenQueenEntity queen, Vec3 from, LivingEntity target, boolean ingot, double side, int wait) {
        QueenShotEntity shot = make(queen, from, target, ingot ? INGOT : COIN);
        shot.bounces = 2;
        shot.side = side;
        shot.wait = wait;
        return shot;
    }

    static QueenShotEntity purse(GoldenQueenEntity queen, Vec3 from, LivingEntity target) {
        return make(queen, from, target, PURSE);
    }

    private static QueenShotEntity make(GoldenQueenEntity queen, Vec3 from, LivingEntity target, int kind) {
        QueenShotEntity shot = new QueenShotEntity(QueenEntities.SHOT.get(), queen.level());
        shot.entityData.set(KIND, kind);
        shot.queen = queen;
        shot.setPos(from);
        shot.aim(target);
        return shot;
    }

    public int kind() { return this.entityData.get(KIND); }

    private void aim(LivingEntity target) {
        this.target = target;
        this.from = this.position();
        this.to = chest(target);
        this.flown = 0;
        double distance = this.from.distanceTo(this.to);
        this.length = kind() == PURSE ? 11 : Math.max(4, Math.min(12, (int) Math.round(distance / SPEED)));
    }

    private static Vec3 chest(LivingEntity target) {
        return target.position().add(0.0D, target.getBbHeight() * 0.6D, 0.0D);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel server)) return;
        if (this.queen == null || this.tickCount > 120) {
            this.discard();
            return;
        }
        if (this.falling >= 0) {
            Vec3 speed = this.getDeltaMovement().add(0.0D, -0.05D, 0.0D);
            this.setDeltaMovement(speed);
            this.setPos(this.position().add(speed));
            if (++this.falling > FALL_TICKS) this.discard();
            return;
        }
        if (this.wait > 0) {
            this.wait--;
            return;
        }
        if (this.target != null && this.target.isAlive()) this.to = chest(this.target);
        double along = Math.min(1.0D, ++this.flown / (double) this.length);
        Vec3 way = this.to.subtract(this.from);
        double arc = Math.sin(along * Math.PI);
        double flat = Math.max(0.01D, QueenBrain.horizontal(way));
        double height = kind() == PURSE ? 1.6D : 0.35D + flat * 0.05D;
        this.setPos(this.from.add(way.scale(along)).add(-way.z / flat * this.side * arc, arc * height, way.x / flat * this.side * arc));
        if (along >= 1.0D) arrive(server);
    }

    private void arrive(ServerLevel server) {
        LivingEntity victim = this.target;
        if (victim == null || !victim.isAlive() || !Foes.isEnemy(victim)) {
            fall();
            return;
        }
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()),
                this.getX(), this.getY(), this.getZ(), kind() == PURSE ? 24 : 6, 0.1D, 0.1D, 0.1D, 0.15D);
        if (kind() == PURSE) {
            BribedEntity.bribe(server, this.queen, victim);
            this.discard();
            return;
        }
        this.touched.add(victim);
        Foes.hurt(victim, this, this.queen, this.queen.tossDamage() * (kind() == INGOT ? 1.4D : 1.0D));
        this.playSound(HeroSounds.QUEEN_HIT.get(), 0.9F, 1.0F);
        LivingEntity next = this.bounces-- > 0 ? next(server, victim) : null;
        if (next == null) fall();
        else aim(next);
    }

    /** 아직 맞지 않은 가까운 적을 먼저 고릅니다. */
    @Nullable
    private LivingEntity next(ServerLevel server, LivingEntity last) {
        return Foes.around(server, last.position().add(0.0D, -1.0D, 0.0D), BOUNCE_RANGE, 5.0D, true).stream()
                .filter(foe -> foe != last && last.hasLineOfSight(foe))
                .min(Comparator.<LivingEntity>comparingInt(foe -> this.touched.contains(foe) ? 1 : 0).thenComparingDouble(last::distanceToSqr)).orElse(null);
    }

    private void fall() {
        this.falling = 0;
        this.setDeltaMovement((this.random.nextDouble() - 0.5D) * 0.2D, 0.25D, (this.random.nextDouble() - 0.5D) * 0.2D);
    }

    @Override protected void defineSynchedData() { this.entityData.define(KIND, COIN); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isAttackable() { return false; }
}
