package changmin.changmin_villager_turret.combat.ground;

import changmin.changmin_villager_turret.combat.CombatModule;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.level.material.MaterialColor;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 땅 블록 두 벌(영구동토, 독버섯 땅)과 그 위의 장식 */
public final class CombatBlocks {

    /** 테두리 픽셀이 비치는 렌더 방식을 쓰는 블록 */
    public static final List<RegistryObject<Block>> CUTOUT = new ArrayList<>();

    // ── 영구동토 ──
    public static final RegistryObject<Block> PERMAFROST = cutout("permafrost", () -> GroundBlock.wide(ice(0).friction(0.8F), GroundEffect.FROST));
    public static final RegistryObject<Block> PERMAFROST_DEEP = block("permafrost_deep", () -> GroundBlock.wide(ice(9).friction(0.8F), GroundEffect.FROST));
    public static final RegistryObject<Block> PERMAFROST_EDGE = cutout("permafrost_edge", () -> new EdgeBlock(ice(0).sound(SoundType.SNOW), GroundEffect.NONE));
    public static final RegistryObject<Block> ICE_PEAK = cutout("ice_peak", () -> new DecorBlock(iceDecor(13), 10.0D, 16.0D, true, () -> CombatBlocks.ICE_PEAK_TOP.get(), 1));
    public static final RegistryObject<Block> ICE_PEAK_TOP = part("ice_peak_top", () -> new DecorBlock.Top(iceDecor(12), 10.0D, 16.0D, ICE_PEAK, 1));
    public static final RegistryObject<Block> ICE_HEART = cutout("ice_heart", () -> new DecorBlock(iceDecor(13), 14.0D, 16.0D, true, () -> CombatBlocks.ICE_HEART_TOP.get(), 2));
    public static final RegistryObject<Block> ICE_HEART_TOP = part("ice_heart_top", () -> new DecorBlock.Top(iceDecor(12), 12.0D, 16.0D, ICE_HEART, 2));
    public static final RegistryObject<Block> ICE_CLUSTER = cutout("ice_cluster", () -> new DecorBlock(iceDecor(11), 13.0D, 16.0D));
    public static final RegistryObject<Block> ICE_SHARD = cutout("ice_shard", () -> new DecorBlock(iceDecor(8), 10.0D, 12.0D));
    public static final RegistryObject<Block> ICE_CROWN = cutout("ice_crown", () -> new DecorBlock(iceDecor(9), 12.0D, 12.0D));
    public static final RegistryObject<Block> ICE_FLOE = cutout("ice_floe", () -> new DecorBlock(iceDecor(0), 14.0D, 3.0D));
    public static final RegistryObject<Block> ICE_RAFT = cutout("ice_raft", () -> new DecorBlock(iceDecor(5), 14.0D, 3.0D));
    public static final RegistryObject<Block> SNOW_DRIFT = cutout("snow_drift", () -> new DecorBlock(iceDecor(0).sound(SoundType.SNOW), 14.0D, 4.0D));
    public static final RegistryObject<Block> FROST_GRASS = cutout("frost_grass", () -> new DecorBlock(iceDecor(0).sound(SoundType.GRASS), 12.0D, 6.0D));
    public static final RegistryObject<Block> FROST_FLOWER = cutout("frost_flower", () -> new DecorBlock(iceDecor(0), 12.0D, 10.0D));
    public static final RegistryObject<Block> ICICLE = cutout("icicle", () -> new WallDecorBlock(iceDecor(7)));

