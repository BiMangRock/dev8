package changmin.changmin_villager_turret.screens.net;

import changmin.changmin_villager_turret.screens.menu.UpgradeMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 업그레이드 사기. pay는 여러 값 가운데 몇 번째로 낼지, times는 이어서 몇 번 살지 */
public record BuyUpgrade(int containerId, String type, int pay, int times) {

    private static final int MAX_TYPE_LENGTH = 64;

    public static void write(BuyUpgrade message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.containerId);
        buf.writeUtf(message.type, MAX_TYPE_LENGTH);
        buf.writeVarInt(message.pay);
        buf.writeVarInt(message.times);
    }

    public static BuyUpgrade read(FriendlyByteBuf buf) {
        return new BuyUpgrade(buf.readVarInt(), buf.readUtf(MAX_TYPE_LENGTH), buf.readVarInt(), buf.readVarInt());
    }

    public static boolean handle(BuyUpgrade message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null && player.containerMenu instanceof UpgradeMenu menu && menu.containerId == message.containerId) {
                menu.buy(message.type, message.pay, message.times);
            }
        });
        return true;
    }
}
