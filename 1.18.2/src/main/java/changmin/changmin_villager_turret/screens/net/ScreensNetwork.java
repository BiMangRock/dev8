package changmin.changmin_villager_turret.screens.net;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** 화면과 편의 묶음의 통신 */
public final class ScreensNetwork {

    private static final String VERSION = "5";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(changmin_villager_turret.MODID, "screens"), () -> VERSION, VERSION::equals, VERSION::equals);

    private ScreensNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(HudState.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HudState::write).decoder(HudState::read).consumer(HudState::handle).add();
        CHANNEL.messageBuilder(UpgradeState.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(UpgradeState::write).decoder(UpgradeState::read).consumer(UpgradeState::handle).add();
        CHANNEL.messageBuilder(BuyUpgrade.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BuyUpgrade::write).decoder(BuyUpgrade::read).consumer(BuyUpgrade::handle).add();
        CHANNEL.messageBuilder(SwitchCarry.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SwitchCarry::write).decoder(SwitchCarry::read).consumer(SwitchCarry::handle).add();
        CHANNEL.messageBuilder(ShopState.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShopState::write).decoder(ShopState::read).consumer(ShopState::handle).add();
        CHANNEL.messageBuilder(ShopAction.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ShopAction::write).decoder(ShopAction::read).consumer(ShopAction::handle).add();
        CHANNEL.messageBuilder(WaveBanner.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WaveBanner::write).decoder(WaveBanner::read).consumer(WaveBanner::handle).add();
        CHANNEL.messageBuilder(FoeRising.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FoeRising::write).decoder(FoeRising::read).consumer(FoeRising::handle).add();
        CHANNEL.messageBuilder(Notice.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Notice::write).decoder(Notice::read).consumer(Notice::handle).add();
        CHANNEL.messageBuilder(FriendState.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FriendState::write).decoder(FriendState::read).consumer(FriendState::handle).add();
        CHANNEL.messageBuilder(ChangeFriend.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ChangeFriend::write).decoder(ChangeFriend::read).consumer(ChangeFriend::handle).add();
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    /** 이 엔티티가 보이는 모든 플레이어에게 */
    public static void sendToWatchers(Entity entity, Object message) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), message);
    }

    public static void send(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
}
