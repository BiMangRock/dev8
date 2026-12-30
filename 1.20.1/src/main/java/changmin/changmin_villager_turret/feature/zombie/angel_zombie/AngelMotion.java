package changmin.changmin_villager_turret.feature.zombie.angel_zombie;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.control.BodyRotationControl;

/** 엔젤 좀비와 분노한 천사 좀비가 함께 쓰는 몸놀림 */
public final class AngelMotion {

    /** 쓰러지는 도안은 0.4초쯤 허우적거리다가 1초에 땅에 닿습니다. */
    private static final int FALL_START = 8;

    private AngelMotion() {}

    /** 날아가는 동작을 할 만큼 움직이는지. 경계에서 두 동작이 번갈아 나오지 않게 켜질 때와 꺼질 때를 다르게 봅니다. */
    public static boolean isTravelling(Mob angel, boolean already) {
        return angel.walkAnimation.speed() > (already ? 0.2F : 0.45F);
    }

    /** 쓰러진 천사는 땅으로 떨어집니다. 살아 있으면 아무것도 하지 않고 false */
    public static boolean fallDead(Mob angel) {
        if (!angel.isDeadOrDying()) return false;
        if (angel.isEffectiveAi()) {
            double down = angel.deathTime < FALL_START ? angel.getDeltaMovement().y * 0.6D : angel.getDeltaMovement().y - 0.08D;
            angel.setDeltaMovement(angel.getDeltaMovement().x * 0.85D, down, angel.getDeltaMovement().z * 0.85D);
            angel.move(MoverType.SELF, angel.getDeltaMovement());
        }
        return true;
    }

    /** 싸울 때는 몸이 적을 바로 향합니다. 충격파가 내민 손에서 나가게 하기 위해서입니다. */
    public static class Body extends BodyRotationControl {

        private static final float STEP = 18.0F;
        private final Mob angel;

        public Body(Mob angel) {
            super(angel);
            this.angel = angel;
        }

        @Override
        public void clientTick() {
            if (this.angel.isDeadOrDying()) return;
            if (!this.angel.isAggressive()) {
                super.clientTick();
                return;
            }
            this.angel.yBodyRot += Mth.clamp(Mth.wrapDegrees(this.angel.yHeadRot - this.angel.yBodyRot), -STEP, STEP);
        }
    }
}
