package changmin.changmin_villager_turret.combat.ground;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.level.storage.loot.LootContext;

import java.util.List;
import java.util.Locale;

/** 바뀐 땅의 가장자리: 원래 블록이 비치고 그 위를 서리나 균사가 조금 덮습니다. stage가 클수록 많이 덮입니다. */
public class EdgeBlock extends Block implements PatternedGround {

    public enum Base implements StringRepresentable {
        GRASS(Blocks.GRASS_BLOCK), DIRT(Blocks.DIRT), STONE(Blocks.STONE), SAND(Blocks.SAND), WOOD(Blocks.OAK_PLANKS);

        public final Block block;

        Base(Block block) {
            this.block = block;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        /** 원래 블록과 가장 비슷한 것 */
        public static Base like(BlockState state) {
            Material material = state.getMaterial();
            if (state.is(Blocks.GRASS_BLOCK) || material == Material.GRASS) return GRASS;
            if (state.is(BlockTags.DIRT) || material == Material.DIRT || material == Material.CLAY) return DIRT;
            if (state.is(BlockTags.SAND) || material == Material.SAND) return SAND;
            if (material == Material.WOOD || material == Material.NETHER_WOOD) return WOOD;
            return STONE;
        }
    }

    public static final EnumProperty<Base> BASE = EnumProperty.create("base", Base.class);
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 1, 3);

    private final GroundEffect effect;

    public EdgeBlock(Properties properties, GroundEffect effect) {
        super(properties);
        this.effect = effect;
        this.registerDefaultState(this.defaultBlockState().setValue(BASE, Base.GRASS).setValue(STAGE, 2));
    }

    @Override public IntegerProperty patternX() { return GroundBlock.X4; }
    @Override public IntegerProperty patternZ() { return GroundBlock.Z4; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BASE, STAGE, GroundBlock.X4, GroundBlock.Z4);
    }

    @Override
    public BlockState stateAt(LevelAccessor level, BlockPos pos) {
        return this.pattern(this.defaultBlockState(), pos);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState below = context.getLevel().getBlockState(context.getClickedPos().below());
        return this.stateAt(context.getLevel(), context.getClickedPos()).setValue(BASE, below.isAir() ? Base.GRASS : Base.like(below));
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        this.effect.apply(level, entity);
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootContext.Builder loot) {
        Block base = state.getValue(BASE).block;
        return GroundBlock.selfOr(this, new ItemStack(base == Blocks.GRASS_BLOCK ? Blocks.DIRT : base == Blocks.STONE ? Blocks.COBBLESTONE : base), loot);
    }
}
