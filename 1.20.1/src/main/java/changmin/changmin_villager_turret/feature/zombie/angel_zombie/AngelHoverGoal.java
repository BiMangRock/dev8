package changmin.changmin_villager_turret.feature.zombie.angel_zombie;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.function.Supplier;

/** 싸울 상대가 없을 때도 땅에 내려오지 않고, 주인의 머리 위를 천천히 돕니다. 주인이 없으면 그 자리의 공중을 돕니다. */
public class AngelHoverGoal extends Goal {

    private static final double LEADER_HEIGHT = 5.0D;
    private static final double GROUND_HEIGHT = 4.0D;
    private static final double RADIUS = 4.0D;
    private static final double TURN_PER_TICK = 0.02D;
    private static final double MAX_SPEED = 0.2D;
    /** 여럿이 겹치지 않게 벌려 놓는 각도 */
    private static final double SPREAD = Math.toRadians(137.5D);

    private final Mob angel;
    private final Supplier<LivingEntity> leader;
    private Vec3 home = Vec3.ZERO;

    public AngelHoverGoal(Mob angel, Supplier<LivingEntity> leader) {
        this.angel = angel;
        this.leader = leader;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.angel.getTarget() == null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.angel.getNavigation().stop();
        this.home = this.angel.position();
    }

    @Override
    public void tick() {
        LivingEntity master = this.leader.get();
        boolean led = master != null && master.isAlive();
        Vec3 center = led ? master.position() : this.home;
        double height = led ? master.getY() + LEADER_HEIGHT : this.groundBelow() + GROUND_HEIGHT;
        double turn = this.angel.tickCount * TURN_PER_TICK + this.angel.getId() * SPREAD;
        Vec3 spot = new Vec3(center.x + Math.cos(turn) * RADIUS,
                height + Math.sin(turn * 3.0D) * 0.4D,
                center.z + Math.sin(turn) * RADIUS);

        Vec3 wanted = spot.subtract(this.angel.position()).scale(0.08D);
        if (wanted.length() > MAX_SPEED) wanted = wanted.normalize().scale(MAX_SPEED);
        Vec3 now = this.angel.getDeltaMovement();
        this.angel.setDeltaMovement(now.add(wanted.subtract(now).scale(0.2D)));

        if (now.horizontalDistanceSqr() > 1.0E-4D) {
            float heading = (float) (Mth.atan2(now.z, now.x) * Mth.RAD_TO_DEG) - 90.0F;
            this.angel.setYRot(Mth.rotLerp(0.15F, this.angel.getYRot(), heading));
        }
    }

    /** 발밑의 땅 높이. 아래가 깊은 구덩이면 지금 높이를 지킵니다. */
    private double groundBelow() {
        BlockPos pos = this.angel.blockPosition();
        for (int down = 0; down <= 12; down++) {
            BlockPos below = pos.below(down);
            if (!this.angel.level().getBlockState(below).getCollisionShape(this.angel.level(), below).isEmpty()
                    || !this.angel.level().getFluidState(below).isEmpty()) return below.getY() + 1.0D;
        }
        return this.angel.getY() - GROUND_HEIGHT;
    }
}
