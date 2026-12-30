package changmin.changmin_villager_turret.rewards;

import changmin.changmin_villager_turret.allies.hero.AllySummons;
import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Material;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/** 보상 상자, 토큰, 열쇠, 훈장, 조각상, 보물, 황금 왕좌. 이 묶음의 등록과 설정은 모두 이 패키지 안에서 합니다. */
public final class RewardsModule {

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, changmin_villager_turret.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, changmin_villager_turret.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITIES, changmin_villager_turret.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITIES, changmin_villager_turret.MODID);

    public static final CreativeModeTab TAB = new CreativeModeTab(changmin_villager_turret.MODID + ".rewards") {
        @Override
        public ItemStack makeIcon() {
            return new ItemStack(GOLDEN_KEY.get());
        }
    };

    // ── 쓰는 물건 ──
    public static final RegistryObject<Item> UNIVERSAL_TOKEN_LOW = item("universal_token_low", p -> new UniversalTokenItem(p, 0));
    public static final RegistryObject<Item> UNIVERSAL_TOKEN_MID = item("universal_token_mid", p -> new UniversalTokenItem(p, 1));
    public static final RegistryObject<Item> UNIVERSAL_TOKEN_HIGH = item("universal_token_high", p -> new UniversalTokenItem(p, 2));
    public static final RegistryObject<Item> GOLDEN_KEY = item("golden_key", PropItem::new);
    public static final RegistryObject<Item> COURAGE_MEDAL = item("courage_medal", PropItem::new);
    public static final RegistryObject<Item> TREASURE_SACK = item("treasure_sack", TreasureSackItem::new);
    public static final RegistryObject<Item> BOSS_HORN = item("boss_horn", p -> new PropItem(p.rarity(Rarity.RARE)));
    public static final RegistryObject<Item> APOSTLE_CROWN = item("apostle_crown", p -> new PropItem(p.rarity(Rarity.RARE)));
    public static final RegistryObject<Item> HERO_TICKET_HEALER = item("hero_ticket_healer", p -> new HeroTicketItem(p.rarity(Rarity.RARE), AllySummons::healerHero));
    public static final RegistryObject<Item> HERO_TICKET_GODDESS = item("hero_ticket_goddess", p -> new HeroTicketItem(p.rarity(Rarity.RARE), AllySummons::goddessOfFlame));

    // ── 쌓는 보물 ──
    public static final RegistryObject<Block> CARVED_GOLD_BLOCK = block("carved_gold_block",
            () -> new Block(gold().strength(3.0F, 6.0F)), Rarity.UNCOMMON);
    public static final RegistryObject<Block> CARVED_DIAMOND_BLOCK = block("carved_diamond_block",
            () -> new Block(diamond().strength(5.0F, 6.0F)), Rarity.RARE);

    // ── 세워 두는 보물 (모델 크기에 맞춘 상자, 1/16블록) ──
    public static final RegistryObject<Block> GOLD_COIN_PILE = prop("gold_coin_pile", gold(), 16, 8);
    public static final RegistryObject<Block> GOLD_LANTERN = block("gold_lantern",
            () -> new GoldLanternBlock(gold().lightLevel(state -> 15)), Rarity.UNCOMMON);
    public static final RegistryObject<Block> GOLD_GUARDIAN_STATUE = prop("gold_guardian_statue", gold(), 14, 24);
    public static final RegistryObject<Block> DIAMOND_CLUSTER = prop("diamond_cluster", diamond().lightLevel(state -> 6), 14, 18);
    public static final RegistryObject<Block> DIAMOND_THRONE = block("diamond_throne",
            () -> new SeatBlock(diamond(), 16, 14, 0.42D), Rarity.RARE);
    public static final RegistryObject<Block> BRILLIANT_DIAMOND = prop("brilliant_diamond", diamond().lightLevel(state -> 6), 12, 17);

    // ── 효과가 있는 조각상 8개 ──
    public static final Map<StatueKind, RegistryObject<Block>> STATUES = new EnumMap<>(StatueKind.class);
    // ── 터렛 미니 동상 11개 (터렛 등록 이름 → 동상) ──
    public static final Map<String, RegistryObject<Block>> MINI_STATUES = new LinkedHashMap<>();
    public static final List<RegistryObject<Block>> VICTORY_FLAGS = new ArrayList<>();

    static {
        for (StatueKind kind : StatueKind.values()) {
            STATUES.put(kind, block(kind.id(), () -> new StatueBlock(gold(), kind), Rarity.RARE));
        }
        mini("villager_turret", "villager");
        mini("trident_turret", "trident");
        mini("tanker_turret", "tanker");
        mini("healer_turret", "totem");
        mini("lightning_wizard", "lightning");
        mini("plasma_wizard", "plasma");
        mini("bee_summoner_turret", "bee");
        mini("iron_golem_turret", "iron_golem");
        mini("snow_golem_turret", "snow_golem");
        mini("resource_villager", "resource");
        mini("resource_villager_easy", "resource_easy");
        for (int stage = 1; stage <= 3; stage++) {
            int s = stage;
            VICTORY_FLAGS.add(block("victory_flag_" + stage, () -> new VictoryFlagBlock(gold(), s), Rarity.UNCOMMON));
        }
    }

    public static final RegistryObject<Block> REVIVAL_BELL = block("revival_bell", () -> new RevivalBellBlock(gold()), Rarity.RARE);
    public static final RegistryObject<Block> GOLDEN_THRONE = block("golden_throne",
            () -> new GoldenThroneBlock(gold().lightLevel(state -> 7).strength(3.0F, 1200.0F)), Rarity.EPIC);

    // ── 블록 엔티티 ──
    public static final RegistryObject<BlockEntityType<PropBlockEntity>> PROP_ENTITY = BLOCK_ENTITIES.register("reward_prop", () -> {
        List<Block> blocks = new ArrayList<>(List.of(GOLD_COIN_PILE.get(), GOLD_LANTERN.get(), GOLD_GUARDIAN_STATUE.get(),
                DIAMOND_CLUSTER.get(), DIAMOND_THRONE.get(), BRILLIANT_DIAMOND.get()));
        MINI_STATUES.values().forEach(b -> blocks.add(b.get()));
        return BlockEntityType.Builder.of(PropBlockEntity::simple, blocks.toArray(new Block[0])).build(null);
    });
    public static final RegistryObject<BlockEntityType<StatueBlockEntity>> STATUE_ENTITY = BLOCK_ENTITIES.register("reward_statue",
            () -> BlockEntityType.Builder.of(StatueBlockEntity::new, STATUES.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    public static final RegistryObject<BlockEntityType<VictoryFlagBlockEntity>> FLAG_ENTITY = BLOCK_ENTITIES.register("victory_flag",
            () -> BlockEntityType.Builder.of(VictoryFlagBlockEntity::new, VICTORY_FLAGS.stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    public static final RegistryObject<BlockEntityType<RevivalBellBlockEntity>> BELL_ENTITY = BLOCK_ENTITIES.register("revival_bell",
            () -> BlockEntityType.Builder.of(RevivalBellBlockEntity::new, REVIVAL_BELL.get()).build(null));
    public static final RegistryObject<BlockEntityType<GoldenThroneBlockEntity>> THRONE_ENTITY = BLOCK_ENTITIES.register("golden_throne",
            () -> BlockEntityType.Builder.of(GoldenThroneBlockEntity::new, GOLDEN_THRONE.get()).build(null));

    // ── 엔티티 ──
    public static final RegistryObject<EntityType<RewardChestEntity>> REWARD_CHEST = ENTITY_TYPES.register("reward_chest",
            () -> EntityType.Builder.<RewardChestEntity>of(RewardChestEntity::new, MobCategory.MISC)
                    .sized(1.2F, 0.95F).fireImmune().clientTrackingRange(8).updateInterval(10).build("reward_chest"));
    public static final RegistryObject<EntityType<SeatEntity>> SEAT = ENTITY_TYPES.register("reward_seat",
            () -> EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC)
                    .sized(0.1F, 0.1F).fireImmune().noSave().noSummon().clientTrackingRange(8).build("reward_seat"));

    private RewardsModule() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITY_TYPES.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        RewardsNetwork.register();
        registerConfig(RewardsConfig.SPEC);
    }

    /** serverconfig/changmin_villager_turret-rewards.toml 로 저장됩니다. */
    private static void registerConfig(ForgeConfigSpec spec) {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, spec, changmin_villager_turret.MODID + "-rewards.toml");
    }

    // ───────────────────── 등록 도우미 ─────────────────────

    private static BlockBehaviour.Properties gold() {
        return BlockBehaviour.Properties.of(Material.METAL).strength(1.5F, 6.0F).sound(SoundType.METAL);
    }

    private static BlockBehaviour.Properties diamond() {
        return BlockBehaviour.Properties.of(Material.METAL).strength(1.5F, 6.0F).sound(SoundType.AMETHYST);
    }

    private static RegistryObject<Item> item(String name, Function<Item.Properties, Item> factory) {
        return ITEMS.register(name, () -> factory.apply(new Item.Properties().tab(TAB)));
    }

    private static <B extends Block> RegistryObject<Block> block(String name, Supplier<B> factory, Rarity rarity) {
        RegistryObject<Block> block = BLOCKS.register(name, factory);
        ITEMS.register(name, () -> {
            Item.Properties properties = new Item.Properties().tab(TAB).rarity(rarity);
            return block.get() instanceof PropBlock ? new PropBlockItem(block.get(), properties) : new BlockItem(block.get(), properties);
        });
        return block;
    }

    private static RegistryObject<Block> prop(String name, BlockBehaviour.Properties properties, int width, int height) {
        return block(name, () -> new PropBlock(properties, width, height), Rarity.UNCOMMON);
    }

    private static void mini(String turret, String statue) {
        MINI_STATUES.put(turret, prop("mini_statue_" + statue, gold(), 10, 16));
    }
}
