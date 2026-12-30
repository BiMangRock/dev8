package changmin.changmin_villager_turret.combat.ground;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** 여러 칸에 걸쳐 무늬가 이어지는 땅. 놓을 때는 꼭 {@link #stateAt}으로 상태를 얻습니다. */
public interface PatternedGround {

    IntegerProperty patternX();

    IntegerProperty patternZ();

    /** 이 자리에 놓을 상태. 무늬와 이웃에 맞춥니다. */
    BlockState stateAt(LevelAccessor level, BlockPos pos);

    default BlockState pattern(BlockState state, BlockPos pos) {
        return state.setValue(this.patternX(), Math.floorMod(pos.getX(), this.patternX().getPossibleValues().size()))
                .setValue(this.patternZ(), Math.floorMod(pos.getZ(), this.patternZ().getPossibleValues().size()));
    }
}
