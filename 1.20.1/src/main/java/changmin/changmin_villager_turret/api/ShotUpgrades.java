package changmin.changmin_villager_turret.api;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 상점 "투사체" 탭에서 산 단계. 플레이어마다, 투사체 종류마다 저장합니다. 서버에서만 부릅니다.
 * 상점 창은 값을 올리고, 전투 쪽은 {@link #level(Entity, String)}로 읽기만 합니다.
 */
public final class ShotUpgrades extends SavedData {

    public static final int BASE = 0;
    public static final int ENHANCED = 1;
    public static final int PLUS = 2;
    /** 얼음과 독에만 있습니다. */
    public static final int PERMANENT = 3;

    public static final String FROST = "frost";
    public static final String POISON = "poison";
    public static final String WATER = "water";
    public static final String ARROW = "arrow";
    public static final String PLASMA = "plasma";
    public static final String HEART = "heart";
    public static final String BOLT = "bolt";
    public static final String FIRE = "fire";
    /** 산 영구 옵션을 꺼 두었다는 표시. 단계와 함께 저장합니다. */
    private static final String OFF_SUFFIX = "_permanent_off";

    public static final List<String> ALL = List.of(FROST, POISON, WATER, ARROW, PLASMA, HEART, BOLT, FIRE);

    private final Map<UUID, CompoundTag> players = new HashMap<>();

    private static ShotUpgrades get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(ShotUpgrades::load, ShotUpgrades::new, changmin_villager_turret.MODID + "_shots");
    }

    public static int maxLevel(String shot) {
        return shot.equals(FROST) || shot.equals(POISON) ? PERMANENT : PLUS;
    }

    /** 터렛(또는 소환된 골렘처럼 소유자가 적힌 엔티티)이 지금 쓸 단계. 주인이 없으면 0 */
    public static int level(Entity unit, String shot) {
        UUID owner = TurretOwnership.getOwner(unit);
        return owner != null && unit.level() instanceof ServerLevel level ? level(level, owner, shot) : BASE;
    }

    /** 지금 쓸 단계. 영구 옵션을 사고 꺼 두었으면 강화+입니다. */
    public static int level(ServerLevel level, UUID player, String shot) {
        int bought = bought(level, player, shot);
        return bought == PERMANENT && isPermanentOff(level, player, shot) ? PLUS : bought;
    }

    public static boolean isPermanentOff(ServerLevel level, UUID player, String shot) {
        CompoundTag tag = get(level).players.get(player);
        return tag != null && tag.getBoolean(shot + OFF_SUFFIX);
    }

    public static void setPermanentOff(ServerLevel level, UUID player, String shot, boolean off) {
        ShotUpgrades data = get(level);
        data.players.computeIfAbsent(player, id -> new CompoundTag()).putBoolean(shot + OFF_SUFFIX, off);
        data.setDirty();
    }

    /** 상점에서 산 단계 */
    public static int bought(ServerLevel level, UUID player, String shot) {
        CompoundTag tag = get(level).players.get(player);
        return tag == null ? BASE : tag.getInt(shot);
    }

    public static void setLevel(ServerLevel level, UUID player, String shot, int value) {
        ShotUpgrades data = get(level);
        data.players.computeIfAbsent(player, id -> new CompoundTag())
                .putInt(shot, Math.max(BASE, Math.min(maxLevel(shot), value)));
        data.setDirty();
    }

    private static ShotUpgrades load(CompoundTag tag) {
        ShotUpgrades data = new ShotUpgrades();
        for (String key : tag.getAllKeys()) data.players.put(UUID.fromString(key), tag.getCompound(key));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        this.players.forEach((id, levels) -> tag.put(id.toString(), levels));
        return tag;
    }
}
