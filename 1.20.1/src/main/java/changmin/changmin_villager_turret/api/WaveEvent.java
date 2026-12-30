package changmin.changmin_villager_turret.api;

import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.eventbus.api.Event;

/**
 * 웨이브의 시작과 끝. MinecraftForge.EVENT_BUS 로, 서버에서만 나갑니다.
 * 자원 수확 주민 하나가 웨이브 하나를 맡습니다.
 */
public abstract class WaveEvent extends Event {

    private final AbstractResourceVillagerEntity villager;
    private final int number;
    private final int stage;
    private final boolean early;

    protected WaveEvent(AbstractResourceVillagerEntity villager, int number, int stage, boolean early) {
        this.villager = villager;
        this.number = number;
        this.stage = stage;
        this.early = early;
    }

    public AbstractResourceVillagerEntity villager() { return this.villager; }
    public ServerLevel level() { return (ServerLevel) this.villager.level(); }
    /** 이 주민의 몇 번째 웨이브인지 (1부터) */
    public int number() { return this.number; }
    /** 단계 1~5 (5는 끝없이 반복) */
    public int stage() { return this.stage; }
    /** 시작 발판으로 일찍 시작한 웨이브인지 */
    public boolean early() { return this.early; }

    public static class Started extends WaveEvent {
        public Started(AbstractResourceVillagerEntity villager, int number, int stage, boolean early) {
            super(villager, number, stage, early);
        }
    }

    public static class Ended extends WaveEvent {
        private final boolean cleared;
        private final boolean flawless;
        private final int streak;
        private final boolean golden;

        public Ended(AbstractResourceVillagerEntity villager, int number, int stage, boolean early,
                     boolean cleared, boolean flawless, int streak, boolean golden) {
            super(villager, number, stage, early);
            this.cleared = cleared;
            this.flawless = flawless;
            this.streak = streak;
            this.golden = golden;
        }

        /** 남은 좀비가 3마리 이하로 끝났는지 */
        public boolean cleared() { return this.cleared; }
        /** 터렛을 하나도 잃지 않았는지 */
        public boolean flawless() { return this.flawless; }
        /** 이번까지 이어서 깬 횟수 (못 깨면 0) */
        public int streak() { return this.streak; }
        /** 황금 변이였는지 */
        public boolean golden() { return this.golden; }
    }
}
