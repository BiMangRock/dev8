package changmin.changmin_villager_turret.roulette.net;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** 악마의 룰렛 묶음의 통신 */
public final class RouletteNetwork {

    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(changmin_villager_turret.MODID, "roulette"), () -> VERSION, VERSION::equals, VERSION::equals);

    private RouletteNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(OpenContract.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenContract::write).decoder(OpenContract::read).consumerNetworkThread(OpenContract::handle).add();
        CHANNEL.messageBuilder(SignContract.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SignContract::write).decoder(SignContract::read).consumerNetworkThread(SignContract::handle).add();
        CHANNEL.messageBuilder(DealSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DealSync::write).decoder(DealSync::read).consumerNetworkThread(DealSync::handle).add();
        CHANNEL.messageBuilder(LookSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(LookSync::write).decoder(LookSync::read).consumerNetworkThread(LookSync::handle).add();
        CHANNEL.messageBuilder(OfferBooks.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OfferBooks::write).decoder(OfferBooks::read).consumerNetworkThread(OfferBooks::handle).add();
        CHANNEL.messageBuilder(PickBook.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PickBook::write).decoder(PickBook::read).consumerNetworkThread(PickBook::handle).add();
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    public static void send(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    /** 이 엔티티가 보이는 모든 플레이어에게 */
    public static void sendToWatchers(Entity entity, Object message) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), message);
    }
}
