package changmin.changmin_villager_turret.signs.client;

import net.minecraft.world.entity.EntityType;

import java.util.Map;

/** 터렛과 영웅마다의 색. 사거리, 궁극기 막대, 발밑 표시가 함께 씁니다. */
public final class UnitColors {

    private static final int GREEN = 0x5DFF5D;

    private static final Map<String, Integer> COLORS = Map.ofEntries(
            Map.entry("trident_turret", 0x33CCFF), Map.entry("tanker_turret", 0xFF8C1A), Map.entry("healer_turret", 0xFF73BF),
            Map.entry("lightning_wizard", 0xA45CFF), Map.entry("plasma_wizard", 0x4A7DFF), Map.entry("bee_summoner_turret", 0xFFD933),
            Map.entry("iron_golem_turret", 0xE4E4E4), Map.entry("snow_golem_turret", 0x99E6FF), Map.entry("trap_turret", 0x3FE0C0),
            Map.entry("golden_bat", 0xFFC02E), Map.entry("golden_queen", 0xFFC02E), Map.entry("seolya", 0x78C2EA), Map.entry("blood_moon", 0xFF6A3C),
            Map.entry("dawn_mage", 0xFFB03A), Map.entry("night_swallow", 0xF6965A), Map.entry("cloud_crane", 0x5FE0C8), Map.entry("moth_witch", 0xC79CFF),
            Map.entry("prism_mage", 0x9FC8FF), Map.entry("rock_kid", 0xF0A840), Map.entry("tide_anchor", 0x3CC8C0));

    private UnitColors() {}

    public static int of(EntityType<?> type) {
        return COLORS.getOrDefault(EntityType.getKey(type).getPath(), GREEN);
    }
}
