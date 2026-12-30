package changmin.changmin_villager_turret.util;

import net.minecraft.util.RandomSource;

import java.util.Collections;
import java.util.List;

/** 목록 섞기. 게임의 RandomSource는 Collections.shuffle에 넣을 수 없어서 따로 둡니다. */
public final class Shuffle {

    private Shuffle() {}

    public static void shuffle(List<?> list, RandomSource random) {
        for (int i = list.size(); i > 1; i--) Collections.swap(list, i - 1, random.nextInt(i));
    }
}
