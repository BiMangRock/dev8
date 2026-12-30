package changmin.changmin_villager_turret.rewards;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

/** 보상 창에서 누른 단추를 서버로 보냅니다. 확인은 받는 쪽이 모두 다시 합니다. */
public final class RewardsNetwork {

    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(changmin_villager_turret.MODID, "rewards"), () -> VERSION, VERSION::equals, VERSION::equals);

    public enum ChestAction { OPEN, UPGRADE, USE_KEY, PICK, REDRAW }

    private record ChestMessage(int entity, ChestAction action, int index) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(this.entity);
            buf.writeEnum(this.action);
            buf.writeVarInt(this.index);
        }

        static ChestMessage read(FriendlyByteBuf buf) {
            return new ChestMessage(buf.readVarInt(), buf.readEnum(ChestAction.class), buf.readVarInt());
        }

        void handle(ServerPlayer player) {
            Entity target = player.level().getEntity(this.entity);
            if (target instanceof RewardChestEntity chest) chest.act(player, this.action, this.index);
        }
    }

    private record TradeMessage(int merchant, StatueTrades.Offer offer, StatueKind wanted) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(this.merchant);
            buf.writeEnum(this.offer);
            buf.writeEnum(this.wanted);
        }

        static TradeMessage read(FriendlyByteBuf buf) {
            return new TradeMessage(buf.readVarInt(), buf.readEnum(StatueTrades.Offer.class), buf.readEnum(StatueKind.class));
        }

        void handle(ServerPlayer player) {
            StatueTrades.trade(player, player.level().getEntity(this.merchant), this.offer, this.wanted);
        }
    }

    private RewardsNetwork() {}

    static void register() {
        CHANNEL.registerMessage(0, ChestMessage.class, ChestMessage::write, ChestMessage::read,
                (message, context) -> onServer(context, message::handle), Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, TradeMessage.class, TradeMessage::write, TradeMessage::read,
                (message, context) -> onServer(context, message::handle), Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    private static void onServer(Supplier<NetworkEvent.Context> supplier, java.util.function.Consumer<ServerPlayer> handler) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            if (context.getSender() != null) handler.accept(context.getSender());
        });
        context.setPacketHandled(true);
    }

    public static void sendChest(RewardChestEntity chest, ChestAction action, int index) {
        CHANNEL.sendToServer(new ChestMessage(chest.getId(), action, index));
    }

    public static void sendTrade(Entity merchant, StatueTrades.Offer offer, StatueKind wanted) {
        CHANNEL.sendToServer(new TradeMessage(merchant.getId(), offer, wanted));
    }
}
