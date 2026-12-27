package changmin.changmin_villager_turret.allies.gold;

import changmin.changmin_villager_turret.allies.AlliesConfig;
import changmin.changmin_villager_turret.api.WaveEvent;
import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/** 굳은 몹에서 나오는 금의 한도. 웨이브가 새로 시작하거나 5분이 지나면 다시 채워집니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
final class GoldBudget {

    private static final long REFILL_TICKS = 6000L;
    private static final Map<ResourceKey<Level>, GoldBudget> BUDGETS = new HashMap<>();

    private long since;
    private int spent;

    private GoldBudget(long since) { this.since = since; }

    /** 원하는 만큼 가운데 한도 안에서 줄 수 있는 수 */
    static int take(ServerLevel level, int wanted) {
        long now = level.getGameTime();
        GoldBudget budget = BUDGETS.computeIfAbsent(level.dimension(), key -> new GoldBudget(now));
        if (now - budget.since >= REFILL_TICKS) {
            budget.since = now;
            budget.spent = 0;
        }
        int given = Math.max(0, Math.min(wanted, AlliesConfig.GOLD_PER_WAVE.get() - budget.spent));
        budget.spent += given;
        return given;
    }

    @SubscribeEvent
    public static void onWaveStarted(WaveEvent.Started event) {
        BUDGETS.remove(event.level().dimension());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        BUDGETS.clear();
    }
}
