package changmin.changmin_villager_turret.util;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ConcretePowderBlock;
import net.minecraft.world.level.block.state.BlockState;

/** 땅으로 쓰인 블록이 무엇과 비슷한지. 1.20부터는 블록에 재질(Material)이 없어서 태그로 가릅니다. */
public final class BlockKinds {

    private BlockKinds() {}

    public static boolean isGrass(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MYCELIUM);
    }

    public static boolean isSand(BlockState state) {
        return state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.SOUL_SAND) || state.is(Blocks.SOUL_SOIL)
                || state.getBlock() instanceof ConcretePowderBlock;
    }

    /** 흙, 진흙, 점토, 이끼. 잔디 블록도 들어가므로 잔디를 먼저 물어보세요. */
    public static boolean isDirt(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.FARMLAND) || state.is(Blocks.DIRT_PATH) || state.is(Blocks.CLAY);
    }

    public static boolean isWood(BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_AXE) && !state.is(Blocks.PUMPKIN) && !state.is(Blocks.CARVED_PUMPKIN)
                && !state.is(Blocks.JACK_O_LANTERN) && !state.is(Blocks.MELON);
    }
}
