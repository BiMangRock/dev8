package changmin.changmin_villager_turret.combat.ground;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.CapabilityItemHandler;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;

/**
 * 영구 옵션: 맞은 자리의 땅을 전용 블록으로 바꿉니다. 되돌리지 않습니다.
 * 같은 자리에 여러 번 불러도 되고, 이미 바뀐 칸은 더 안쪽 모습으로만 바뀝니다.
 */
public final class GroundSpread {

    public enum Kind { FROST, POISON }

    /** 다 번졌을 때의 반경(블록) */
    public static final double REACH = 6.2D;
    /** 한가운데의 특별한 땅(깊은 얼음)까지의 비율 */
    private static final double CORE = 0.56D;
    private static final double MAIN = 0.82D;
    private static final double EDGE = 1.16D;
    /** 이보다 높거나 낮은 땅은 바꾸지 않습니다. */
    private static final int CLIMB = 3;

    /** 독 물길: 가운데 버섯에서 네 갈래로 나가 한 번씩 꺾입니다. */
    private static final Set<Long> STREAM = new HashSet<>();

    static {
        int[][] arm = {{0, 1}, {0, 2}, {0, 3}, {1, 3}, {1, 4}};
        for (int[] c : arm) {
            for (int[] turned : new int[][]{{c[0], c[1]}, {-c[1], c[0]}, {-c[0], -c[1]}, {c[1], -c[0]}}) STREAM.add(cell(turned[0], turned[1]));
        }
    }

    private GroundSpread() {}

    private static long cell(int x, int z) {
        return BlockPos.asLong(x, 0, z);
    }

