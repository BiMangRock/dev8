package changmin.changmin_villager_turret.signs.net;

import changmin.changmin_villager_turret.signs.client.LevelUpArt;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 터렛의 레벨이 올랐음을 알립니다.
 *
 * @param grown 모습까지 바뀌는 레벨인지
 */
public record LevelCue(int entity, int level, boolean grown) {

    public static void write(LevelCue message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.entity);
        buf.writeVarInt(message.level);
        buf.writeBoolean(message.grown);
    }

    public static LevelCue read(FriendlyByteBuf buf) {
        return new LevelCue(buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
    }

    public static boolean handle(LevelCue message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> LevelUpArt.receive(message)));
        return true;
    }
}
