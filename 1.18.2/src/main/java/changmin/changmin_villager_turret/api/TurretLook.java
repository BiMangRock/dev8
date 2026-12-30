package changmin.changmin_villager_turret.api;

import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import net.minecraft.world.entity.LivingEntity;

/**
 * 터렛의 레벨에 따른 겉모습 단계. 모습만 바꾸며 능력치와 맞는 범위(히트박스)는 그대로입니다.
 * 레벨은 동기화되는 값이라 서버와 클라이언트 어디서 불러도 됩니다.
 */
public final class TurretLook {

    public static final int STAGES = 4;

    /** 2, 3, 4단계가 시작되는 레벨 */
    private static final int[] TURRET_LEVELS = {5, 10, 20};
    /** 자원 주민은 최고 레벨이 5라서 더 일찍 바뀝니다. */
    private static final int[] RESOURCE_LEVELS = {2, 3, 5};
    private static final float[] BODY_SCALES = {1.0F, 1.07F, 1.15F, 1.25F};

    private TurretLook() {}

    /** 1~4. 터렛이 아니면 1 */
    public static int stage(LivingEntity entity) {
        if (entity instanceof AbstractTurretEntity turret) return turret.hasLevelLooks() ? stageAt(turret.getTurretLevel(), TURRET_LEVELS) : 1;
        if (entity instanceof AbstractResourceVillagerEntity villager) return stageAt(villager.getTurretLevel(), RESOURCE_LEVELS);
        return 1;
    }

    /** 발밑을 기준으로 한 몸집 배율(1~1.25). 터렛이 아니면 1 */
    public static float scale(LivingEntity entity) {
        return BODY_SCALES[stage(entity) - 1];
    }

    /** 보통 터렛이 이 레벨이 되는 순간 모습이 바뀌는지 */
    public static boolean changesAt(int level) {
        return stageAt(level, TURRET_LEVELS) != stageAt(level - 1, TURRET_LEVELS);
    }

    private static int stageAt(int level, int[] starts) {
        int stage = 1;
        for (int start : starts) if (level >= start) stage++;
        return stage;
    }
}
