package changmin.changmin_villager_turret.rewards;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 플레이어마다 남는 기록: 깬 웨이브 수, 모은 조각상, 황금 비를 받은 날. 서버에서만 부릅니다. */
final class RewardProgress extends SavedData {

    private static final String CLEARS = "Clears";
    private static final String STATUES = "Statues";
    private static final String THRONE_GIVEN = "ThroneGiven";
    private static final String THRONE_DAY = "ThroneDay";
    private static final int ALL_STATUES = (1 << StatueKind.values().length) - 1;

    private final Map<UUID, CompoundTag> players = new HashMap<>();

    static RewardProgress get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(RewardProgress::load, RewardProgress::new, changmin_villager_turret.MODID + "_rewards");
    }

    private CompoundTag of(UUID player) {
        return this.players.computeIfAbsent(player, id -> new CompoundTag());
    }

    int clears(UUID player) {
        return this.of(player).getInt(CLEARS);
    }

    int addClear(UUID player) {
        int clears = this.clears(player) + 1;
        this.of(player).putInt(CLEARS, clears);
        this.setDirty();
        return clears;
    }

    /** 이번에 여덟 개를 처음 다 모았으면 true. 한 번만 true가 됩니다. */
    boolean collect(UUID player, int statues) {
        CompoundTag tag = this.of(player);
        int all = tag.getInt(STATUES) | statues;
        if (all != tag.getInt(STATUES)) {
            tag.putInt(STATUES, all);
            this.setDirty();
        }
        if (all != ALL_STATUES || tag.getBoolean(THRONE_GIVEN)) return false;
        tag.putBoolean(THRONE_GIVEN, true);
        this.setDirty();
        return true;
    }

    boolean hasCollected(UUID player, StatueKind kind) {
        return (this.of(player).getInt(STATUES) & 1 << kind.ordinal()) != 0;
    }

    boolean usedThroneOn(UUID player, long day) {
        CompoundTag tag = this.of(player);
        return tag.contains(THRONE_DAY) && tag.getLong(THRONE_DAY) == day;
    }

    void useThrone(UUID player, long day) {
        this.of(player).putLong(THRONE_DAY, day);
        this.setDirty();
    }

    private static RewardProgress load(CompoundTag tag) {
        RewardProgress data = new RewardProgress();
        for (String key : tag.getAllKeys()) data.players.put(UUID.fromString(key), tag.getCompound(key));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        this.players.forEach((id, values) -> tag.put(id.toString(), values));
        return tag;
    }
}
