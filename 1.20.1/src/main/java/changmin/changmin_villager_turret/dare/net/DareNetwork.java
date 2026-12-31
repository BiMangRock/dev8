package changmin.changmin_villager_turret.dare.net;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** 어려운 놀이 묶음의 통신. 소식({@link DareNews})과 부탁({@link DareAsk}) 두 가지뿐입니다. */
public final class DareNetwork {

    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(changmin_villager_turret.MODID, "dare"), () -> VERSION, VERSION::equals, VERSION::equals);

    private DareNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(DareNews.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DareNews::write).decoder(DareNews::read).consumerNetworkThread(DareNews::handle).add();
        CHANNEL.messageBuilder(DareAsk.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(DareAsk::write).decoder(DareAsk::read).consumerNetworkThread(DareAsk::handle).add();
    }

    public static void ask(DareAsk.Kind kind, int first, int second) {
        CHANNEL.sendToServer(new DareAsk(kind, first, second));
    }

    public static void tell(ServerPlayer player, DareNews.Topic topic, CompoundTag data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new DareNews(topic, data));
    }
}
