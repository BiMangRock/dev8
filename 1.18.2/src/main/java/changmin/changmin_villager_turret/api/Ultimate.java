package changmin.changmin_villager_turret.api;

import net.minecraft.util.Mth;

/**
 * 영웅의 궁극기가 얼마나 찼는지.
 *
 * @param left  다시 쓸 수 있을 때까지 남은 틱. 0 이하면 준비됨
 * @param total 쓰고 나서 기다리는 틱
 * @param level 이 레벨에 배웁니다
 * @param name  이름의 언어 키 끝부분 (changmin_villager_turret.ultimate.*)
 */
public record Ultimate(int left, int total, int level, String name) {

    public Ultimate {
        total = Math.max(1, total);
        left = Mth.clamp(left, 0, total);
    }
}
