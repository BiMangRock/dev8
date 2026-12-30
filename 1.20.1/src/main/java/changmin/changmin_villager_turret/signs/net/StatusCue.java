package changmin.changmin_villager_turret.signs.net;

import changmin.changmin_villager_turret.signs.client.StatusArt;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 가까이에서 기절하거나 느려진 몹의 목록. 없으면 빈 목록 */
public record StatusCue(List<Row> rows) {

    /** @param stun 기절이 남은 틱, slow 느려짐이 남은 틱. 걸리지 않았으면 0 */
    public record Row(int entity, int stun, int slow) {}

    public static void write(StatusCue message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.rows.size());
        for (Row row : message.rows) {
            buf.writeVarInt(row.entity);
            buf.writeVarInt(row.stun);
            buf.writeVarInt(row.slow);
        }
    }

    public static StatusCue read(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) rows.add(new Row(buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
        return new StatusCue(rows);
    }

    public static boolean handle(StatusCue message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> StatusArt.receive(message)));
        return true;
    }
}
