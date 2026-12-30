package changmin.changmin_villager_turret.screens.net;

import changmin.changmin_villager_turret.screens.client.RisingGround;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 이 좀비가 지금 땅에서 기어 나오기 시작했습니다. */
public record FoeRising(int entityId, double x, double y, double z) {

    public static void write(FoeRising message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.entityId);
        buf.writeDouble(message.x);
        buf.writeDouble(message.y);
        buf.writeDouble(message.z);
    }

    public static FoeRising read(FriendlyByteBuf buf) {
        return new FoeRising(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public static boolean handle(FoeRising message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RisingGround.receive(message)));
        return true;
    }
}
