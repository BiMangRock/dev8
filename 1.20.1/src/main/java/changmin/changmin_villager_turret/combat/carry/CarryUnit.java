package changmin.changmin_villager_turret.combat.carry;

import changmin.changmin_villager_turret.api.Rallyable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;

/** 캐리 모드를 쓸 수 있는 터렛. 본문은 {@link CarryMode}에 있습니다. */
public interface CarryUnit extends Rallyable {

    @Override
    default boolean rallyTo(BlockPos pos) {
        return CarryMode.rally((PathfinderMob) this, pos);
    }

    @Override
    default void stopRally() {
        CarryMode.stopRally((PathfinderMob) this);
    }
}
