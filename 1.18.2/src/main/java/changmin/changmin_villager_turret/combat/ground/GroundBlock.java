package changmin.changmin_villager_turret.combat.ground;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * 영구동토, 깊은 얼음, 독버섯 땅. 무늬가 여러 칸에 걸쳐 이어지도록 좌표를 나눈 나머지를 상태로 갖습니다.
 * 위가 막히면 땅속 모습(cap=false)으로 바뀝니다.
 */
public class GroundBlock extends Block implements PatternedGround {

    public static final BooleanProperty CAP = BooleanProperty.create("cap");
    public static final IntegerProperty X8 = IntegerProperty.create("px", 0, 7);
    public static final IntegerProperty Z8 = IntegerProperty.create("pz", 0, 7);
    public static final IntegerProperty X4 = IntegerProperty.create("px", 0, 3);
    public static final IntegerProperty Z4 = IntegerProperty.create("pz", 0, 3);

    private final GroundEffect effect;

    private GroundBlock(Properties properties, GroundEffect effect) {
        super(properties);
        this.effect = effect;
        this.registerDefaultState(this.defaultBlockState().setValue(CAP, true));
    }

    /** 무늬가 8칸마다 되풀이되는 땅 */
    public static GroundBlock wide(Properties properties, GroundEffect effect) {
        return new GroundBlock(properties, effect) {
            @Override public IntegerProperty patternX() { return X8; }
            @Override public IntegerProperty patternZ() { return Z8; }
        };
    }

    /** 무늬가 4칸마다 되풀이되는 땅 */
    public static GroundBlock narrow(Properties properties, GroundEffect effect) {
        return new GroundBlock(properties, effect);
    }

    // 상태 정의는 생성자보다 먼저 불리므로 필드 대신 메서드로 고릅니다
    @Override public IntegerProperty patternX() { return X4; }
    @Override public IntegerProperty patternZ() { return Z4; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CAP, this.patternX(), this.patternZ());
    }

    @Override
    public BlockState stateAt(LevelAccessor level, BlockPos pos) {
        return this.pattern(this.defaultBlockState(), pos).setValue(CAP, this.isOpen(level, pos));
    }

    private boolean isOpen(LevelAccessor level, BlockPos pos) {
        return !level.getBlockState(pos.above()).isSolidRender(level, pos.above())
                && !(level.getBlockState(pos.above()).getBlock() instanceof PatternedGround);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.stateAt(context.getLevel(), context.getClickedPos());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        return side == Direction.UP ? state.setValue(CAP, this.isOpen(level, pos)) : state;
    }

    /** 겉으로 드러난 땅은 울퉁불퉁해서 옆 블록의 면을 가리지 않습니다. */
    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(CAP) ? Shapes.empty() : Shapes.block();
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        this.effect.apply(level, entity);
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootContext.Builder loot) {
        return selfOr(this, new ItemStack(Items.DIRT), loot);
    }

    /** 섬세한 손길이면 자기 자신, 아니면 원래 땅에 가까운 것 */
    static List<ItemStack> selfOr(Block block, ItemStack plain, LootContext.Builder loot) {
        ItemStack tool = loot.getOptionalParameter(LootContextParams.TOOL);
        boolean silk = tool != null && EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, tool) > 0;
        return List.of(silk ? new ItemStack(block) : plain);
    }
}
