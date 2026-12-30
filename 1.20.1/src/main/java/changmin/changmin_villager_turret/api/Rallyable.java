package changmin.changmin_villager_turret.api;

import net.minecraft.core.BlockPos;

/** 지휘 깃발의 "모으기"를 따를 수 있는 터렛 (캐리 모드) */
public interface Rallyable {

    /**
     * 이 자리로 모이라는 명령. 서버에서만 부릅니다.
     *
     * @return 따르면 true. 고정 모드이거나 범위 밖이면 아무것도 하지 않고 false
     */
    boolean rallyTo(BlockPos pos);

    /** 깃발을 거뒀을 때. 원래 자리로 돌아갑니다. */
    void stopRally();
}
