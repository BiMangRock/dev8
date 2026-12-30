package changmin.changmin_villager_turret.roulette.net;

import changmin.changmin_villager_turret.roulette.Deal;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.roulette.client.RouletteHud;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 가까이에 걸려 있는 계약들. 현황판에 보이고, 화면 쪽의 사거리와 쿨타임 셈에도 씁니다. */
public record DealSync(List<Entry> entries) {

    /** @param notes 화면에 보일 것 (지난 시간, 내기) */
    public record Entry(int villagerId, Vec3 pos, CompoundTag deal, CompoundTag notes) {
        public static Entry of(Live live) {
            return new Entry(live.villagerId, live.pos, live.deal().save(), live.notes.copy());
        }
    }

    public static void write(DealSync message, FriendlyByteBuf buf) {
        buf.writeCollection(message.entries, (b, entry) -> {
            b.writeVarInt(entry.villagerId);
            b.writeDouble(entry.pos.x);
            b.writeDouble(entry.pos.y);
            b.writeDouble(entry.pos.z);
            b.writeNbt(entry.deal);
            b.writeNbt(entry.notes);
        });
    }

    public static DealSync read(FriendlyByteBuf buf) {
        return new DealSync(buf.readCollection(ArrayList::new, b -> new Entry(b.readVarInt(), new Vec3(b.readDouble(), b.readDouble(), b.readDouble()), b.readNbt(), b.readNbt())));
    }

    public List<Live> lives() {
        List<Live> lives = new ArrayList<>();
        for (Entry entry : this.entries) {
            Deal deal = Deal.load(entry.deal);
            if (deal != null) lives.add(Live.seen(entry.villagerId, entry.pos, deal, entry.notes));
        }
        return lives;
    }

    public static boolean handle(DealSync message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RouletteHud.receive(message)));
        return true;
    }
}
