package changmin.changmin_villager_turret.potions.net;

import changmin.changmin_villager_turret.potions.PotionKind;
import changmin.changmin_villager_turret.potions.TurretPotions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 터렛이 마신 물약을 화면에 알립니다. */
public record DoseSync(int entityId, PotionKind kind, long from, long until) {

    public static DoseSync of(Entity turret, TurretPotions.Dose dose) {
        return new DoseSync(turret.getId(), dose.kind(), dose.from(), dose.until());
    }

    public static void write(DoseSync message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.entityId);
        buf.writeEnum(message.kind);
        buf.writeLong(message.from);
        buf.writeLong(message.until);
    }

    public static DoseSync read(FriendlyByteBuf buf) {
        return new DoseSync(buf.readVarInt(), buf.readEnum(PotionKind.class), buf.readLong(), buf.readLong());
    }

    public static boolean handle(DoseSync message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> TurretPotions.see(message.entityId, new TurretPotions.Dose(message.kind, message.from, message.until)));
        return true;
    }
}
