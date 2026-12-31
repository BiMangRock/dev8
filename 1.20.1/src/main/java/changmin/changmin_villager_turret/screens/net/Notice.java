package changmin.changmin_villager_turret.screens.net;

import changmin.changmin_villager_turret.screens.client.NoticeHud;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 지금은 할 수 없다고 알려 주는 작은 나무 팻말. key는 언어 파일의 changmin_villager_turret.notice.(key) */
public record Notice(String key) {

    private static final int MAX_KEY = 64;

    public static void write(Notice message, FriendlyByteBuf buf) {
        buf.writeUtf(message.key, MAX_KEY);
    }

    public static Notice read(FriendlyByteBuf buf) {
        return new Notice(buf.readUtf(MAX_KEY));
    }

    public static boolean handle(Notice message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> NoticeHud.receive(message.key)));
        return true;
    }
}
