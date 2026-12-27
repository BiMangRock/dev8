package changmin.changmin_villager_turret.roulette.net;

import changmin.changmin_villager_turret.roulette.Records;
import changmin.changmin_villager_turret.roulette.client.ContractScreen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * 도장 횟수 창 열기
 *
 * @param easy      이지로 깬 횟수, hard 하드로 깬 횟수
 * @param freshEasy 새로 깨서 아직 안 보여 준 번호. 없으면 0
 */
public record OpenContract(int devilId, boolean hardMode, int easy, int hard, int freshEasy, int freshHard) {

    public static OpenContract of(Records records, UUID player, int devilId, boolean hardMode) {
        return new OpenContract(devilId, hardMode, records.best(player, false), records.best(player, true), records.takeFresh(player, false), records.takeFresh(player, true));
    }

    public static void write(OpenContract message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.devilId);
        buf.writeBoolean(message.hardMode);
        buf.writeVarInt(message.easy);
        buf.writeVarInt(message.hard);
        buf.writeVarInt(message.freshEasy);
        buf.writeVarInt(message.freshHard);
    }

    public static OpenContract read(FriendlyByteBuf buf) {
        return new OpenContract(buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static boolean handle(OpenContract message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ContractScreen.open(message)));
        return true;
    }
}
