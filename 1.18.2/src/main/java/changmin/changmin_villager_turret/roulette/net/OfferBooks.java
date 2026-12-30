package changmin.changmin_villager_turret.roulette.net;

import changmin.changmin_villager_turret.roulette.client.BookScreen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 마법부여 책 가운데 하나를 고르는 창 열기 */
public record OfferBooks(List<ItemStack> books) {

    public static void write(OfferBooks message, FriendlyByteBuf buf) {
        buf.writeCollection(message.books, FriendlyByteBuf::writeItem);
    }

    public static OfferBooks read(FriendlyByteBuf buf) {
        return new OfferBooks(buf.readCollection(ArrayList::new, FriendlyByteBuf::readItem));
    }

    public static boolean handle(OfferBooks message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> BookScreen.open(message)));
        return true;
    }
}
