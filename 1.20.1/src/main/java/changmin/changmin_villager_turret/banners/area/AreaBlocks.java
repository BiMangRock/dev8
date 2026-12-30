package changmin.changmin_villager_turret.banners.area;

import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.material.MapColor;
import changmin.changmin_villager_turret.banners.BannersModule;
import changmin.changmin_villager_turret.combat.ground.EdgeBlock;
import changmin.changmin_villager_turret.combat.ground.GroundBlock;
import changmin.changmin_villager_turret.combat.ground.GroundEffect;
import changmin.changmin_villager_turret.combat.ground.PoolBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 영역의 겉모습에만 쓰는 블록. 진짜 월드에는 놓이지 않고 화면에서만 원래 블록 대신 보입니다.
 * 모델은 영구동토와 독버섯 땅의 것을 그대로 쓰고, 밟는 느낌은 보통 땅과 같게 했습니다.
 * (미끄럽거나 푹 꺼지면 아군이 걸리고, 서버와 발 높이가 어긋납니다)
 */
public final class AreaBlocks {

    /** 테두리 픽셀이 비치는 렌더 방식을 쓰는 블록 */
    public static final List<RegistryObject<Block>> CUTOUT = new ArrayList<>();

    public static final RegistryObject<Block> PERMAFROST = cutout("permafrost", () -> GroundBlock.wide(ground(SoundType.GLASS, 0), GroundEffect.NONE));
    public static final RegistryObject<Block> PERMAFROST_DEEP = block("permafrost_deep", () -> GroundBlock.wide(ground(SoundType.GLASS, 9), GroundEffect.NONE));
    public static final RegistryObject<Block> PERMAFROST_EDGE = cutout("permafrost_edge", () -> new EdgeBlock(ground(SoundType.SNOW, 0), GroundEffect.NONE));
    public static final RegistryObject<Block> TOADSTOOL_SOIL = cutout("toadstool_soil", () -> GroundBlock.narrow(ground(SoundType.NYLIUM, 0), GroundEffect.NONE));
    public static final RegistryObject<Block> POISON_POOL = cutout("poison_pool", () -> new Pool(ground(SoundType.NYLIUM, 12).noOcclusion()));
    public static final RegistryObject<Block> TOADSTOOL_EDGE = cutout("toadstool_edge", () -> new EdgeBlock(ground(SoundType.NYLIUM, 0), GroundEffect.NONE));

    public static final RegistryObject<Block> ICE_PEAK = decor("ice_peak", 13);
    public static final RegistryObject<Block> ICE_PEAK_TOP = decor("ice_peak_top", 12);
    public static final RegistryObject<Block> ICE_CLUSTER = decor("ice_cluster", 11);
    public static final RegistryObject<Block> ICE_CROWN = decor("ice_crown", 9);
    public static final RegistryObject<Block> ICE_RAFT = decor("ice_raft", 5);
    public static final RegistryObject<Block> ICE_SHARD = decor("ice_shard", 8);
    public static final RegistryObject<Block> ICE_FLOE = decor("ice_floe", 0);
    public static final RegistryObject<Block> FROST_FLOWER = decor("frost_flower", 0);
    public static final RegistryObject<Block> FROST_GRASS = decor("frost_grass", 0);
    public static final RegistryObject<Block> SNOW_DRIFT = decor("snow_drift", 0);
    public static final RegistryObject<Block> ICICLE = cutout("icicle", () -> new WallDecor(look(7)));

