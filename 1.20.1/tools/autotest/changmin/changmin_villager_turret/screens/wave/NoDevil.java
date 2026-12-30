package changmin.changmin_villager_turret.screens.wave;

import changmin.changmin_villager_turret.roulette.RouletteConfig;
import net.minecraft.server.MinecraftServer;

/** 웨이브 화면을 찍을 때 악마가 찾아오지 않게 합니다. 대본에 "call changmin.changmin_villager_turret.screens.wave.NoDevil" */
public final class NoDevil {
    public static void run(MinecraftServer server) {
        RouletteConfig.ENABLED.set(false);
    }
}
