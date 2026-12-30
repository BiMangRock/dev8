package changmin.changmin_villager_turret.screens.net;

import changmin.changmin_villager_turret.api.ShotUpgrades;
import changmin.changmin_villager_turret.screens.client.window.ShopScreen;
import changmin.changmin_villager_turret.screens.shop.Loyalty;
import changmin.changmin_villager_turret.screens.shop.ShopSale;
import changmin.changmin_villager_turret.screens.shop.ShopStock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/** 상점 창에 보일 재고와, 이 플레이어가 산 투사체 단계 */
public record ShopState(int containerId, CompoundTag state) {

    private static final String STOCK = "Stock";
    private static final String SALE = "Sale";
    private static final String FREE = "Free";
    private static final String SPENT = "Spent";
    private static final String SHOTS = "Shots";
    private static final String OFF = "PermanentOff";

    public static CompoundTag of(ShopStock stock, ShopSale sale, int free, long spent, ServerLevel level, UUID player) {
        CompoundTag state = new CompoundTag();
        CompoundTag shots = new CompoundTag();
        CompoundTag off = new CompoundTag();
        for (String shot : ShotUpgrades.ALL) {
            shots.putInt(shot, ShotUpgrades.bought(level, player, shot));
            off.putBoolean(shot, ShotUpgrades.isPermanentOff(level, player, shot));
        }
        ShopStock seen = stock.on(sale);
        if (Loyalty.Grade.of(spent).opensRare()) seen.openRare();
        state.put(STOCK, seen.save());
        state.putLong(SPENT, spent);
        state.putDouble(SALE, sale.share());
        state.putInt(FREE, free);
        state.put(SHOTS, shots);
        state.put(OFF, off);
        return state;
    }

    /** 할인 배너와 단골 카드로 이미 깎은 값이 적힌 재고 */
    public ShopStock stock() {
        return ShopStock.load(this.state.getCompound(STOCK));
    }

    public ShopSale sale() {
        return new ShopSale(this.state.getDouble(SALE));
    }

    /** 공짜로 가져갈 수 있는 물건의 수 */
    public int free() {
        return this.state.getInt(FREE);
    }

    /** 단골 카드에 쌓인 값 (에메랄드 * {@link Loyalty#UNIT}) */
    public long spent() {
        return this.state.getLong(SPENT);
    }

    public int shotLevel(String shot) {
        return this.state.getCompound(SHOTS).getInt(shot);
    }

    public boolean isPermanentOff(String shot) {
        return this.state.getCompound(OFF).getBoolean(shot);
    }

    public static void write(ShopState message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.containerId);
        buf.writeNbt(message.state);
    }

    public static ShopState read(FriendlyByteBuf buf) {
        return new ShopState(buf.readVarInt(), buf.readNbt());
    }

    public static boolean handle(ShopState message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ShopScreen.receive(message)));
        return true;
    }
}
