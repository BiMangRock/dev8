package changmin.changmin_villager_turret.allies.gold;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 황금 땅 위에 돋은 풀, 꽃, 결정, 알갱이. 풀과 꽃이 있던 자리면 캘 때 원래 것이 나옵니다. */
public class GoldDecoBlock extends GildedBlock {

    private final VoxelShape shape;

    public GoldDecoBlock(Properties properties, double width, double height) {
        super(properties, Blocks.AIR::defaultBlockState);
        double edge = (16.0D - width) / 2.0D;
        this.shape = Block.box(edge, 0.0D, edge, 16.0D - edge, height, 16.0D - edge);
    }

    /** 이 칸이 붙어 있는 쪽 */
    protected Direction support(BlockState state) { return Direction.DOWN; }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction side = support(state);
        return level.getBlockState(pos.relative(side)).isFaceSturdy(level, pos.relative(side), side.getOpposite());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return side == support(state) && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shape;
    }

    @Override public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) { return true; }

    @Override public PushReaction getPistonPushReaction(BlockState state) { return PushReaction.DESTROY; }
}
