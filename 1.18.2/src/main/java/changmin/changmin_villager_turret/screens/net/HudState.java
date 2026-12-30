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
 * @param retry    쉬는 시간일 때, 다음에 같은 단계를 다시 하는지
 * @param danger   위험한 터렛 (급한 순서로 최대 둘)
 * @param more     그 밖의 위험한 터렛 수
 * @param villager 가장 가까운 자원 수확 주민의 엔티티 번호
 * @param spawnOver 끝나기 직전이라 새 좀비가 더 나오지 않는지
 * @param extraHealth 5단계 반복으로 늘어난 좀비 체력 (%)
 * @param rows     근처의 자원 수확 주민이 둘 이상이면 그 모두. 순서는 늘 같습니다.
 * @param padTicks 발판에 서 있던 시간. 서 있지 않으면 -1
 */
public record HudState(boolean present, boolean combat, boolean easy, int number, int stage, int ticksLeft, int zombies,
                       List<WaveMutation> mutations, int streak, boolean cleared, boolean retry, List<Danger> danger, int more,
                       int padTicks, int padTotal, int villager, boolean spawnOver, int extraHealth, List<Row> rows) {

    /** @param type 엔티티 종류의 등록 번호, health 남은 체력 비율 */
    public record Danger(int type, float health) {}

    /** 주민 한 명의 웨이브 한 줄. 뜻은 위와 같습니다. */
    public record Row(int villager, boolean combat, boolean easy, int number, int stage, int ticksLeft, int zombies,
                      List<WaveMutation> mutations, boolean cleared, boolean retry, boolean spawnOver) {

        private static void write(FriendlyByteBuf buf, Row row) {
            buf.writeVarInt(row.villager);
            buf.writeBoolean(row.combat);
            buf.writeBoolean(row.easy);
            buf.writeVarInt(row.number);
            buf.writeVarInt(row.stage);
            buf.writeVarInt(row.ticksLeft);
            buf.writeVarInt(row.zombies);
            buf.writeCollection(row.mutations, FriendlyByteBuf::writeEnum);
            buf.writeBoolean(row.cleared);
            buf.writeBoolean(row.retry);
            buf.writeBoolean(row.spawnOver);
        }

        private static Row read(FriendlyByteBuf buf) {
            return new Row(buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readCollection(ArrayList::new, b -> b.readEnum(WaveMutation.class)), buf.readBoolean(), buf.readBoolean(), buf.readBoolean());
        }
    }

    public static final HudState NONE = new HudState(false, false, false, 0, 0, 0, 0, List.of(), 0, false, false, List.of(), 0, -1, 0,
            0, false, 0, List.of());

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
        buf.writeBoolean(s.retry);
        buf.writeCollection(s.danger, (b, d) -> {
            b.writeVarInt(d.type);
            b.writeFloat(d.health);
        });
        buf.writeVarInt(s.more);
        buf.writeVarInt(s.padTicks + 1);
        buf.writeVarInt(s.padTotal);
        buf.writeVarInt(s.villager);
        buf.writeBoolean(s.spawnOver);
        buf.writeVarInt(s.extraHealth);
        buf.writeCollection(s.rows, Row::write);
    }

    public static HudState read(FriendlyByteBuf buf) {
        if (!buf.readBoolean()) return NONE;
        return new HudState(true, buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readCollection(ArrayList::new, b -> b.readEnum(WaveMutation.class)), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(),
                buf.readCollection(ArrayList::new, b -> new Danger(b.readVarInt(), b.readFloat())), buf.readVarInt(),
                buf.readVarInt() - 1, buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readCollection(ArrayList::new, Row::read));
    }

    public static boolean handle(HudState state, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> BattleHud.receive(state)));
        return true;
    }
}
