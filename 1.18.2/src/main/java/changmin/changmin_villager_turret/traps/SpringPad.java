package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 용수철 발판. 밟은 적을 왔던 쪽으로 날려 보냅니다. */
public class SpringPad extends Trap {

    private static final double REACH = 0.5D;
    private static final int REST = 24;

    public SpringPad(EntityType<? extends SpringPad> type, Level level) {
        super(type, level);
    }

    @Override public TrapKind kind() { return TrapKind.SPRING; }
    @Override protected int full() { return TrapsConfig.SPRING_USES.get(); }

    @Override
    protected void watch(ServerLevel level) {
        if (stepping(REACH).stream().anyMatch(foe -> !Foes.isBoss(foe))) use(2, REST);
    }

    @Override
    protected void strike(ServerLevel level) {
        boolean flung = false;
        for (LivingEntity foe : stepping(REACH + 0.2D)) {
            if (Foes.isBoss(foe)) continue;
            // 걸어오던 쪽으로 되돌립니다. 멈춰 있었으면 보는 쪽의 반대입니다
            Vec3 came = new Vec3(foe.getX() - foe.xo, 0.0D, foe.getZ() - foe.zo);
            if (came.lengthSqr() < 1.0E-4D) came = Vec3.directionFromRotation(0.0F, foe.yBodyRot);
            hurt(foe, TrapsConfig.SPRING_DAMAGE.get());
            Foes.fling(foe, foe.position().add(came.normalize()), 1.05D, 0.85D);
            flung = true;
        }
        if (!flung) return;
        sound(SoundEvents.PISTON_EXTEND, 0.7F, 1.5F);
        sound(SoundEvents.SLIME_BLOCK_FALL, 1.2F, 1.3F);
        level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.4D, this.getZ(), 8, 0.25D, 0.1D, 0.25D, 0.05D);
        wear();
    }
}
