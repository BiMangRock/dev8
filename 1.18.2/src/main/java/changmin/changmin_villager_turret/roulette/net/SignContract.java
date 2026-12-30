package changmin.changmin_villager_turret.roulette.net;

import changmin.changmin_villager_turret.roulette.Roulette;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 도장 찍기. 찍어도 되는 횟수인지는 서버의 장면이 확인합니다. */
public record SignContract(int devilId, boolean hard, int stamps) {

    public static void write(SignContract message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.devilId);
        buf.writeBoolean(message.hard);
        buf.writeVarInt(message.stamps);
    }

    public static SignContract read(FriendlyByteBuf buf) {
        return new SignContract(buf.readVarInt(), buf.readBoolean(), buf.readVarInt());
    }

    public static boolean handle(SignContract message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null) Roulette.sign(player, message);
        });
        return true;
    }
}
