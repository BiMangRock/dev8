package changmin.changmin_villager_turret.signs.net;

import changmin.changmin_villager_turret.signs.client.DamageNumbers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 한 틱 동안 적들이 입은 피해 */
public record DamageCue(List<Hit> hits) {

    public enum Kind { NORMAL, BIG, POISON }

    public record Hit(int entity, float amount, Kind kind) {}

    public static void write(DamageCue message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.hits.size());
        for (Hit hit : message.hits) {
            buf.writeVarInt(hit.entity);
            buf.writeFloat(hit.amount);
            buf.writeEnum(hit.kind);
        }
    }

    public static DamageCue read(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<Hit> hits = new ArrayList<>();
        for (int i = 0; i < count; i++) hits.add(new Hit(buf.readVarInt(), buf.readFloat(), buf.readEnum(Kind.class)));
        return new DamageCue(hits);
    }

    public static boolean handle(DamageCue message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DamageNumbers.receive(message)));
        return true;
    }
}
