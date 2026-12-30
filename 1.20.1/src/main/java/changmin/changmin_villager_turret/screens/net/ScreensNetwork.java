package changmin.changmin_villager_turret.screens.net;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** 화면과 편의 묶음의 통신 */
public final class ScreensNetwork {

    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(changmin_villager_turret.MODID, "screens"), () -> VERSION, VERSION::equals, VERSION::equals);

    private ScreensNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(HudState.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HudState::write).decoder(HudState::read).consumerNetworkThread(HudState::handle).add();
        CHANNEL.messageBuilder(UpgradeState.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(UpgradeState::write).decoder(UpgradeState::read).consumerNetworkThread(UpgradeState::handle).add();
        CHANNEL.messageBuilder(BuyUpgrade.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BuyUpgrade::write).decoder(BuyUpgrade::read).consumerNetworkThread(BuyUpgrade::handle).add();
        CHANNEL.messageBuilder(SwitchCarry.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SwitchCarry::write).decoder(SwitchCarry::read).consumerNetworkThread(SwitchCarry::handle).add();
        CHANNEL.messageBuilder(ShopState.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShopState::write).decoder(ShopState::read).consumerNetworkThread(ShopState::handle).add();
        CHANNEL.messageBuilder(ShopAction.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ShopAction::write).decoder(ShopAction::read).consumerNetworkThread(ShopAction::handle).add();
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    public static void send(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
}
