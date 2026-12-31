package changmin.changmin_villager_turret.screens.wave;

import changmin.changmin_villager_turret.feature.turret.common.TurretFriends;
import changmin.changmin_villager_turret.screens.menu.UpgradeMenu;
import changmin.changmin_villager_turret.screens.net.FriendState;
import changmin.changmin_villager_turret.screens.net.Notice;
import changmin.changmin_villager_turret.screens.net.ScreensNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/** 혼자서는 볼 수 없는 친구 쪽과 팻말을 화면에 띄웁니다. 대본에 "call changmin.changmin_villager_turret.screens.wave.FriendsShow" */
public final class FriendsShow {
    public static void run(MinecraftServer server) {
        ServerPlayer me = server.getPlayerList().getPlayers().get(0);
        if (!(me.containerMenu instanceof UpgradeMenu menu)) {
            ScreensNetwork.send(me, new Notice("pack_after_battle"));
            return;
        }
        ScreensNetwork.send(me, new FriendState(menu.containerId, "me", true,
                List.of(new TurretFriends.Person(new UUID(1, 2), "Minsu"), new TurretFriends.Person(new UUID(1, 3), "Jiwoo")),
                List.of(new TurretFriends.Person(new UUID(2, 1), "Hana"), new TurretFriends.Person(new UUID(2, 2), "Long_Name_Player"))));
    }
}
