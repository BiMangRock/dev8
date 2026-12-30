package changmin.changmin_villager_turret.mounts;

import changmin.changmin_villager_turret.feature.animation.UnitAction;

/**
 * 탈것 두 가지.
 *
 * 앉는 자리(offsetY, offsetZ)는 도안의 seat 뼈에서 영웅의 발밑까지의 거리(16칸 = 1블록)이고,
 * rise는 탔을 때 영웅의 발밑이 땅에서 떠 있는 높이(블록)입니다.
 */
public enum MountKind {
    WHITE_STAG("white_stag", -8.6D, 0.6D, 0.93F, 0.38D),
    FLAME_HORSE("flame_horse", -9.0D, 0.4D, 1.16F, 0.62D);

    public static final double RAM_SECONDS = 1.1D;
    public static final double APPEAR_SECONDS = 1.4D;

    public final String id;
    public final double offsetY;
    public final double offsetZ;
    public final float rise;
    /** 타고 들이받는 영웅의 동작. 놓는 순간이 뿔이나 가슴이 적에게 닿는 때입니다. */
    public final UnitAction ram;

    MountKind(String id, double offsetY, double offsetZ, float rise, double hitSeconds) {
        this.id = id;
        this.offsetY = offsetY;
        this.offsetZ = offsetZ;
        this.rise = rise;
        this.ram = new UnitAction("ride_ram", RAM_SECONDS, hitSeconds);
    }
}
