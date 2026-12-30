package changmin.changmin_villager_turret.screens.net;

import changmin.changmin_villager_turret.api.WaveMutation;
import changmin.changmin_villager_turret.screens.client.BattleHud;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 전투 현황판에 보일 내용.
 *
 * @param present  근처에 자원 수확 주민이 있는지
 * @param stage    지금 단계 1~5. 쉬는 시간에는 방금 끝난 단계
 * @param cleared  쉬는 시간일 때, 방금 웨이브를 깼는지
 * @param danger   위험한 터렛 (급한 순서로 최대 둘)
 * @param more     그 밖의 위험한 터렛 수
 * @param padTicks 발판에 서 있던 시간. 서 있지 않으면 -1
 */
public record HudState(boolean present, boolean combat, boolean easy, int number, int stage, int ticksLeft, int zombies,
                       List<WaveMutation> mutations, int streak, boolean cleared, List<Danger> danger, int more,
                       int padTicks, int padTotal) {

    /** @param type 엔티티 종류의 등록 번호, health 남은 체력 비율 */
    public record Danger(int type, float health) {}

    public static final HudState NONE = new HudState(false, false, false, 0, 0, 0, 0, List.of(), 0, false, List.of(), 0, -1, 0);

    public static void write(HudState s, FriendlyByteBuf buf) {
        buf.writeBoolean(s.present);
        if (!s.present) return;
        buf.writeBoolean(s.combat);
        buf.writeBoolean(s.easy);
        buf.writeVarInt(s.number);
        buf.writeVarInt(s.stage);
        buf.writeVarInt(s.ticksLeft);
        buf.writeVarInt(s.zombies);
        buf.writeCollection(s.mutations, FriendlyByteBuf::writeEnum);
        buf.writeVarInt(s.streak);
        buf.writeBoolean(s.cleared);
        buf.writeCollection(s.danger, (b, d) -> {
            b.writeVarInt(d.type);
            b.writeFloat(d.health);
        });
        buf.writeVarInt(s.more);
        buf.writeVarInt(s.padTicks + 1);
        buf.writeVarInt(s.padTotal);
    }

    public static HudState read(FriendlyByteBuf buf) {
        if (!buf.readBoolean()) return NONE;
        return new HudState(true, buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readCollection(ArrayList::new, b -> b.readEnum(WaveMutation.class)), buf.readVarInt(), buf.readBoolean(),
                buf.readCollection(ArrayList::new, b -> new Danger(b.readVarInt(), b.readFloat())), buf.readVarInt(),
                buf.readVarInt() - 1, buf.readVarInt());
    }

    public static boolean handle(HudState state, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> BattleHud.receive(state)));
        return true;
    }
}
