package changmin.changmin_villager_turret.roulette.net;

import changmin.changmin_villager_turret.roulette.client.ClientLooks;
import changmin.changmin_villager_turret.roulette.effect.Look;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 룰렛 때문에 달라진 몹의 모습 (크기, 별, 머리 위 그림) */
public record LookSync(int entityId, Look look) {

    public static void write(LookSync message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.entityId);
        buf.writeFloat(message.look.scale());
        buf.writeVarInt(message.look.stars());
        buf.writeVarInt(message.look.icons());
    }

    public static LookSync read(FriendlyByteBuf buf) {
        return new LookSync(buf.readVarInt(), new Look(buf.readFloat(), buf.readVarInt(), buf.readVarInt()));
    }

    public static boolean handle(LookSync message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientLooks.receive(message)));
        return true;
    }
}
