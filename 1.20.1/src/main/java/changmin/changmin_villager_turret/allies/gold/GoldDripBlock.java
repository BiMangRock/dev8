package changmin.changmin_villager_turret.allies.gold;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/** 언덕 옆면으로 흘러내린 금. facing은 언덕에서 바깥을 보는 쪽입니다. */
public class GoldDripBlock extends GoldDecoBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final Map<Direction, VoxelShape> SHAPES = Map.of(
            Direction.SOUTH, Block.box(0, 0, 0, 16, 16, 3), Direction.NORTH, Block.box(0, 0, 13, 16, 16, 16),
            Direction.EAST, Block.box(0, 0, 0, 3, 16, 16), Direction.WEST, Block.box(13, 0, 0, 16, 16, 16));

    public GoldDripBlock(Properties properties) {
        super(properties, 16.0D, 16.0D);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    @Override protected Direction support(BlockState state) { return state.getValue(FACING).getOpposite(); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }
}
