package changmin.changmin_villager_turret.feature.animation;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;

/** 한가할 때만 가까운 플레이어를 바라봅니다. (싸우는 중에 플레이어 쪽으로 고개가 돌아가지 않게) */
public class CalmLookAtPlayerGoal extends LookAtPlayerGoal {

    public CalmLookAtPlayerGoal(Mob mob, float range) {
        super(mob, Player.class, range);
    }

    @Override
    public boolean canUse() {
        return !this.mob.isAggressive() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return !this.mob.isAggressive() && super.canContinueToUse();
    }
}
