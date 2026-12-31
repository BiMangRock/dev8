package changmin.changmin_villager_turret.dare.net;

import changmin.changmin_villager_turret.dare.abyss.AbyssGateEntity;
import changmin.changmin_villager_turret.dare.abyss.AbyssRun;
import changmin.changmin_villager_turret.dare.backroom.Backroom;
import changmin.changmin_villager_turret.dare.vow.Vows;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 플레이어가 창에서 누른 것. 해도 되는지는 서버가 다시 봅니다. */
public record DareAsk(Kind kind, int first, int second) {

    public enum Kind {
        /** 심연에 들어가기 (문의 엔티티 번호) */
        ENTER,
        /** 저주 고르기 (주민 번호, 몇 번째) */
        CURSE,
        /** 갈림길 (주민 번호, 1이면 더 내려가기) */
        FORK,
        /** 서약 창 열기 */
        VOW_PAGE,
        /** 서약 정하기 (주민 번호, 고른 것들) */
        VOWS,
        /** 뒷방 창 열기 */
        BACKROOM,
        /** 내기 걸기 (종류, 건 양) */
        BET,
        /** 슬롯 당기기 (토큰 등급, 넣은 토큰 셋) */
        REEL,
        /** 영웅 뽑기 (횟수) */
        PULL
    }

    public static void write(DareAsk message, FriendlyByteBuf buf) {
        buf.writeEnum(message.kind);
        buf.writeVarInt(message.first);
        buf.writeVarInt(message.second);
    }

    public static DareAsk read(FriendlyByteBuf buf) {
        return new DareAsk(buf.readEnum(Kind.class), buf.readVarInt(), buf.readVarInt());
    }

    public static boolean handle(DareAsk message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player == null || !player.isAlive() || player.isSpectator()) return;
            switch (message.kind) {
                case ENTER -> AbyssGateEntity.enter(player, message.first);
                case CURSE -> AbyssRun.choose(player, message.first, message.second);
                case FORK -> AbyssRun.fork(player, message.first, message.second == 1);
                case VOW_PAGE -> Vows.open(player);
                case VOWS -> Vows.take(player, message.first, message.second);
                case BACKROOM -> Backroom.open(player);
                case BET -> Backroom.bet(player, message.first, message.second);
                case REEL -> Backroom.reel(player, message.first, message.second);
                case PULL -> Backroom.pull(player, message.first);
            }
        });
        return true;
    }
}
