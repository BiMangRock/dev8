package changmin.changmin_villager_turret.screens.net;

import changmin.changmin_villager_turret.screens.menu.UpgradeMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/** 업그레이드 창의 친구 추가와 빼기 단추 */
public record ChangeFriend(int containerId, UUID friend, boolean add) {

    public static void write(ChangeFriend message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.containerId);
        buf.writeUUID(message.friend);
        buf.writeBoolean(message.add);
    }

    public static ChangeFriend read(FriendlyByteBuf buf) {
        return new ChangeFriend(buf.readVarInt(), buf.readUUID(), buf.readBoolean());
    }

    public static boolean handle(ChangeFriend message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null && player.containerMenu instanceof UpgradeMenu menu && menu.containerId == message.containerId) menu.changeFriend(message.friend, message.add);
        });
        return true;
    }
}