    /** progress(0~1)만큼 번진 모습으로 바꿉니다. scale은 전체 크기의 배율 */
    public static void spread(ServerLevel level, BlockPos center, Kind kind, double progress, double scale) {
        double reach = REACH * scale * progress;
        if (reach < 0.3D) return;
        int range = Mth.ceil(reach * EDGE + 0.5D);
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                BlockPos column = center.offset(x, 0, z);
                double q = (Math.hypot(x, z) + (noise(column, 1) - 0.5D) * 0.6D) / reach;
                if (q >= EDGE) continue;
                BlockPos pos = surface(level, column);
                if (pos != null) change(level, pos, kind, q, STREAM.contains(cell(x, z)));
            }
        }
    }

    /** 다 바뀐 땅 위에 얼음산과 결정, 거대 독버섯과 버섯 무리를 드문드문 세웁니다. 가운데가 가장 큽니다. */
    public static void decorate(ServerLevel level, BlockPos center, Kind kind, double scale) {
        boolean frost = kind == Kind.FROST;
        double reach = REACH * scale * MAIN;
        int range = Mth.ceil(reach);
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                double r = Math.hypot(x, z) / reach;
                if (r > 0.95D) continue;
                BlockPos pos = surface(level, center.offset(x, 0, z));
                if (pos == null || !(level.getBlockState(pos).getBlock() instanceof PatternedGround) || !level.isEmptyBlock(pos.above())) continue;
                boolean pool = level.getBlockState(pos).is(CombatBlocks.POISON_POOL.get());
                double roll = noise(pos, 3);
                if (x == 0 && z == 0) place(level, pos.above(), frost ? CombatBlocks.ICE_HEART.get() : CombatBlocks.GIANT_TOADSTOOL_STEM.get());
                else if (!pool && r >= 0.3D) place(level, pos.above(), frost ? crystal(roll) : mushroom(roll));
            }
        }
    }

    private static void place(ServerLevel level, BlockPos pos, @Nullable Block decor) {
        if (!(decor instanceof DecorBlock block)) return;
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
        block.placeTop(level, pos);
    }

    @Nullable
    private static Block crystal(double roll) {
        return roll < 0.03D ? CombatBlocks.ICE_PEAK.get() : roll < 0.08D ? CombatBlocks.ICE_CLUSTER.get() : roll < 0.13D ? CombatBlocks.ICE_CROWN.get()
                : roll < 0.19D ? CombatBlocks.ICE_SHARD.get() : roll < 0.23D ? CombatBlocks.ICE_FLOE.get() : null;
    }

    @Nullable
    private static Block mushroom(double roll) {
        return roll < 0.05D ? CombatBlocks.GREAT_TOADSTOOL.get() : roll < 0.12D ? CombatBlocks.TOADSTOOLS.get() : roll < 0.17D ? CombatBlocks.SPORE_POD.get()
                : roll < 0.23D ? CombatBlocks.TOADSTOOL_SPROUT.get() : null;
    }

    private static void change(ServerLevel level, BlockPos pos, Kind kind, double q, boolean stream) {
        BlockState old = level.getBlockState(pos);
        int rank = q < MAIN ? 4 : q < 0.92D ? 3 : q < 1.02D ? 2 : 1;
        if (rank <= rank(old)) return;
        boolean frost = kind == Kind.FROST;
        BlockState next;
        if (rank == 4) {
            Block block = frost ? (q < CORE ? CombatBlocks.PERMAFROST_DEEP : CombatBlocks.PERMAFROST).get()
                    : (stream ? CombatBlocks.POISON_POOL : CombatBlocks.TOADSTOOL_SOIL).get();
            next = ((PatternedGround) block).stateAt(level, pos);
        } else {
            Block block = (frost ? CombatBlocks.PERMAFROST_EDGE : CombatBlocks.TOADSTOOL_EDGE).get();
            EdgeBlock.Base base = old.getBlock() instanceof EdgeBlock ? old.getValue(EdgeBlock.BASE) : EdgeBlock.Base.like(old);
            next = ((PatternedGround) block).stateAt(level, pos).setValue(EdgeBlock.BASE, base).setValue(EdgeBlock.STAGE, rank);
        }
        spill(level, pos);
        BlockPos above = pos.above();
        // 풀, 꽃, 지난번 장식은 치웁니다
        if (!level.isEmptyBlock(above)) level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        level.setBlock(pos, next, Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        if (rank < 4) {
            Block decor = decor(frost, noise(pos, 2));
            if (decor != null) level.setBlock(above, decor.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** 이미 바뀐 정도. 바뀌지 않은 땅은 0 */
    private static int rank(BlockState state) {
        if (state.getBlock() instanceof EdgeBlock) return state.getValue(EdgeBlock.STAGE);
        return state.getBlock() instanceof PatternedGround ? 4 : 0;
    }

    @Nullable
    private static Block decor(boolean frost, double roll) {
        if (frost) return roll < 0.13D ? CombatBlocks.FROST_GRASS.get() : roll < 0.20D ? CombatBlocks.SNOW_DRIFT.get() : roll < 0.25D ? CombatBlocks.FROST_FLOWER.get() : null;
        return roll < 0.10D ? CombatBlocks.SPORE_STALK.get() : roll < 0.17D ? CombatBlocks.MYCO_MOUND.get() : null;
    }

    /** 이 줄에서 겉으로 드러난 땅. 부술 수 없는 블록과 물, 용암은 바꾸지 않습니다. */
    @Nullable
    private static BlockPos surface(ServerLevel level, BlockPos column) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(column.getX(), column.getY() + CLIMB, column.getZ());
        if (!level.isLoaded(pos) || isGround(level, pos)) return null;
        for (int i = 0; i < CLIMB * 2; i++) {
            pos.move(Direction.DOWN);
            BlockState state = level.getBlockState(pos);
            if (state.getFluidState().is(FluidTags.WATER) || state.getFluidState().is(FluidTags.LAVA)) return null;
            if (isGround(level, pos)) return state.getDestroySpeed(level, pos) < 0.0F ? null : pos.immutable();
        }
        return null;
    }

    private static boolean isGround(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !(state.getBlock() instanceof DecorBlock) && !state.getCollisionShape(level, pos).isEmpty();
    }

    /** 안에 든 물건을 바닥에 떨어뜨립니다. */
    private static void spill(ServerLevel level, BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity == null) return;
        if (entity instanceof Container container) {
            Containers.dropContents(level, pos.above(), container);
            container.clearContent();
            return;
        }
        entity.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY).ifPresent(items -> {
            for (int slot = 0; slot < items.getSlots(); slot++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY() + 1.0D, pos.getZ(), items.extractItem(slot, Integer.MAX_VALUE, false));
            }
        });
    }

    /** 자리마다 늘 같은 0~1 사이의 값 */
    private static double noise(BlockPos pos, int salt) {
        long h = pos.getX() * 341873128712L + pos.getZ() * 132897987541L + salt * 42317861L;
        h = (h ^ (h >>> 31)) * 0x7FB5D329728EA185L;
        h = (h ^ (h >>> 27)) * 0x81DADEF4BC2DD44DL;
        return ((h ^ (h >>> 33)) >>> 40) / (double) (1L << 24);
    }
}
