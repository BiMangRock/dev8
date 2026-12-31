package changmin.changmin_villager_turret.dare.net;

import changmin.changmin_villager_turret.dare.client.DareScreens;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 서버가 화면에 알리는 것 */
public record DareNews(Topic topic, CompoundTag data) {

    public enum Topic {
        /** 가까운 심연의 지금 모습 */
        ABYSS,
        /** 심연의 문을 눌렀을 때 */
        GATE,
        /** 가까운 주민이 지키는 서약 */
        VOWS,
        /** 서약 고르기 창 */
        VOW_PAGE,
        /** 악마의 뒷방 창 */
        BACKROOM,
        /** 슬롯이나 뽑기의 결과 */
        PRIZE,
        /** 걸어 둔 내기 */
        BET,
        /** 악마 본체와의 결투 */
        DUEL
    }

    public static void write(DareNews message, FriendlyByteBuf buf) {
        buf.writeEnum(message.topic);
        buf.writeNbt(message.data);
    }

    public static DareNews read(FriendlyByteBuf buf) {
        Topic topic = buf.readEnum(Topic.class);
        CompoundTag data = buf.readNbt();
        return new DareNews(topic, data == null ? new CompoundTag() : data);
    }

    public static boolean handle(DareNews message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DareScreens.receive(message)));
        return true;
    }
}