    // ── 독버섯 땅 ──
    public static final RegistryObject<Block> TOADSTOOL_SOIL = cutout("toadstool_soil", () -> GroundBlock.narrow(fungus(0), GroundEffect.SOIL));
    public static final RegistryObject<Block> POISON_POOL = cutout("poison_pool", () -> new PoolBlock(fungus(12).sound(SoundType.SLIME_BLOCK).noOcclusion()));
    public static final RegistryObject<Block> TOADSTOOL_EDGE = cutout("toadstool_edge", () -> new EdgeBlock(fungus(0), GroundEffect.NONE));
    public static final RegistryObject<Block> GIANT_TOADSTOOL_STEM = cutout("giant_toadstool_stem", () -> new DecorBlock(fungusDecor(0), 10.0D, 16.0D, true, () -> CombatBlocks.GIANT_TOADSTOOL_CAP.get(), 1));
    public static final RegistryObject<Block> GIANT_TOADSTOOL_CAP = part("giant_toadstool_cap", () -> new DecorBlock.Top(fungusDecor(0), 16.0D, 16.0D, GIANT_TOADSTOOL_STEM, 1));
    public static final RegistryObject<Block> GREAT_TOADSTOOL = cutout("great_toadstool", () -> new DecorBlock(fungusDecor(0), 14.0D, 16.0D));
    public static final RegistryObject<Block> TOADSTOOLS = cutout("toadstools", () -> new DecorBlock(fungusDecor(0), 13.0D, 13.0D));
    public static final RegistryObject<Block> TOADSTOOL_SPROUT = cutout("toadstool_sprout", () -> new DecorBlock(fungusDecor(0), 12.0D, 7.0D));
    public static final RegistryObject<Block> SPORE_POD = cutout("spore_pod", () -> new DecorBlock(fungusDecor(13), 12.0D, 11.0D));
    public static final RegistryObject<Block> MYCO_MOUND = cutout("myco_mound", () -> new DecorBlock(fungusDecor(0), 14.0D, 6.0D));
    public static final RegistryObject<Block> SPORE_STALK = cutout("spore_stalk", () -> new DecorBlock(fungusDecor(0), 8.0D, 11.0D));
    public static final RegistryObject<Block> ROOT_BRIDGE = cutout("root_bridge", () -> new DecorBlock(fungusDecor(0), 14.0D, 6.0D));
    public static final RegistryObject<Block> MYCO_BRIDGE = cutout("myco_bridge", () -> new DecorBlock(fungusDecor(0), 14.0D, 6.0D));
    public static final RegistryObject<Block> GOO_DRIP = cutout("goo_drip", () -> new WallDecorBlock(fungusDecor(9)));
    public static final RegistryObject<Block> SHELF_FUNGUS = cutout("shelf_fungus", () -> new WallDecorBlock(fungusDecor(0)));

    private CombatBlocks() {}

    /** 등록을 시작합니다. (클래스를 불러오기만 하면 됩니다) */
    public static void init() {}

    private static BlockBehaviour.Properties ice(int light) {
        return BlockBehaviour.Properties.of(Material.ICE_SOLID, MaterialColor.ICE).strength(0.8F).sound(SoundType.GLASS).lightLevel(state -> light);
    }

    private static BlockBehaviour.Properties fungus(int light) {
        return BlockBehaviour.Properties.of(Material.GRASS, MaterialColor.WARPED_NYLIUM).strength(0.6F).sound(SoundType.NYLIUM).lightLevel(state -> light);
    }

    private static BlockBehaviour.Properties iceDecor(int light) {
        return ice(light).strength(0.2F).noOcclusion();
    }

    private static BlockBehaviour.Properties fungusDecor(int light) {
        return fungus(light).strength(0.2F).sound(SoundType.FUNGUS).noOcclusion();
    }

    private static RegistryObject<Block> block(String name, Supplier<Block> factory) {
        RegistryObject<Block> block = CombatModule.BLOCKS.register(name, factory);
        CombatModule.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties().tab(CreativeModeTab.TAB_DECORATIONS)));
        return block;
    }

    private static RegistryObject<Block> cutout(String name, Supplier<Block> factory) {
        RegistryObject<Block> block = block(name, factory);
        CUTOUT.add(block);
        return block;
    }

    /** 아이템이 없는 윗부분 */
    private static RegistryObject<Block> part(String name, Supplier<Block> factory) {
        RegistryObject<Block> block = CombatModule.BLOCKS.register(name, factory);
        CUTOUT.add(block);
        return block;
    }
}
