package changmin.changmin_villager_turret.allies.gold;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * 원래 땅 위로 옆 칸의 녹은 금이 흘러넘친 가장자리. 맞닿은 황금 땅이 없어지면 원래 블록으로 돌아갑니다.
 * 바탕(base)만 보면 원래 블록을 알 수 있어서 따로 기억하지 않습니다.
 */
public class GildedEdgeBlock extends GildedBlock {

    public enum Base implements StringRepresentable {
        GRASS(Blocks.GRASS_BLOCK), DIRT(Blocks.DIRT), STONE(Blocks.STONE), SAND(Blocks.SAND), WOOD(Blocks.OAK_PLANKS), LOG(Blocks.OAK_LOG);

        private final BlockState block;

        Base(Block block) { this.block = block.defaultBlockState(); }

        @Override public String getSerializedName() { return this.name().toLowerCase(Locale.ROOT); }

        /** 그림이 똑같은 블록일 때만 가장자리를 씌웁니다. */
        @Nullable
        static Base of(BlockState state) {
            for (Base base : values()) if (base.block == state) return base;
            return null;
        }
    }

    public static final EnumProperty<Base> BASE = EnumProperty.create("base", Base.class);

    public GildedEdgeBlock(Properties properties) {
        super(properties, Blocks.GRASS_BLOCK::defaultBlockState);
        BlockState state = this.stateDefinition.any().setValue(BASE, Base.GRASS);
        for (Direction side : Direction.Plane.HORIZONTAL) state = state.setValue(side(side), false);
        this.registerDefaultState(state);
    }

    private static BooleanProperty side(Direction direction) {
        return PipeBlock.PROPERTY_BY_DIRECTION.get(direction);
    }

    /** 이 칸에 어울리는 가장자리. 황금 땅과 맞닿지 않았거나 씌울 수 없는 블록이면 null */
    @Nullable
    BlockState flowOver(BlockGetter level, BlockPos pos, BlockState original) {
        Base base = Base.of(original);
        if (base == null || GildedGroundBlock.covers(level, pos.above())) return null;
        BlockState state = this.defaultBlockState().setValue(BASE, base);
        boolean any = false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            boolean gold = level.getBlockState(pos.relative(side)).getBlock() instanceof GildedGroundBlock;
            state = state.setValue(side(side), gold);
            any |= gold;
        }
        return any ? state : null;
    }

    @Override public BlockState fallback(BlockState state) { return state.getValue(BASE).block; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BASE);
        for (Direction side : Direction.Plane.HORIZONTAL) builder.add(side(side));
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        BlockState next = this.flowOver(level, pos, this.fallback(state));
        return next != null ? next : this.fallback(state);
    }
}
