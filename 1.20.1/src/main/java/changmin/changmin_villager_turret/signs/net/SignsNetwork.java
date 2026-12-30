package changmin.changmin_villager_turret.signs.net;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** 표시 묶음의 통신 (서버에서 화면으로만) */
public final class SignsNetwork {

    private static final String VERSION = "1";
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
    }

    public static void send(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    /** 이 엔티티가 보이는 모든 플레이어에게 */
    public static void sendToWatchers(Entity entity, Object message) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), message);
    }
}