    public static final RegistryObject<Block> GIANT_TOADSTOOL_STEM = decor("giant_toadstool_stem", 0);
    public static final RegistryObject<Block> GIANT_TOADSTOOL_CAP = decor("giant_toadstool_cap", 0);
    public static final RegistryObject<Block> GREAT_TOADSTOOL = decor("great_toadstool", 0);
    public static final RegistryObject<Block> TOADSTOOLS = decor("toadstools", 0);
    public static final RegistryObject<Block> TOADSTOOL_SPROUT = decor("toadstool_sprout", 0);
    public static final RegistryObject<Block> SPORE_POD = decor("spore_pod", 13);
    public static final RegistryObject<Block> SPORE_STALK = decor("spore_stalk", 0);
    public static final RegistryObject<Block> MYCO_MOUND = decor("myco_mound", 0);
    public static final RegistryObject<Block> GOO_DRIP = cutout("goo_drip", () -> new WallDecor(look(9)));
    public static final RegistryObject<Block> SHELF_FUNGUS = cutout("shelf_fungus", () -> new WallDecor(look(0)));

    public static final RegistryObject<Block> BURNT_GRASS = decor("burnt_grass", 0);
    public static final RegistryObject<Block> CINDER = decor("cinder", 6);

    /** 풀이나 꽃을 가리는 빈자리 */
    public static final RegistryObject<Block> HIDDEN = block("hidden", () -> new Decor(look(0)) {
        @Override
        public RenderShape getRenderShape(BlockState state) {
            return RenderShape.INVISIBLE;
        }
    });
    /** 갈라진 돌판이 들어갈 자리. 보이지 않고 용암 빛만 냅니다. */
    public static final RegistryObject<Block> PIT = block("pit", Pit::new);

    private AreaBlocks() {}

    /** 등록을 시작합니다. (클래스를 불러오기만 하면 됩니다) */
    public static void init() {}

    /** 화면에서만 쓰는 블록인지 */
    public static boolean isLook(BlockState state) {
        Block block = state.getBlock();
        return block instanceof Decor || block instanceof Pit || block == PERMAFROST.get() || block == PERMAFROST_DEEP.get()
                || block == PERMAFROST_EDGE.get() || block == TOADSTOOL_SOIL.get() || block == POISON_POOL.get() || block == TOADSTOOL_EDGE.get();
    }

    private static BlockBehaviour.Properties ground(SoundType sound, int light) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(0.8F).sound(sound).lightLevel(state -> light).noLootTable();
    }

    private static BlockBehaviour.Properties look(int light) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).replaceable().ignitedByLava().pushReaction(PushReaction.DESTROY).noCollission().noOcclusion().lightLevel(state -> light).noLootTable();
    }

    private static RegistryObject<Block> decor(String name, int light) {
        return cutout(name, () -> new Decor(look(light)));
    }

    private static RegistryObject<Block> cutout(String name, Supplier<Block> factory) {
        RegistryObject<Block> block = block(name, factory);
        CUTOUT.add(block);
        return block;
    }

    private static RegistryObject<Block> block(String name, Supplier<Block> factory) {
        return BannersModule.BLOCKS.register("area_" + name, factory);
    }

    /** 땅 위의 장식. 부딪히지 않고 조준에도 걸리지 않아 뒤의 터렛이나 땅을 그대로 누를 수 있습니다. */
    private static class Decor extends Block {
        Decor(Properties properties) {
            super(properties);
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Shapes.empty();
        }
    }

    private static class WallDecor extends Decor {
        WallDecor(Properties properties) {
            super(properties);
            this.registerDefaultState(this.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(HorizontalDirectionalBlock.FACING);
        }
    }

    /** 그림은 얕지만 발은 원래 땅 높이에 닿는 독 웅덩이 */
    private static class Pool extends PoolBlock {
        Pool(Properties properties) {
            super(properties);
        }

        @Override
        public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Shapes.block();
        }
    }

    public static class Pit extends Block {
        /** 0이면 빛이 없고 3이면 용암만큼 밝습니다. */
        public static final IntegerProperty GLOW = IntegerProperty.create("glow", 0, 3);

        Pit() {
            super(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(0.8F).sound(SoundType.BASALT).noOcclusion().noLootTable()
                    .lightLevel(state -> state.getValue(GLOW) * 5));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(GLOW);
        }

        @Override
        public RenderShape getRenderShape(BlockState state) {
            return RenderShape.INVISIBLE;
        }

        @Override
        public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
            return Shapes.empty();
        }
    }
}
