package changmin.changmin_villager_turret.feature.animation;

import changmin.changmin_villager_turret.combat.carry.CarryMotion;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.BodyRotationControl;

/** 제자리에 선 터렛의 몸 돌리기: 싸울 때는 몸이 적을 바로 향하고, 한가할 때는 고개가 많이 돌아갔을 때만 따라 돕니다. */
public class TurretBodyControl extends BodyRotationControl {

    private static final float CALM_LIMIT = 45.0F;
    private static final float CALM_STEP = 5.0F;
    private static final float FIGHT_STEP = 18.0F;

    private final Mob mob;

    public TurretBodyControl(Mob mob) {
        super(mob);
        this.mob = mob;
    }

    @Override
    public void clientTick() {
        if (this.mob.isDeadOrDying() || CarryMotion.faceTravel(this.mob)) return;
        boolean fighting = this.mob.isAggressive();
        float diff = Mth.wrapDegrees(this.mob.yHeadRot - this.mob.yBodyRot);
        float over = Math.max(0.0F, Math.abs(diff) - (fighting ? 0.0F : CALM_LIMIT));
        this.mob.yBodyRot += Math.signum(diff) * Math.min(over, fighting ? FIGHT_STEP : CALM_STEP);
    }
}
