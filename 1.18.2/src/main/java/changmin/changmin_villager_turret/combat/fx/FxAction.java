package changmin.changmin_villager_turret.combat.fx;

import net.minecraft.server.level.ServerLevel;

/** 효과가 매 틱 하는 일. 서버에서만 불립니다. */
@FunctionalInterface
public interface FxAction {

    FxAction NONE = (fx, level) -> {};

    void tick(FxEntity fx, ServerLevel level);
}
