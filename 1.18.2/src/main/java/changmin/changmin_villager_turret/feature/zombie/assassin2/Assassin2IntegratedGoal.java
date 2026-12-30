package changmin.changmin_villager_turret.feature.zombie.assassin2;

import changmin.changmin_villager_turret.feature.zombie.PathPace;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import java.util.EnumSet;

public class Assassin2IntegratedGoal extends Goal {
    private final Assassin2Entity assassin;
    private final PathPace pace;
    private int attackCooldown = 0;
    private int strafeTick = 0;
    private boolean strafeRight = true;

    public Assassin2IntegratedGoal(Assassin2Entity assassin) {
        this.assassin = assassin;
        this.pace = new PathPace(assassin, 6);
        // 이동(MOVE)과 바라보기(LOOK) 권한을 이 Goal이 독점합니다.
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return assassin.getTarget() != null && assassin.getTarget().isAlive();
    }

    @Override
    public void tick() {
        LivingEntity target = assassin.getTarget();
        if (target == null) return;

        double distSq = assassin.distanceToSqr(target);
        // 항상 타겟을 바라봅니다.
        assassin.getLookControl().setLookAt(target, 30.0F, 30.0F);

        // 1. [공격 로직]
        if (attackCooldown > 0) attackCooldown--;

        // 사거리 약 15블록 이내일 때 공격
        if (distSq < 225.0D && attackCooldown <= 0 && assassin.startAttack()) {
            // 레벨업에 따라 쿨타임 감소 (15~40틱)
            this.attackCooldown = Math.max(15, 40 - (assassin.getAssassinLevel() * 2));
        }

        // 2. [기동 및 회피 로직]
        if (distSq < 400.0D) { // 20블록 이내 전투 범위
            strafeTick++;

            // 20틱마다 좌우 이동 방향 전환 여부 결정 (30% 확률)
            if (strafeTick % 20 == 0) {
                if (assassin.getRandom().nextFloat() < 0.3) strafeRight = !strafeRight;
            }

            // 타겟을 중심으로 원을 그리는 이동 좌표 계산
            Vec3 relativePos = assassin.position().subtract(target.position()).normalize();
            // 타겟과의 거리를 10블록 정도로 유지하며 옆으로 이동(Strafing)
            Vec3 sideVec = new Vec3(-relativePos.z, 0, relativePos.x).scale(strafeRight ? 3.5 : -3.5);
            Vec3 destination = target.position().add(relativePos.scale(10.0)).add(sideVec);

            if (this.pace.ready()) assassin.getNavigation().moveTo(destination.x, destination.y, destination.z, 1.4D);

            // --- 점프 기동 ---
            // (1) 지상에서 첫 번째 점프 시도 (약 4% 확률)
            if (!assassin.isFlipping() && assassin.isOnGround() && assassin.getRandom().nextInt(25) == 0) {
                // (2) 절반은 웅크렸다가 뛰어 공중제비를 도는 이단 점프. 베는 중이면 한 번만 뜁니다.
                if (!assassin.getRandom().nextBoolean() || !assassin.startFlip()) assassin.leap();
            }
        } else {
            // 거리가 멀면 타겟에게 빠르게 접근
            if (this.pace.ready()) assassin.getNavigation().moveTo(target, 1.6D);
        }
    }

    @Override
    public void stop() {
        super.stop();
        this.strafeTick = 0;
    }
}