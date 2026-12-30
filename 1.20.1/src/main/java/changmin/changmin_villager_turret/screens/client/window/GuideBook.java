package changmin.changmin_villager_turret.screens.client.window;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** 도감에 실리는 것들. 새 터렛이나 영웅을 넣으면 여기에 한 줄을 더하면 됩니다. */
final class GuideBook {

    enum Tab {
        TURRET("turret"), HERO("hero"), TRAP("trap"), FOE("foe"), HELP("help");

        final String id;

        Tab(String id) {
            this.id = id;
        }
    }

    /**
     * @param id    아이템 이름. 스폰알이면 거기서 나오는 엔티티를, 아니면 이름이 같은 엔티티를 보여 줍니다.
     * @param from  얻는 곳 (guide.changmin_villager_turret.from.*)
     * @param stage 적이 처음 나오는 단계
     */
    record Entry(String id, String from, int stage, boolean boss) {

        Item item() {
            return ForgeRegistries.ITEMS.getValue(new ResourceLocation(changmin_villager_turret.MODID, this.id));
        }

        EntityType<?> type() {
            return item() instanceof SpawnEggItem egg ? egg.getType(null) : ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(changmin_villager_turret.MODID, this.id));
        }

        String name() {
            return type().getDescription().getString();
        }

        String summary() {
            // 적의 설명 앞에 붙은 [좀비 진영] 같은 꼬리표는 도감에서는 필요 없습니다
            return Language.getInstance().getOrDefault(key()).replaceFirst("^\\[[^\\]]*\\]\\s*", "");
        }

        List<String> detail() {
            String key = Language.getInstance().has(key() + ".detail") ? key() + ".detail" : "guide." + changmin_villager_turret.MODID + ".more." + this.id;
            return Language.getInstance().has(key) ? List.of(Language.getInstance().getOrDefault(key).split("\n")) : List.of();
        }

        private String key() {
            return "tooltip." + changmin_villager_turret.MODID + "." + this.id;
        }
    }

    /** 도움말의 차례 (guide.changmin_villager_turret.help.*) */
    static final List<String> HELP = List.of("start", "upgrade", "token", "wave", "roulette", "hero", "tips");

    private static final Map<Tab, List<Entry>> ENTRIES = new EnumMap<>(Tab.class);

    static {
        add(Tab.TURRET, "shop", "villager_turret_spawn_egg", "trident_turret_spawn_egg", "tanker_turret_spawn_egg", "healer_turret_spawn_egg",
                "lightning_wizard_spawn_egg", "plasma_wizard_spawn_egg", "bee_turret_spawn_egg", "iron_golem_turret_spawn_egg",
                "snow_golem_turret_spawn_egg", "trap_turret_egg", "resource_villager_spawn_egg", "resource_villager_easy_spawn_egg");
        add(Tab.TURRET, "craft", "turret_store_spawn_egg");
        add(Tab.HERO, "amethyst", "golden_queen_egg", "moth_witch_egg", "night_swallow_egg", "cloud_crane_egg", "dawn_mage_egg", "rock_kid_egg",
                "tide_anchor_egg", "blood_moon_egg", "prism_mage_egg", "seolya_egg", "golden_bat_egg");
        add(Tab.HERO, "rare", "healer_hero_spawn_egg", "goddess_of_flame_spawn_egg");
        add(Tab.TRAP, "shop", "spike_trap", "sticky_trap", "bomb_barrel", "spring_pad", "boulder_ramp", "snap_plant", "decoy_dummy");
        foe("healer_zombie_spawn_egg", 3, false);
        foe("assassin2_spawn_egg", 3, false);
        foe("angel_zombie_spawn_egg", 4, false);
        foe("zombie1_spawn_egg", 4, true);
        foe("raged_angel_zombie_spawn_egg", 5, false);
        foe("apostle_of_the_end_spawn_egg", 5, true);
    }

    private GuideBook() {}

    private static void add(Tab tab, String from, String... ids) {
        for (String id : ids) ENTRIES.computeIfAbsent(tab, t -> new ArrayList<>()).add(new Entry(id, from, 0, false));
    }

    private static void foe(String id, int stage, boolean boss) {
        ENTRIES.computeIfAbsent(Tab.FOE, t -> new ArrayList<>()).add(new Entry(id, "", stage, boss));
    }

    static List<Entry> of(Tab tab) {
        return ENTRIES.get(tab);
    }
}
