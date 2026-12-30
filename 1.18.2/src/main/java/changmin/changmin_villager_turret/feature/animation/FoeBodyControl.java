package changmin.changmin_villager_turret.feature.animation;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.BodyRotationControl;

import java.util.function.BooleanSupplier;

/** 싸우는 좀비의 몸 돌리기: 공격하는 동안에는 몸이 바라보는 쪽을 향하고, 그 밖에는 바닐라처럼 돕니다. */
public class FoeBodyControl extends BodyRotationControl {

    private static final float FIGHT_STEP = 24.0F;

    private final Mob mob;
    private final BooleanSupplier facing;

    /** @param facing 지금 표적 쪽으로 몸을 돌려야 하는지 */
    public FoeBodyControl(Mob mob, BooleanSupplier facing) {
        super(mob);
        this.mob = mob;
        this.facing = facing;
    }

    @Override
    public void clientTick() {
        if (this.mob.isDeadOrDying()) return;
        if (this.facing.getAsBoolean()) {
            this.mob.yBodyRot = Mth.approachDegrees(this.mob.yBodyRot, this.mob.yHeadRot, FIGHT_STEP);
        } else {
            super.clientTick();
        }
    }
}
