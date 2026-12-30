package changmin.changmin_villager_turret.signs.net;

import changmin.changmin_villager_turret.signs.client.LandingArt;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 스폰알로 터렛을 놓았음을 알립니다. */
public record PlaceCue(int entity, boolean hero) {

    public static void write(PlaceCue message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.entity);
        buf.writeBoolean(message.hero);
    }

    public static PlaceCue read(FriendlyByteBuf buf) {
        return new PlaceCue(buf.readVarInt(), buf.readBoolean());
    }

    public static boolean handle(PlaceCue message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> LandingArt.receive(message)));
        return true;
    }
}
