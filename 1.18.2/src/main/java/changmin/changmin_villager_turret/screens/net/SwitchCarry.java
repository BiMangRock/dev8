package changmin.changmin_villager_turret.screens.net;

import changmin.changmin_villager_turret.screens.menu.UpgradeMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 업그레이드 창의 고정/이동 단추 */
public record SwitchCarry(int containerId, boolean on) {

    public static void write(SwitchCarry message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.containerId);
        buf.writeBoolean(message.on);
    }

    public static SwitchCarry read(FriendlyByteBuf buf) {
        return new SwitchCarry(buf.readVarInt(), buf.readBoolean());
    }

    public static boolean handle(SwitchCarry message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null && player.containerMenu instanceof UpgradeMenu menu && menu.containerId == message.containerId) menu.switchCarry(message.on);
        });
        return true;
    }
}
