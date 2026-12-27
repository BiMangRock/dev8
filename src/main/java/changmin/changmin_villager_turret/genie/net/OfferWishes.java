package changmin.changmin_villager_turret.genie.net;

import changmin.changmin_villager_turret.genie.client.WishScreen;
import changmin.changmin_villager_turret.genie.wish.Wish;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 소원 고르는 창 열기. 창은 보여 주기만 하고, 무엇을 고를 수 있는지는 램프가 압니다. */
public record OfferWishes(int lampId, List<Wish> wishes) {

    public static void write(OfferWishes message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.lampId);
        buf.writeCollection(message.wishes, FriendlyByteBuf::writeEnum);
    }

    public static OfferWishes read(FriendlyByteBuf buf) {
        return new OfferWishes(buf.readVarInt(), buf.readCollection(ArrayList::new, b -> b.readEnum(Wish.class)));
    }

    public static boolean handle(OfferWishes message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> WishScreen.open(message)));
        return true;
    }
}
