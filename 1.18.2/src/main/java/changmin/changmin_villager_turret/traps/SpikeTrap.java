package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** 가시 바닥. 밟은 적을 찌르고, 정해진 횟수를 찌르면 부서집니다. */
public class SpikeTrap extends Trap {

    private static final double REACH = 0.55D;
    private static final int REST = 32;

    public SpikeTrap(EntityType<? extends SpikeTrap> type, Level level) {
        super(type, level);
    }

    @Override public TrapKind kind() { return TrapKind.SPIKE; }
    @Override protected int full() { return TrapsConfig.SPIKE_USES.get(); }

    @Override
    protected void watch(ServerLevel level) {
        if (!stepping(REACH).isEmpty()) use(1, REST);
    }

    @Override
    protected void strike(ServerLevel level) {
        sound(SoundEvents.TRIDENT_HIT, 0.8F, 1.1F);
        for (LivingEntity foe : stepping(REACH)) {
            hurt(foe, TrapsConfig.SPIKE_DAMAGE.get());
            foe.setDeltaMovement(foe.getDeltaMovement().x * 0.2D, Foes.isBoss(foe) ? 0.0D : 0.22D, foe.getDeltaMovement().z * 0.2D);
            foe.hurtMarked = true;
        }
        wear();
    }
}
