package changmin.changmin_villager_turret.feature.zombie;

import net.minecraft.world.entity.Mob;

/**
 * 길을 다시 찾을 때인지 알려 줍니다. 맴도는 좀비는 갈 곳이 계속 바뀌어서, 그대로 두면 거의 2틱마다 길을 새로 찾습니다.
 */
public final class PathPace {

    private final Mob mob;
    private final int interval;
    private int last;

    /** @param interval 가고 있는 동안 길을 다시 찾는 간격(틱). 빠른 몹일수록 짧아야 움직임이 그대로입니다. */
    public PathPace(Mob mob, int interval) {
        this.mob = mob;
        this.interval = interval;
    }

    /** 지금 길을 찾아도 되면 true. 그때부터 다시 셉니다. 다 왔으면 멈칫하지 않게 바로 다시 찾습니다. */
    public boolean ready() {
        if (this.mob.tickCount - this.last < this.interval && !this.mob.getNavigation().isDone()) return false;
        this.last = this.mob.tickCount;
        return true;
    }
}
