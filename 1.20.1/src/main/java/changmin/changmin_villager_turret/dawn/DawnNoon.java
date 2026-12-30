package changmin.changmin_villager_turret.dawn;

import net.minecraft.world.entity.Entity;

/** 하루해의 한낮. 햇볕을 받은 터렛은 잠시 더 빨리 쏩니다. */
public final class DawnNoon {

    private static final String UNTIL = "cvt_dawn_noon";

    private DawnNoon() {}

    static void shine(Entity turret, int ticks) {
        turret.getPersistentData().putLong(UNTIL, turret.level().getGameTime() + ticks);
    }

    /** 이 터렛이 쏘는 빠르기의 배수 */
    public static double speed(Entity turret) {
        return turret.getPersistentData().getLong(UNTIL) > turret.level().getGameTime() ? DawnConfig.NOON_SPEED.get() : 1.0D;
    }
}
