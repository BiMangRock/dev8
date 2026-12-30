package changmin.changmin_villager_turret.genie.net;

import changmin.changmin_villager_turret.genie.GenieLampEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 소원 고르기. 몇 번째 카드인지만 보내고, 골라도 되는지는 서버의 램프가 확인합니다. */
public record PickWish(int lampId, int index) {

    public static void write(PickWish message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.lampId);
        buf.writeVarInt(message.index);
    }

    public static PickWish read(FriendlyByteBuf buf) {
        return new PickWish(buf.readVarInt(), buf.readVarInt());
    }

    public static boolean handle(PickWish message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null && player.level().getEntity(message.lampId) instanceof GenieLampEntity lamp) lamp.pick(player, message.index);
        });
        return true;
    }
}
