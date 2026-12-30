package changmin.changmin_villager_turret.potions.net;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** 터렛 강화 물약 묶음의 통신 (서버에서 화면으로만) */
public final class PotionsNetwork {

    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(changmin_villager_turret.MODID, "potions"), () -> VERSION, VERSION::equals, VERSION::equals);

    private PotionsNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(DoseSync.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DoseSync::write).decoder(DoseSync::read).consumerNetworkThread(DoseSync::handle).add();
        CHANNEL.messageBuilder(PotionCue.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PotionCue::write).decoder(PotionCue::read).consumerNetworkThread(PotionCue::handle).add();
    }

    public static void send(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    /** 이 엔티티가 보이는 모든 플레이어에게 */
    public static void sendToWatchers(Entity entity, Object message) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), message);
    }
}
