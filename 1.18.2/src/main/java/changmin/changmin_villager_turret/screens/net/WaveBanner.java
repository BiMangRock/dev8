package changmin.changmin_villager_turret.screens.net;

import changmin.changmin_villager_turret.api.WaveMutation;
import changmin.changmin_villager_turret.screens.client.BannerHud;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 화면 가운데에 잠깐 뜨는 큰 배너.
 *
 * @param repeat 5단계를 몇 번째 하는지. 5단계 전에는 0
 */
public record WaveBanner(Kind kind, int stage, int repeat, List<WaveMutation> mutations) {

    public enum Kind { START, BOSS, CLEAR, FAIL, RETRY }

    public static void write(WaveBanner banner, FriendlyByteBuf buf) {
        buf.writeEnum(banner.kind);
        buf.writeVarInt(banner.stage);
        buf.writeVarInt(banner.repeat);
        buf.writeCollection(banner.mutations, FriendlyByteBuf::writeEnum);
    }

    public static WaveBanner read(FriendlyByteBuf buf) {
        return new WaveBanner(buf.readEnum(Kind.class), buf.readVarInt(), buf.readVarInt(),
                buf.readCollection(ArrayList::new, b -> b.readEnum(WaveMutation.class)));
    }

    public static boolean handle(WaveBanner banner, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> BannerHud.receive(banner)));
        return true;
    }
}
