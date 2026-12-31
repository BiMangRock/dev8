package changmin.changmin_villager_turret.screens.net;

import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretFriends;
import changmin.changmin_villager_turret.feature.turret.common.TurretFriends.Person;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.screens.client.window.UpgradeScreen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 업그레이드 창의 친구 쪽에 보일 것
 *
 * @param owner   터렛 주인의 이름. 주인이 없는 터렛이면 비어 있고 친구 쪽이 보이지 않습니다.
 * @param canEdit 보는 사람이 친구를 넣고 뺄 수 있는지
 * @param near    가까이 있고 아직 친구가 아닌 사람들
 */
public record FriendState(int containerId, String owner, boolean canEdit, List<Person> friends, List<Person> near) {

    /** 이 안에 있는 사람만 친구로 넣을 수 있습니다. (블록) */
    private static final double NEAR = 16.0D;

    public static FriendState of(int containerId, ServerPlayer viewer, AbstractTurretEntity turret) {
        UUID owner = TurretOwnership.getOwner(turret);
        if (owner == null) return new FriendState(containerId, "", false, List.of(), List.of());
        TurretFriends friends = TurretFriends.get(viewer.server);
        List<Person> near = turret.level().players().stream()
                .filter(player -> player.distanceToSqr(turret) <= NEAR * NEAR && !player.isSpectator())
                .filter(player -> !player.getUUID().equals(owner) && !friends.has(owner, player.getUUID()))
                .map(player -> new Person(player.getUUID(), player.getGameProfile().getName())).toList();
        return new FriendState(containerId, TurretOwnership.getOwnerName(turret), TurretOwnership.isOwner(viewer, turret), friends.of(owner), near);
    }

    private static void writePerson(FriendlyByteBuf buf, Person person) {
        buf.writeUUID(person.id());
        buf.writeUtf(person.name());
    }

    private static Person readPerson(FriendlyByteBuf buf) {
        return new Person(buf.readUUID(), buf.readUtf());
    }

    public static void write(FriendState message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.containerId);
        buf.writeUtf(message.owner);
        buf.writeBoolean(message.canEdit);
        buf.writeCollection(message.friends, FriendState::writePerson);
        buf.writeCollection(message.near, FriendState::writePerson);
    }

    public static FriendState read(FriendlyByteBuf buf) {
        return new FriendState(buf.readVarInt(), buf.readUtf(), buf.readBoolean(), buf.readList(FriendState::readPerson), buf.readList(FriendState::readPerson));
    }

    public static boolean handle(FriendState message, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> UpgradeScreen.receive(message)));
        return true;
    }
}
