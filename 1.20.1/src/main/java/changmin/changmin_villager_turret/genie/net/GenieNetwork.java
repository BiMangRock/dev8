package changmin.changmin_villager_turret.genie.net;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** 지니 묶음의 통신 */
public final class GenieNetwork {

    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(changmin_villager_turret.MODID, "genie"), () -> VERSION, VERSION::equals, VERSION::equals);

    private GenieNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(OfferWishes.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OfferWishes::write).decoder(OfferWishes::read).consumerNetworkThread(OfferWishes::handle).add();
        CHANNEL.messageBuilder(PickWish.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PickWish::write).decoder(PickWish::read).consumerNetworkThread(PickWish::handle).add();
        CHANNEL.messageBuilder(MarkSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MarkSync::write).decoder(MarkSync::read).consumerNetworkThread(MarkSync::handle).add();
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    public static void send(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    /** 이 엔티티가 보이는 모든 플레이어에게 */
    public static void sendToWatchers(Entity entity, Object message) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), message);
    }
}
