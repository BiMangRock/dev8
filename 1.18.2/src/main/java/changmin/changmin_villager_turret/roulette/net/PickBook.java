package changmin.changmin_villager_turret.roulette.net;

import changmin.changmin_villager_turret.roulette.reward.BookChoice;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 책 고르기. 몇 번째인지만 보내고, 무엇을 골라도 되는지는 서버가 압니다. 창을 닫으면 -1 */
public record PickBook(int index) {

    public static void write(PickBook message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.index);
    }

    public static PickBook read(FriendlyByteBuf buf) {
        return new PickBook(buf.readVarInt());
    }

    public static boolean handle(PickBook message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null) BookChoice.pick(player, message.index);
        });
        return true;
    }
}
