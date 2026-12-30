package changmin.changmin_villager_turret.signs.net;

import changmin.changmin_villager_turret.signs.client.HarvestArt;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 자원 수확 주민이 방금 내놓은 자원 */
public record HarvestCue(int entity, List<ItemStack> items) {

    public static void write(HarvestCue message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.entity);
        buf.writeCollection(message.items, FriendlyByteBuf::writeItem);
    }

    public static HarvestCue read(FriendlyByteBuf buf) {
        return new HarvestCue(buf.readVarInt(), buf.readCollection(ArrayList::new, FriendlyByteBuf::readItem));
    }

    public static boolean handle(HarvestCue message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HarvestArt.receive(message)));
        return true;
    }
}
