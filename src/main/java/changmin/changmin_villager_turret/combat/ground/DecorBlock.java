package changmin.changmin_villager_turret.combat.ground;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Supplier;

/**
 * 땅 위에 놓는 장식. 큰 것은 윗부분이 따로 있어서 함께 놓이고 함께 부서집니다.
 * 독 웅덩이처럼 윗면이 낮은 땅에도 놓을 수 있습니다.
 */
public class DecorBlock extends Block {

    private final VoxelShape shape;
    private final boolean solid;
    @Nullable
    private final Supplier<Block> top;
    private final int topOffset;

    /** 낮은 장식 */
    public DecorBlock(Properties properties, double width, double height) {
        this(properties, width, height, false, null, 0);
    }

    /** top: 윗부분 블록, topOffset: 몇 칸 위인지 */
    public DecorBlock(Properties properties, double width, double height, boolean solid, @Nullable Supplier<Block> top, int topOffset) {
        super(solid ? properties : properties.noCollission());
        this.shape = Block.box(8.0D - width / 2.0D, 0.0D, 8.0D - width / 2.0D, 8.0D + width / 2.0D, height, 8.0D + width / 2.0D);
        this.solid = solid;
        this.top = top;
        this.topOffset = topOffset;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shape;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.solid ? this.shape : Shapes.empty();
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.getBlock() instanceof PatternedGround || below.isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        return side == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        this.placeTop(level, pos);
    }

    /** 자리가 비어 있으면 윗부분을 놓습니다. */
    public void placeTop(LevelAccessor level, BlockPos pos) {
        if (this.top == null) return;
        for (int i = 1; i <= this.topOffset; i++) if (!level.isEmptyBlock(pos.above(i))) return;
        level.setBlock(pos.above(this.topOffset), this.top.get().defaultBlockState(), Block.UPDATE_ALL);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        super.onRemove(state, level, pos, next, moved);
        if (this.top == null || next.is(this)) return;
        BlockPos above = pos.above(this.topOffset);
        if (level.getBlockState(above).is(this.top.get())) level.destroyBlock(above, false);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootContext.Builder loot) {
        return List.of(new ItemStack(this));
    }

    /** 큰 장식의 윗부분. 아이템이 없고 아래가 부서지면 함께 사라집니다. */
    public static class Top extends DecorBlock {
        private final Supplier<Block> bottom;
        private final int offset;

        public Top(Properties properties, double width, double height, Supplier<Block> bottom, int offset) {
            super(properties, width, height, true, null, 0);
            this.bottom = bottom;
            this.offset = offset;
        }

        @Override
        public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.below(this.offset)).is(this.bottom.get());
        }

        @Override
        public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
            return new ItemStack(this.bottom.get());
        }

        @Override
        public void playerDestroy(Level level, net.minecraft.world.entity.player.Player player, BlockPos pos, BlockState state,
                                  @Nullable net.minecraft.world.level.block.entity.BlockEntity entity, ItemStack tool) {
            super.playerDestroy(level, player, pos, state, entity, tool);
            BlockPos below = pos.below(this.offset);
            if (level.getBlockState(below).is(this.bottom.get())) level.destroyBlock(below, true, player);
        }

        @Override
        public List<ItemStack> getDrops(BlockState state, LootContext.Builder loot) {
            return List.of();
        }
    }
}
