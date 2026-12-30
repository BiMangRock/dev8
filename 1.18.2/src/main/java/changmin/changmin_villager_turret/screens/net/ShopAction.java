package changmin.changmin_villager_turret.screens.net;

import changmin.changmin_villager_turret.screens.menu.ShopMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 상점에서 누른 단추. REFUSED는 재료가 모자라 눌리지 않는 사기 단추입니다.
 *
 * @param index  종류별 번호 (TOKEN은 토큰 줄 * 2 + 단계)
 * @param option EGG에서 몇 번째 값으로 낼지, TOOL에서 몇 번째 등급인지
 * @param amount 몇 번 되풀이할지
 */
public record ShopAction(int containerId, Kind kind, int index, int option, int amount) {

    public enum Kind { EGG, TOKEN, BARTER, DEAL, RARE, SHOT, SHOT_SWITCH, REFUSED, TOOL, ROLL, WISH, SELL_ALL }

    public static void write(ShopAction message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.containerId);
        buf.writeEnum(message.kind);
        buf.writeVarInt(message.index);
        buf.writeVarInt(message.option);
        buf.writeVarInt(message.amount);
    }

    public static ShopAction read(FriendlyByteBuf buf) {
        return new ShopAction(buf.readVarInt(), buf.readEnum(Kind.class), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static boolean handle(ShopAction message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null && player.containerMenu instanceof ShopMenu menu && menu.containerId == message.containerId) menu.handle(message);
        });
        return true;
    }
}
