package changmin.changmin_villager_turret.dare.client;

import changmin.changmin_villager_turret.dare.abyss.client.AbyssScreen;
import changmin.changmin_villager_turret.dare.abyss.client.AbyssView;
import changmin.changmin_villager_turret.dare.backroom.client.BackroomScreen;
import changmin.changmin_villager_turret.dare.devil.client.DuelHud;
import changmin.changmin_villager_turret.dare.net.DareNews;
import changmin.changmin_villager_turret.dare.vow.client.VowScreen;
import net.minecraft.nbt.CompoundTag;

/** 서버의 소식을 알맞은 창과 화면 표시로 나눠 보냅니다. */
public final class DareScreens {

    private DareScreens() {}

    public static void receive(DareNews message) {
        CompoundTag data = message.data();
        switch (message.topic()) {
            case ABYSS -> AbyssView.receive(data);
            case GATE -> AbyssScreen.gate(data);
            case VOWS -> PlateHud.vows(data);
            case VOW_PAGE -> VowScreen.open(data);
            case BACKROOM -> BackroomScreen.open(data);
            case PRIZE -> BackroomScreen.prize(data);
            case BET -> PlateHud.bet(data);
            case DUEL -> DuelHud.receive(data);
        }
    }
}
