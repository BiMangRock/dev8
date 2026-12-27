package changmin.changmin_villager_turret.api;

import net.minecraft.world.entity.Entity;

/** 웨이브 좀비에 붙는 표시 */
public final class WaveMobs {

    private static final String NOT_COUNTED = "cvt_not_counted";

    private WaveMobs() {}

    /** 녹지 않게 언 좀비처럼, 살아 있지만 잡은 것으로 쳐서 "남은 좀비"에 세지 않습니다. */
    public static void setNotCounted(Entity mob, boolean value) {
        mob.getPersistentData().putBoolean(NOT_COUNTED, value);
    }

    public static boolean isNotCounted(Entity mob) {
        return mob.getPersistentData().getBoolean(NOT_COUNTED);
    }
}
