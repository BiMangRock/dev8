package changmin.changmin_villager_turret.allies.gold;

import changmin.changmin_villager_turret.allies.AlliesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;

import java.util.List;

/**
 * 황금이 된 블록들의 공통 약속: 캐는 느낌과 나오는 물건은 황금이 되기 전의 블록을 따릅니다.
 */
public interface Gilded {

    /** 기억이 없을 때(명령어로 놓았거나 화면 쪽에서 볼 때) 대신 쓸 원래 블록 */
    BlockState fallback(BlockState state);

    static BlockState originalAt(BlockGetter level, BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server) {
            BlockState original = GroundMemory.of(server).original(pos);
            if (original != null) return original;
        }
        return ((Gilded) state.getBlock()).fallback(state);
    }

    static List<ItemStack> drops(BlockState state, LootParams.Builder context) {
        Vec3 origin = context.getOptionalParameter(LootContextParams.ORIGIN);
        BlockState original = origin == null ? ((Gilded) state.getBlock()).fallback(state)
                : originalAt(context.getLevel(), BlockPos.containing(origin), state);
        if (original.isAir()) return List.of();
        if (AlliesConfig.GROUND_DROPS_GOLD.get()) return List.of(new ItemStack(Items.GOLD_NUGGET));
        return original.getDrops(context);
    }

    static float digSpeed(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        BlockState original = originalAt(level, pos, state);
        return original.isAir() ? 1.0F : original.getDestroyProgress(player, level, pos);
    }

    static boolean canHarvest(BlockState state, BlockGetter level, BlockPos pos, Player player) {
        return ForgeHooks.isCorrectToolForDrops(originalAt(level, pos, state), player);
    }

    /** 다른 블록으로 바뀌면 기억도 지웁니다. */
    static void removed(BlockState state, Level level, BlockPos pos, BlockState next) {
        if (level instanceof ServerLevel server && !state.is(next.getBlock())) GroundMemory.of(server).forget(pos);
    }
}
