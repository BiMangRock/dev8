package changmin.changmin_villager_turret.signs.net;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** 표시 묶음의 통신 (서버에서 화면으로만) */
public final class SignsNetwork {

    private static final String VERSION = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(changmin_villager_turret.MODID, "signs"), () -> VERSION, VERSION::equals, VERSION::equals);

    private SignsNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(DamageCue.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DamageCue::write).decoder(DamageCue::read).consumerNetworkThread(DamageCue::handle).add();
        CHANNEL.messageBuilder(LevelCue.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(LevelCue::write).decoder(LevelCue::read).consumerNetworkThread(LevelCue::handle).add();
        CHANNEL.messageBuilder(HeroList.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HeroList::write).decoder(HeroList::read).consumerNetworkThread(HeroList::handle).add();
        CHANNEL.messageBuilder(StatusCue.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StatusCue::write).decoder(StatusCue::read).consumerNetworkThread(StatusCue::handle).add();
        CHANNEL.messageBuilder(PlaceCue.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PlaceCue::write).decoder(PlaceCue::read).consumerNetworkThread(PlaceCue::handle).add();
        CHANNEL.messageBuilder(HarvestCue.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HarvestCue::write).decoder(HarvestCue::read).consumerNetworkThread(HarvestCue::handle).add();
    }

    public static void send(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    /** 이 엔티티 가까이의 모든 플레이어에게. 방금 생겨서 아직 아무에게도 보이지 않는 엔티티에 씁니다. */
    public static void sendNear(Entity entity, double distance, Object message) {
        for (ServerPlayer player : ((ServerLevel) entity.level()).players()) if (player.distanceToSqr(entity) < distance * distance) send(player, message);
    }

    /** 이 엔티티가 보이는 모든 플레이어에게 */
    public static void sendToWatchers(Entity entity, Object message) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), message);
    }
}
