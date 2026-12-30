package changmin.changmin_villager_turret.allies.gold;

import net.minecraft.core.registries.BuiltInRegistries;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 황금이 되기 전에 무슨 블록이었는지와 언제 돌아올지. 세계와 함께 저장되어 다시 접속해도 남습니다. */
public final class GroundMemory extends SavedData {

    /** 돌아올 시각이 없음 (캐기 전까지 황금) */
    public static final long FOREVER = -1L;
    private static final String NAME = "changmin_villager_turret_golden_ground";

    private record Entry(BlockState original, long restoreAt) {}

    private final Long2ObjectOpenHashMap<Entry> entries = new Long2ObjectOpenHashMap<>();
    /** 블록이 먼저 사라진 뒤에 떨어질 아이템을 정하므로, 방금 잊은 한 칸은 잠깐 더 기억합니다. */
    private long lastPos = Long.MIN_VALUE;
    @Nullable
    private BlockState lastOriginal;

    public static GroundMemory of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(GroundMemory::load, GroundMemory::new, NAME);
    }

    public void remember(BlockPos pos, BlockState original, long restoreAt) {
        this.entries.put(pos.asLong(), new Entry(original, restoreAt));
        this.setDirty();
    }

    @Nullable
    public BlockState original(BlockPos pos) {
        Entry entry = this.entries.get(pos.asLong());
        if (entry != null) return entry.original;
        return pos.asLong() == this.lastPos ? this.lastOriginal : null;
    }

    public void forget(BlockPos pos) {
        Entry entry = this.entries.remove(pos.asLong());
        this.lastPos = pos.asLong();
        this.lastOriginal = entry == null ? null : entry.original;
        if (entry != null) this.setDirty();
    }

    /** 돌아올 때가 된 칸 가운데 지금 불러와져 있는 곳 */
    public List<BlockPos> due(ServerLevel level) {
        List<BlockPos> due = new ArrayList<>();
        long now = level.getGameTime();
        for (Long2ObjectMap.Entry<Entry> e : this.entries.long2ObjectEntrySet()) {
            if (e.getValue().restoreAt == FOREVER || e.getValue().restoreAt > now) continue;
            BlockPos pos = BlockPos.of(e.getLongKey());
            if (level.isLoaded(pos)) due.add(pos);
        }
        return due;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        Map<BlockState, Integer> palette = new LinkedHashMap<>();
        long[] positions = new long[this.entries.size()];
        long[] times = new long[positions.length];
        int[] states = new int[positions.length];
        int i = 0;
        for (Long2ObjectMap.Entry<Entry> e : this.entries.long2ObjectEntrySet()) {
            positions[i] = e.getLongKey();
            times[i] = e.getValue().restoreAt;
            Integer known = palette.putIfAbsent(e.getValue().original, palette.size());
            states[i++] = known != null ? known : palette.size() - 1;
        }
        ListTag names = new ListTag();
        palette.keySet().forEach(state -> names.add(NbtUtils.writeBlockState(state)));
        tag.put("Palette", names);
        tag.putLongArray("Positions", positions);
        tag.putLongArray("RestoreAt", times);
        tag.putIntArray("States", states);
        return tag;
    }

    private static GroundMemory load(CompoundTag tag) {
        GroundMemory memory = new GroundMemory();
        ListTag names = tag.getList("Palette", Tag.TAG_COMPOUND);
        List<BlockState> palette = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), names.getCompound(i)));
        long[] positions = tag.getLongArray("Positions");
        long[] times = tag.getLongArray("RestoreAt");
        int[] states = tag.getIntArray("States");
        for (int i = 0; i < positions.length; i++) {
            memory.entries.put(positions[i], new Entry(palette.get(states[i]), times[i]));
        }
        return memory;
    }
}
