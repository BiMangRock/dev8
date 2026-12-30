package changmin.changmin_villager_turret.screens.shop;

import changmin.changmin_villager_turret.api.ShotUpgrades;
import changmin.changmin_villager_turret.config.TurretConfig;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.registry.ModItems;
import changmin.changmin_villager_turret.screens.ScreensConfig;
import changmin.changmin_villager_turret.traps.TrapKind;
import changmin.changmin_villager_turret.traps.TrapsConfig;
import changmin.changmin_villager_turret.traps.TrapsEntities;
import changmin.changmin_villager_turret.traps.TrapsItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** 상점에 늘 있는 물건들. 화면과 서버가 같은 목록을 봅니다. (값 설정은 서버에서 화면으로 전해집니다) */
public final class ShopCatalog {

    public static final int LOW_FOR_MID = 9;
    public static final int MID_FOR_HIGH = 3;

    /** @param prices 값이 여러 가지면 그중 하나로 냅니다. */
    public record Egg(String id, Supplier<? extends Item> egg, Supplier<? extends EntityType<? extends LivingEntity>> entity,
                      Supplier<List<List<ItemStack>>> prices) {}

    /** @param nameKey 터렛 짧은 이름의 언어 키 (shop.egg.(이름).short) */
    public record Tokens(String turret, Supplier<? extends Item> low, Supplier<? extends Item> mid, Supplier<? extends Item> high) {

        public Item grade(int grade) {
            return (grade == 0 ? this.low : grade == 1 ? this.mid : this.high).get();
        }
    }

    public record Trade(Supplier<ItemStack> cost, Supplier<ItemStack> result) {

        /** 도로 바꿀 수 있는 거래(에메랄드 압축) */
        public boolean returns() {
            ItemStack cost = this.cost.get(), result = this.result.get();
            return BARTER.stream().anyMatch(back -> ItemStack.isSameItem(back.cost.get(), result) && ItemStack.isSameItem(back.result.get(), cost));
        }

        /** 가진 것을 에메랄드로 파는 거래. 한번에 팔기가 모두 팝니다. */
        public boolean sells() {
            return this.result.get().is(Items.EMERALD);
        }
    }

    /**
     * 도구 쪽에서 에메랄드로 파는 물건
     *
     * @param id    언어 키 이름 (shop.tool.(이름))
     * @param tiers 등급마다의 아이템. 등급이 없으면 하나
     */
    public record Tool(String id, List<? extends Supplier<Item>> tiers) {

        public ItemStack result(int tier) {
            return new ItemStack(this.tiers.get(tier).get(), count());
        }

        /** 한 번에 받는 개수 */
        public int count() {
            return this.id.equals(TrapKind.SPIKE.id) || this.id.equals(TrapKind.STICKY.id) ? 4 : 1;
        }

        public ItemStack cost(int tier) {
            return new ItemStack(Items.EMERALD, TrapsConfig.price(this.tiers.size() > 1 ? this.id + "_" + (tier + 1) : this.id));
        }
    }

    public static final List<Egg> EGGS = List.of(
            egg("villager_turret", ModItems.VILLAGER_TURRET_SPAWN_EGG, ModEntityTypes.VILLAGER_TURRET, Items.COBBLESTONE, "VILLAGER_TURRET_SPAWN_EGG", 3),
            egg("resource_villager", ModItems.RESOURCE_VILLAGER_SPAWN_EGG, ModEntityTypes.RESOURCE_VILLAGER, Items.COBBLESTONE, "RESOURCE_VILLAGER_SPAWN_EGG", 3),
            egg("resource_villager_easy", ModItems.RESOURCE_VILLAGER_EASY_SPAWN_EGG, ModEntityTypes.RESOURCE_VILLAGER_EASY, Items.COBBLESTONE, "RESOURCE_VILLAGER_EASY_SPAWN_EGG", 3),
            egg("healer_turret", ModItems.HEALER_TURRET_SPAWN_EGG, ModEntityTypes.HEALER_TURRET, Items.GOLD_BLOCK, "HEALER_TURRET_SPAWN_EGG", 1),
            egg("bee_summoner_turret", ModItems.BEE_TURRET_SPAWN_EGG, ModEntityTypes.BEE_SUMMONER_TURRET, Items.GOLD_BLOCK, "BEE_TURRET_SPAWN_EGG", 1),
            egg("trident_turret", ModItems.TRIDENT_TURRET_SPAWN_EGG, ModEntityTypes.TRIDENT_TURRET, Items.DIAMOND, "TRIDENT_TURRET_SPAWN_EGG", 4),
            egg("plasma_wizard", ModItems.PLASMA_WIZARD_SPAWN_EGG, ModEntityTypes.PLASMA_WIZARD, Items.DIAMOND, "PLASMA_WIZARD_SPAWN_EGG", 4),
            egg("tanker_turret", ModItems.TANKER_TURRET_SPAWN_EGG, ModEntityTypes.TANKER_TURRET, Items.IRON_BLOCK, "TANKER_TURRET_SPAWN_EGG", 1),
            egg("lightning_wizard", ModItems.LIGHTNING_WIZARD_SPAWN_EGG, ModEntityTypes.LIGHTNING_WIZARD, Items.AMETHYST_BLOCK, "LIGHTNING_WIZARD_SPAWN_EGG", 1),
            egg("iron_golem_turret", ModItems.IRON_GOLEM_TURRET_SPAWN_EGG, ModEntityTypes.IRON_GOLEM_TURRET, Items.IRON_BLOCK, "IRON_GOLEM_TURRET_SPAWN_EGG", 2),
            new Egg("snow_golem_turret", ModItems.SNOW_GOLEM_TURRET_SPAWN_EGG, ModEntityTypes.SNOW_GOLEM_TURRET, () -> List.of(
                    List.of(new ItemStack(Items.SNOW_BLOCK, TurretConfig.eggCost("SNOW_GOLEM_TURRET_SPAWN_EGG", 4)), new ItemStack(Items.CARVED_PUMPKIN)),
                    List.of(new ItemStack(Items.EMERALD, 8)))),
            new Egg("trap_turret", TrapsItems.TURRET_EGG, TrapsEntities.TRAP_TURRET, () -> List.of(List.of(new ItemStack(Items.DIAMOND, TrapsConfig.TURRET_PRICE.get())))));

