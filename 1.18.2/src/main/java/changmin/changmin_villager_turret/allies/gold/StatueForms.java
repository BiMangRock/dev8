package changmin.changmin_villager_turret.allies.gold;

import java.util.function.Consumer;

/** 조각상이 화면 쪽에 나타난 순간을 알립니다. 서버에는 듣는 쪽이 없습니다. */
public final class StatueForms {

    private static Consumer<GoldenStatueEntity> listener = statue -> {};

    private StatueForms() {}

    public static void listen(Consumer<GoldenStatueEntity> onSpawned) { listener = onSpawned; }

    static void onSpawned(GoldenStatueEntity statue) { listener.accept(statue); }
}
