package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** 폭탄 통. 적이 다가오면 심지가 타고 터집니다. 땅과 터렛은 다치지 않습니다. */
public class BombBarrel extends Trap {

    private static final double NOTICE = 1.9D;
    private static final int FUSE = 36;

    public BombBarrel(EntityType<? extends BombBarrel> type, Level level) {
        super(type, level);
    }

    @Override public TrapKind kind() { return TrapKind.BARREL; }
    @Override protected int full() { return 1; }
    @Override protected boolean canPack() { return !isResting(); }

    @Override
    protected void watch(ServerLevel level) {
        if (Foes.around(level, this.position(), NOTICE, 2.0D, true).isEmpty()) return;
        use(FUSE, FUSE + 100);
        sound(SoundEvents.TNT_PRIMED, 1.0F, 1.0F);
    }

    @Override
    protected void strike(ServerLevel level) {
        double radius = TrapsConfig.BARREL_RADIUS.get();
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 0.8D, this.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.8D, this.getZ(), 26, 1.1D, 0.7D, 1.1D, 0.03D);
        level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.6D, this.getZ(), 40, 0.5D, 0.4D, 0.5D, 0.16D);
        sound(SoundEvents.GENERIC_EXPLODE, 2.0F, 0.9F);
        for (LivingEntity foe : Foes.around(level, this.position(), radius, 3.5D, true)) {
            double far = Math.min(1.0D, foe.position().subtract(this.position()).horizontalDistance() / radius);
            hurt(foe, TrapsConfig.BARREL_DAMAGE.get() * (1.0D - far * 0.5D));
            if (!Foes.isBoss(foe)) Foes.fling(foe, this.position(), 0.75D - far * 0.3D, 0.5D);
        }
        this.discard();
    }

    @Override
    protected void show() {
        double burnt = sinceUse(0.0F) / FUSE;
        if (burnt > 1.0D) return;
        double y = this.getY() + 1.2D - burnt * 0.15D;
        for (int i = 0; i < 2; i++) this.level().addParticle(ParticleTypes.SMALL_FLAME, this.getX() + 0.12D, y, this.getZ(), (this.random.nextDouble() - 0.5D) * 0.06D, 0.04D, (this.random.nextDouble() - 0.5D) * 0.06D);
        this.level().addParticle(ParticleTypes.SMOKE, this.getX() + 0.12D, y + 0.1D, this.getZ(), 0.0D, 0.03D, 0.0D);
    }
}