    public static final List<Tokens> TOKENS = List.of(
            new Tokens("villager_turret", ModItems.TURRET_POINT_TOKEN_LOW, ModItems.TURRET_POINT_TOKEN_MID, ModItems.TURRET_POINT_TOKEN_HIGH),
            new Tokens("trident_turret", ModItems.TRIDENT_POINT_TOKEN_LOW, ModItems.TRIDENT_POINT_TOKEN_MID, ModItems.TRIDENT_POINT_TOKEN_HIGH),
            new Tokens("tanker_turret", ModItems.TANKER_POINT_TOKEN_LOW, ModItems.TANKER_POINT_TOKEN_MID, ModItems.TANKER_POINT_TOKEN_HIGH),
            new Tokens("healer_turret", ModItems.HEALER_POINT_TOKEN_LOW, ModItems.HEALER_POINT_TOKEN_MID, ModItems.HEALER_POINT_TOKEN_HIGH),
            new Tokens("lightning_wizard", ModItems.LIGHTNING_POINT_TOKEN_LOW, ModItems.LIGHTNING_POINT_TOKEN_MID, ModItems.LIGHTNING_POINT_TOKEN_HIGH),
            new Tokens("plasma_wizard", ModItems.PLASMA_POINT_TOKEN_LOW, ModItems.PLASMA_POINT_TOKEN_MID, ModItems.PLASMA_POINT_TOKEN_HIGH),
            new Tokens("bee_summoner_turret", ModItems.BEE_POINT_TOKEN_LOW, ModItems.BEE_POINT_TOKEN_MID, ModItems.BEE_POINT_TOKEN_HIGH),
            new Tokens("iron_golem_turret", ModItems.IRON_GOLEM_POINT_TOKEN_LOW, ModItems.IRON_GOLEM_POINT_TOKEN_MID, ModItems.IRON_GOLEM_POINT_TOKEN_HIGH),
            new Tokens("snow_golem_turret", ModItems.SNOW_GOLEM_POINT_TOKEN_LOW, ModItems.SNOW_GOLEM_POINT_TOKEN_MID, ModItems.SNOW_GOLEM_POINT_TOKEN_HIGH));

    public static final List<Tool> TOOLS = Stream.concat(Arrays.stream(TrapKind.values()).map(kind -> new Tool(kind.id, List.of(TrapsItems.TRAPS.get(kind)))), Stream.of(
            new Tool("signal_golem", TrapsItems.GOLEM_SIGNALS),
            new Tool("signal_arrow", List.of(TrapsItems.ARROW_SIGNAL)),
            new Tool("repair_kit", List.of(TrapsItems.REPAIR_KIT)),
            new Tool("mystery_egg", List.of(TrapsItems.MYSTERY_EGG)))).toList();

    /** 앞의 여섯은 에메랄드로 사기, 다음 둘은 에메랄드로 바꾸기, 나머지는 압축 */
    public static final List<Trade> BARTER = List.of(
            trade(Items.EMERALD, 1, Items.IRON_INGOT, 4),
            trade(Items.EMERALD, 1, Items.GOLD_INGOT, 1),
            trade(Items.EMERALD, 4, Items.DIAMOND, 1),
            trade(Items.EMERALD, 1, Items.AMETHYST_BLOCK, 1),
            trade(Items.EMERALD, 1, Items.COBBLESTONE, 16),
            trade(Items.EMERALD, 1, Items.OAK_PLANKS, 16),
            trade(Items.EXPERIENCE_BOTTLE, 4, Items.EMERALD, 1),
            trade(Items.ROTTEN_FLESH, 32, Items.EMERALD, 1),
            new Trade(() -> new ItemStack(Items.EMERALD_BLOCK, 9), () -> new ItemStack(ModItems.CONDENSED_EMERALD.get())),
            new Trade(() -> new ItemStack(ModItems.CONDENSED_EMERALD.get()), () -> new ItemStack(Items.EMERALD_BLOCK, 9)));

    private ShopCatalog() {}

    private static Egg egg(String id, Supplier<? extends Item> egg, Supplier<? extends EntityType<? extends LivingEntity>> entity, Item cost, String configKey, int fallback) {
        return new Egg(id, egg, entity, () -> List.of(List.of(new ItemStack(cost, TurretConfig.eggCost(configKey, fallback)))));
    }

    private static Trade trade(ItemLike cost, int costCount, ItemLike result, int resultCount) {
        return new Trade(() -> new ItemStack(cost, costCount), () -> new ItemStack(result, resultCount));
    }

    /** 투사체를 이 단계로 올리는 값 */
    public static List<ItemStack> shotPrice(int stage) {
        int count = switch (stage) {
            case ShotUpgrades.ENHANCED -> ScreensConfig.SHOT_ENHANCED_PRICE.get();
            case ShotUpgrades.PLUS -> ScreensConfig.SHOT_PLUS_PRICE.get();
            default -> ScreensConfig.SHOT_PERMANENT_PRICE.get();
        };
        return List.of(new ItemStack(ModItems.CONDENSED_EMERALD.get(), count));
    }
}
