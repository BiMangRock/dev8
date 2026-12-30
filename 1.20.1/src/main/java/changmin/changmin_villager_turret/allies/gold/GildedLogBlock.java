package changmin.changmin_villager_turret.allies.gold;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 황금이 된 통나무 */
public class GildedLogBlock extends GildedBlock {

    public static final EnumProperty<Direction.Axis> AXIS = RotatedPillarBlock.AXIS;

    public GildedLogBlock(Properties properties) {
        super(properties, Blocks.OAK_LOG::defaultBlockState);
        this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.Y));
    }

    @Override
    public BlockState fallback(BlockState state) {
        return super.fallback(state).setValue(AXIS, state.getValue(AXIS));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }

    /** 도안의 줄기가 한 칸보다 조금 가늘어서 옆 블록의 면을 가리면 안 됩니다. */
    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }
}
