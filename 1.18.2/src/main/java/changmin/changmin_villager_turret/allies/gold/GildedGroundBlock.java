package changmin.changmin_villager_turret.allies.gold;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Supplier;

/** 황금이 된 땅. 4x4칸이 한 무늬라 자리(px, pz)로 그림을 고르고, 위가 트인 칸(cap)만 울퉁불퉁한 윗면을 씁니다. */
public class GildedGroundBlock extends GildedBlock {

    public static final BooleanProperty CAP = BooleanProperty.create("cap");
    public static final IntegerProperty PX = IntegerProperty.create("px", 0, 3);
    public static final IntegerProperty PZ = IntegerProperty.create("pz", 0, 3);

    /** 윗면이 높고 낮아서, 이 높이까지만 옆 블록의 면을 가립니다. */
    private static final VoxelShape CAP_COVER = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 11.0D, 16.0D);

    public GildedGroundBlock(Properties properties, Supplier<BlockState> fallback) {
        super(properties, fallback);
        this.registerDefaultState(this.stateDefinition.any().setValue(CAP, true).setValue(PX, 0).setValue(PZ, 0));
    }

    public BlockState at(BlockGetter level, BlockPos pos) {
        return this.defaultBlockState().setValue(PX, pos.getX() & 3).setValue(PZ, pos.getZ() & 3)
                .setValue(CAP, !covers(level, pos.above()));
    }

    /** 아래 블록의 윗면을 완전히 덮는 칸인지. 황금 땅은 윗면이 울퉁불퉁해도 바닥은 꽉 차 있습니다. */
    static boolean covers(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof GildedGroundBlock || state.isSolidRender(level, pos);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CAP, PX, PZ);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return side == Direction.UP ? state.setValue(CAP, !covers(level, neighborPos)) : state;
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(CAP) ? CAP_COVER : Shapes.block();
    }

    @Override public boolean useShapeForLightOcclusion(BlockState state) { return state.getValue(CAP); }
}
