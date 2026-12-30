package changmin.changmin_villager_turret.screens.net;

import changmin.changmin_villager_turret.combat.carry.CarryMode;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.screens.client.window.UpgradeScreen;
import changmin.changmin_villager_turret.screens.wave.TurretStats;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 업그레이드 창에 보일 것 중 화면 쪽에 없는 것: 전투 기록과 캐리 모드
 *
 * @param carryLevel 캐리 모드가 열리는 터렛 레벨
 * @param carryRange 돌아다니는 범위(블록)
 */
public record UpgradeState(int containerId, CompoundTag record, boolean carryUnlocked, int carryLevel, boolean carryOn, int carryRange) {

    public static UpgradeState of(int containerId, AbstractTurretEntity turret) {
        return new UpgradeState(containerId, TurretStats.copy(turret), CarryMode.isUnlocked(turret), CarryMode.unlockLevel(turret),
                CarryMode.isOn(turret), (int) CarryMode.range(turret));
    }

    public static void write(UpgradeState message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.containerId);
        buf.writeNbt(message.record);
        buf.writeBoolean(message.carryUnlocked);
        buf.writeVarInt(message.carryLevel);
        buf.writeBoolean(message.carryOn);
        buf.writeVarInt(message.carryRange);
    }

    public static UpgradeState read(FriendlyByteBuf buf) {
        return new UpgradeState(buf.readVarInt(), buf.readNbt(), buf.readBoolean(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt());
    }

    public static boolean handle(UpgradeState message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> UpgradeScreen.receive(message)));
        return true;
    }
}
