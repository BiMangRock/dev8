package changmin.changmin_villager_turret.genie.client;

import changmin.changmin_villager_turret.genie.net.MarkSync;
import changmin.changmin_villager_turret.genie.wish.Mark;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

import java.util.EnumMap;
import java.util.Map;

/** 화면에서 아는, 엔티티마다 걸린 소원 */
public final class ClientMarks {

    /** @param from 걸린 시각, until 끝나는 시각 (게임 시각, 틱) */
    record Span(long from, long until) {}

    static final Int2ObjectMap<Map<Mark, Span>> ALL = new Int2ObjectOpenHashMap<>();

    private ClientMarks() {}

    public static void receive(MarkSync message) {
        if (Minecraft.getInstance().level == null) return;
        long now = Minecraft.getInstance().level.getGameTime();
        ALL.computeIfAbsent(message.entityId(), id -> new EnumMap<>(Mark.class)).put(message.mark(), new Span(now, now + message.ticks()));
    }

    /** 걸린 지 몇 틱째인지. 걸려 있지 않으면 -1 */
    static long age(Entity entity, Mark mark) {
        Map<Mark, Span> marks = ALL.get(entity.getId());
        Span span = marks == null ? null : marks.get(mark);
        long now = entity.level().getGameTime();
        return span == null || now >= span.until ? -1L : now - span.from;
    }

    static void forgetFinished(long now) {
        ALL.values().removeIf(marks -> {
            marks.values().removeIf(span -> now >= span.until);
            return marks.isEmpty();
        });
    }
}
