package changmin.changmin_villager_turret.allies.gold;

import changmin.changmin_villager_turret.allies.AlliesModule;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.level.material.MaterialColor;
import net.minecraftforge.registries.RegistryObject;

/** 황금 땅 블록과 장식. 등록 이름은 도안의 blockstates 파일 이름과 같습니다. */
public final class GoldBlocks {

    public static final RegistryObject<GildedGroundBlock> GILDED_GRASS = ground("gilded_grass", Blocks.GRASS_BLOCK, 0.6F);
    public static final RegistryObject<GildedGroundBlock> GILDED_DIRT = ground("gilded_dirt", Blocks.DIRT, 0.5F);
    public static final RegistryObject<GildedGroundBlock> GILDED_STONE = ground("gilded_stone", Blocks.STONE, 1.5F);
    public static final RegistryObject<GildedGroundBlock> GILDED_SAND = ground("gilded_sand", Blocks.SAND, 0.5F);
    public static final RegistryObject<GildedGroundBlock> GILDED_WOOD = ground("gilded_wood", Blocks.OAK_PLANKS, 2.0F);
    public static final RegistryObject<GildedEdgeBlock> GILDED_EDGE = AlliesModule.BLOCKS.register("gilded_edge",
            () -> new GildedEdgeBlock(gold(0.6F)));

    public static final RegistryObject<GildedLogBlock> GILDED_LOG = AlliesModule.BLOCKS.register("gilded_log",
            () -> new GildedLogBlock(gold(2.0F)));
    public static final RegistryObject<GildedLeavesBlock> GILDED_LEAVES = AlliesModule.BLOCKS.register("gilded_leaves",
            () -> new GildedLeavesBlock(gold(0.2F).noOcclusion().isSuffocating(GoldBlocks::never).isViewBlocking(GoldBlocks::never)
                    .isValidSpawn((state, level, pos, type) -> false)));
    public static final RegistryObject<GildedChestBlock> GILDED_CHEST = AlliesModule.BLOCKS.register("gilded_chest",
            () -> new GildedChestBlock(gold(2.5F).noOcclusion()));

    public static final RegistryObject<GoldDecoBlock> GOLD_TUFT = deco("gold_tuft", 12.0D, 12.0D);
    public static final RegistryObject<GoldDecoBlock> GOLD_FLOWER = deco("gold_flower", 8.0D, 12.0D);
    public static final RegistryObject<GoldDecoBlock> GOLD_CLUSTER = deco("gold_cluster", 12.0D, 12.0D);
    public static final RegistryObject<GoldDecoBlock> GOLD_HEART = deco("gold_heart", 12.0D, 14.0D);
    public static final RegistryObject<GoldDecoBlock> GOLD_PEBBLES = deco("gold_pebbles", 12.0D, 4.0D);
    public static final RegistryObject<GoldDripBlock> GOLD_DRIP = AlliesModule.BLOCKS.register("gold_drip",
            () -> new GoldDripBlock(gold(0.2F).noOcclusion().noCollission()));

    private GoldBlocks() {}

    /** 클래스를 불러 위의 등록을 실행시킵니다. */
    public static void init() {}

    private static RegistryObject<GildedGroundBlock> ground(String name, Block original, float strength) {
        return AlliesModule.BLOCKS.register(name, () -> new GildedGroundBlock(gold(strength), original::defaultBlockState));
    }

    private static RegistryObject<GoldDecoBlock> deco(String name, double width, double height) {
        return AlliesModule.BLOCKS.register(name, () -> new GoldDecoBlock(gold(0.1F).noOcclusion().noCollission(), width, height));
    }

    private static Properties gold(float strength) {
        return Properties.of(Material.STONE, MaterialColor.GOLD).strength(strength).sound(SoundType.METAL);
    }

    private static boolean never(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }
}
