package changmin.changmin_villager_turret.genie.net;

import changmin.changmin_villager_turret.genie.client.ClientMarks;
import changmin.changmin_villager_turret.genie.wish.Mark;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 엔티티에 걸린 소원을 화면에 알립니다. ticks는 남은 시간 */
public record MarkSync(int entityId, Mark mark, int ticks) {

    public static void write(MarkSync message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.entityId);
        buf.writeEnum(message.mark);
        buf.writeVarInt(message.ticks);
    }

    public static MarkSync read(FriendlyByteBuf buf) {
        return new MarkSync(buf.readVarInt(), buf.readEnum(Mark.class), buf.readVarInt());
    }

    public static boolean handle(MarkSync message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientMarks.receive(message)));
        return true;
    }
}
