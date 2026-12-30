package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;

/** 경사에서 굴러 나온 바위. 길을 따라 곧게 구르며 부딪힌 적을 날려 보냅니다. 위치는 바위의 한가운데입니다. */
public class TrapBoulderEntity extends Entity {

    public static final double RADIUS = 0.67D;
    /** 경사 위에서 시작하는 자리(앞쪽이 +) */
    public static final double START = -0.44D;
    private static final double SLOPE = 0.445D;
    private static final double SPEED = 5.2D / 20.0D;

    @Nullable
    private Entity credit;
    private double power = 1.0D;
    private double gone;
    /** 구르는 땅의 높이 */
    private double ground;
    private final Set<Integer> struck = new HashSet<>();

    // 화면: 구른 각도(라디안)
    private double turn;
    private double turnBefore;

    public TrapBoulderEntity(EntityType<? extends TrapBoulderEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** 경사의 한가운데에서 앞으로 s만큼 간 자리에서 바위 한가운데의 높이 */
    public static double height(double s) {
        return Math.max(RADIUS, 0.69D - SLOPE * s + RADIUS * 1.095D);
    }

    static void roll(Trap ramp) {
        TrapBoulderEntity boulder = new TrapBoulderEntity(TrapsEntities.BOULDER.get(), ramp.level());
        Vec3 at = ramp.position().add(Vec3.directionFromRotation(0.0F, ramp.getYRot()).scale(START));
        boulder.credit = ramp.credit();
        boulder.power = ramp.power;
        boulder.ground = ramp.getY();
        boulder.moveTo(at.x, ramp.getY() + height(START), at.z, ramp.getYRot(), 0.0F);
        ramp.level().addFreshEntity(boulder);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            this.turnBefore = this.turn;
            this.turn += Math.hypot(this.getX() - this.xo, this.getZ() - this.zo) / RADIUS;
            return;
        }
        double t = this.tickCount / 20.0D;
        double step = Math.min(SPEED, 2.875D * 2.0D * t / 20.0D);
        this.gone += step;
        Vec3 way = Vec3.directionFromRotation(0.0F, this.getYRot());
        Vec3 next = this.position().add(way.scale(step));
        double s = START + this.gone;
        if (s > 1.4D && !follow(next.add(way.scale(RADIUS * 0.8D)), next) || this.gone > TrapsConfig.BOULDER_REACH.get()) {
            shatter(level);
            return;
        }
        this.setPos(next.x, this.ground + height(s), next.z);
        if (this.tickCount % 6 == 0) this.playSound(SoundEvents.STONE_STEP, 1.2F, 0.55F);
        if (s > 1.2D) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(BlockPos.containing(next.x, this.ground - 0.2D, next.z))), next.x, this.ground + 0.1D, next.z, 4, 0.35D, 0.05D, 0.35D, 0.05D);
        for (LivingEntity foe : Foes.around(level, new Vec3(next.x, this.ground, next.z), RADIUS + 0.35D, 1.8D, true)) {
            if (!this.struck.add(foe.getId())) continue;
            Foes.hurt(foe, this, this.credit, TrapsConfig.BOULDER_DAMAGE.get() * this.power);
            this.playSound(SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, 0.6F, 0.7F);
            if (Foes.isBoss(foe)) {
                shatter(level);
                return;
            }
            Vec3 side = new Vec3(-way.z, 0.0D, way.x).scale(this.random.nextBoolean() ? 0.9D : -0.9D);
            Foes.fling(foe, foe.position().subtract(way).subtract(side), 0.8D, 0.5D);
        }
    }

    /** 땅의 높낮이를 따라갑니다. 한 칸보다 높은 벽에 부딪히면 false */
    private boolean follow(Vec3 front, Vec3 at) {
        if (blocked(front, 0.3D)) {
            if (blocked(front, 1.3D)) return false;
            this.ground = Math.floor(this.ground + 1.01D);
        } else if (!blocked(at, -0.1D)) this.ground -= 0.35D;
        else this.ground = Math.ceil(this.ground - 0.55D);
        return this.ground > this.level().getMinBuildHeight();
    }

    private boolean blocked(Vec3 at, double up) {
        BlockPos pos = BlockPos.containing(at.x, this.ground + up, at.z);
        return !this.level().getBlockState(pos).getCollisionShape(this.level(), pos).isEmpty();
    }

    private void shatter(ServerLevel level) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), this.getX(), this.getY(), this.getZ(), 70, 0.45D, 0.45D, 0.45D, 0.12D);
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY(), this.getZ(), 12, 0.4D, 0.3D, 0.4D, 0.03D);
        this.playSound(SoundEvents.BASALT_BREAK, 2.0F, 0.6F);
        this.discard();
    }

    public double turn(float partialTick) {
        return Mth.lerp(partialTick, this.turnBefore, this.turn);
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isAttackable() { return false; }
}
