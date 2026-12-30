package changmin.changmin_villager_turret.allies.gold;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.TallFlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** 땅을 황금으로 물들이고, 때가 되면 되돌립니다. 가운데서 바깥으로 1.9초 동안 번집니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class GoldenGround {

    private static final double SPREAD_SECONDS = 1.9D;
    /** 이웃에게 알리지 않고 모양도 다시 재지 않습니다. 잎이 시들거나 풀이 뽑히는 것을 막습니다. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int TREE_LIMIT = 400;
    /** 되돌아올 때 바깥이 이만큼(틱) 먼저 돌아옵니다. */
    private static final int RETREAT_TICKS = 80;

    private record Step(BlockPos pos, double nearness, int tick) {}

    private static final class Spread {
        final ServerLevel level;
        final ArrayDeque<Step> steps;
        final int restoreTicks;
        int tick = 0;

        Spread(ServerLevel level, List<Step> steps, int restoreTicks) {
            this.level = level;
            this.steps = new ArrayDeque<>(steps);
            this.restoreTicks = restoreTicks;
        }
    }

    private static final List<Spread> SPREADS = new ArrayList<>();

    private GoldenGround() {}

    /**
     * 맞은 자리에서 황금이 번지게 합니다.
     * @param restoreTicks 원래 땅으로 돌아올 때까지의 틱. 0이면 돌아오지 않습니다.
     */
    public static void spread(ServerLevel level, BlockPos hit, double radius, int restoreTicks) {
        List<Step> steps = new ArrayList<>();
        Set<BlockPos> taken = new HashSet<>();
        int reach = Mth.ceil(radius) + 1;
        for (BlockPos pos : BlockPos.betweenClosed(hit.offset(-reach, -reach, -reach), hit.offset(reach, reach, reach))) {
            double dx = pos.getX() - hit.getX(), dy = (pos.getY() - hit.getY()) * 0.85D, dz = pos.getZ() - hit.getZ();
            double far = (Math.sqrt(dx * dx + dy * dy + dz * dz) + (roll(pos.getX(), 1, pos.getZ()) - 0.5D) * 0.7D) / radius;
            if (far < 0.95D) {
                steps.add(new Step(pos.immutable(), far, spreadTick(far)));
                taken.add(pos.immutable());
            }
        }
        addTree(level, hit, taken, steps);
        steps.sort(Comparator.comparingInt(Step::tick).thenComparingInt(step -> step.pos.getY()));
        SPREADS.add(new Spread(level, steps, restoreTicks));
    }

    /** 자리(블록 가운데)마다 값을 돌려줍니다. */
    @FunctionalInterface
    public interface Field {
        double at(double x, double z);
    }

    /**
     * 정해진 모양대로 땅의 겉면만 물들입니다. 나무, 상자, 지은 건물은 건드리지 않습니다. (황금 박쥐의 브레스)
     * @param around 살펴볼 네모의 가운데. 높이는 땅 근처면 됩니다.
     * @param depth  가장자리에서 안쪽으로 들어온 칸 수. 밖이면 음수
     * @param tick   그 자리가 바뀌는 때(틱)
     */
    public static void sweep(ServerLevel level, BlockPos around, int reach, int restoreTicks, Field depth, Field tick) {
        List<Step> steps = new ArrayList<>();
        for (int x = around.getX() - reach; x <= around.getX() + reach; x++) {
            for (int z = around.getZ() - reach; z <= around.getZ() + reach; z++) {
                double inside = depth.at(x + 0.5D, z + 0.5D) + (roll(x, 1, z) - 0.5D) * 0.8D;
                if (inside <= 0.3D) continue;
                BlockPos top = naturalTop(level, x, around.getY(), z);
                if (top == null) continue;
                double nearness = Mth.clamp(0.88D - inside * 0.15D, 0.0D, 0.88D);
                int when = (int) tick.at(x + 0.5D, z + 0.5D);
                for (int down = 0; down < 3; down++) {
                    BlockPos pos = top.below(down);
                    if (Gilding.isNaturalGround(level.getBlockState(pos))) steps.add(new Step(pos, nearness, when));
                }
            }
        }
        steps.sort(Comparator.comparingInt(Step::tick).thenComparingInt(step -> step.pos.getY()));
        SPREADS.add(new Spread(level, steps, restoreTicks));
    }

    /** 굳은 적의 둘레 땅을 둥글게 물들입니다. */
    public static void patch(ServerLevel level, BlockPos around, double radius, int restoreTicks) {
        double x = around.getX() + 0.5D, z = around.getZ() + 0.5D;
        sweep(level, around, Mth.ceil(radius), restoreTicks, (px, pz) -> radius - Math.hypot(px - x, pz - z), (px, pz) -> Math.hypot(px - x, pz - z) * 3.0D);
    }

    /** 풀과 잎 아래에 있는 자연 그대로의 땅. 지은 것이 덮고 있으면 null */
    @Nullable
    private static BlockPos naturalTop(ServerLevel level, int x, int y, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y + 4, z);
        if (!level.isLoaded(pos)) return null;
        for (int i = 0; i < 9; i++, pos.move(Direction.DOWN)) {
            BlockState state = level.getBlockState(pos);
            if (Gilding.isNaturalGround(state)) return i == 0 ? null : pos.immutable();
            if (!state.getMaterial().isReplaceable() && !state.isAir() && !Gilding.isPlant(state) && !(state.getBlock() instanceof LeavesBlock)) return null;
        }
        return null;
    }

    private static int spreadTick(double far) {
        return (int) (SPREAD_SECONDS * 20.0D * (1.0D - Math.sqrt(1.0D - Mth.clamp(far, 0.0D, 1.0D))));
    }

    /** 나무를 직접 맞히면 반지름과 상관없이 그 나무 전체가 바뀝니다. */
    private static void addTree(ServerLevel level, BlockPos hit, Set<BlockPos> taken, List<Step> steps) {
        BlockPos trunk = trunkOf(level, hit);
        if (trunk == null) return;
        Set<BlockPos> tree = new HashSet<>();
        // 줄기를 먼저 찾고, 잎은 줄기에서 멀어지는 쪽으로만 따라가서 옆 나무로 옮겨붙지 않게 합니다.
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(List.of(trunk));
        tree.add(trunk);
        while (!queue.isEmpty() && tree.size() < TREE_LIMIT) {
            BlockPos at = queue.poll();
            int distance = leafDistance(level.getBlockState(at));
            for (BlockPos next : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (tree.contains(next) || !level.isLoaded(next)) continue;
                int nextDistance = leafDistance(level.getBlockState(next));
                boolean log = nextDistance == 0 && distance == 0;
                boolean leaves = nextDistance > distance && next.distManhattan(at) == 1;
                if (!log && !leaves) continue;
                tree.add(next.immutable());
                queue.add(next.immutable());
            }
        }
        for (BlockPos pos : tree) {
            if (taken.add(pos)) steps.add(new Step(pos, 0.95D, spreadTick(1.0D) + (int) (Math.sqrt(pos.distSqr(hit)) * 2.0D)));
        }
    }

    @Nullable
    private static BlockPos trunkOf(ServerLevel level, BlockPos hit) {
        int distance = leafDistance(level.getBlockState(hit));
        BlockPos at = hit;
        while (distance > 0 && distance < 7) {
            BlockPos closer = null;
            for (Direction side : Direction.values()) {
                int d = leafDistance(level.getBlockState(at.relative(side)));
                if (d >= 0 && d < distance) {
                    distance = d;
                    closer = at.relative(side);
                }
            }
            if (closer == null) return null;
            at = closer;
        }
        return distance == 0 ? at : null;
    }

    /** 통나무는 0, 저절로 자란 잎은 줄기까지의 거리(1~7), 그 밖은 -1 */
    private static int leafDistance(BlockState state) {
        if (state.is(BlockTags.LOGS)) return 0;
        if (!(state.getBlock() instanceof LeavesBlock) || state.getBlock() instanceof Gilded) return -1;
        return state.getValue(LeavesBlock.PERSISTENT) ? -1 : state.getValue(LeavesBlock.DISTANCE);
    }

    private static void gild(Spread spread, Step step) {
        ServerLevel level = spread.level;
        BlockPos pos = step.pos;
        if (!level.isLoaded(pos)) return;
        BlockState state = level.getBlockState(pos);
        BlockState original = state.getBlock() instanceof GildedEdgeBlock edge ? edge.fallback(state) : state;
        BlockState gold = Gilding.goldFor(level, pos, original);
        if (gold == null) return;
        boolean ground = gold.getBlock() instanceof GildedGroundBlock;
        if (ground && (step.nearness >= 0.9D || !exposed(level, pos))) return;

        long restoreAt = spread.restoreTicks <= 0 ? GroundMemory.FOREVER
                : level.getGameTime() + spread.restoreTicks + (long) ((1.0D - step.nearness) * RETREAT_TICKS);
        if (original.getBlock() instanceof ChestBlock && original.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = pos.relative(ChestBlock.getConnectedDirection(original));
            BlockState half = level.getBlockState(other);
            if (half.is(original.getBlock())) put(level, other, half, Gilding.goldFor(level, other, half), restoreAt);
        }
        put(level, pos, original, gold, restoreAt);
        if (!ground) return;
        if (gold.getValue(GildedGroundBlock.CAP)) decorate(level, pos, gold, step.nearness, restoreAt);
        for (Direction side : Direction.Plane.HORIZONTAL) refreshEdge(level, pos.relative(side));
        if (level.random.nextInt(4) == 0) sparkle(level, pos);
    }

    private static void put(ServerLevel level, BlockPos pos, BlockState original, BlockState gold, long restoreAt) {
        // 상자와 통은 여기서 안의 물건을 바닥에 떨어뜨립니다.
        level.setBlock(pos, gold, QUIET);
        GroundMemory.of(level).remember(pos, original, restoreAt);
    }

    private static boolean exposed(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            if (!GildedGroundBlock.covers(level, pos.relative(side))) return true;
        }
        return false;
    }

    private static void decorate(ServerLevel level, BlockPos pos, BlockState ground, double nearness, long restoreAt) {
        BlockPos above = pos.above();
        BlockState plant = level.getBlockState(above);
        if (Gilding.isPlant(plant)) {
            boolean flower = plant.getBlock() instanceof FlowerBlock || plant.getBlock() instanceof TallFlowerBlock;
            if (plant.getBlock() instanceof DoublePlantBlock) level.setBlock(above.above(), Blocks.AIR.defaultBlockState(), QUIET);
            put(level, above, plant, (flower ? GoldBlocks.GOLD_FLOWER : GoldBlocks.GOLD_TUFT).get().defaultBlockState(), restoreAt);
            return;
        }
        if (nearness < 0.8D && plant.isAir()) {
            Block deco = Gilding.decoration(ground, roll(pos.getX(), 3, pos.getZ()), nearness);
            if (deco != null) put(level, above, plant, deco.defaultBlockState(), restoreAt);
        }
        if (nearness >= 0.85D) return;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos beside = pos.relative(side);
            if (!level.getBlockState(beside).isAir() || roll(beside.getX(), pos.getY(), beside.getZ()) >= 0.7F) continue;
            put(level, beside, Blocks.AIR.defaultBlockState(),
                    GoldBlocks.GOLD_DRIP.get().defaultBlockState().setValue(GoldDripBlock.FACING, side), restoreAt);
        }
    }

    /** 황금 땅과 맞닿은 원래 땅에는 흘러넘친 금을 씌우고, 더 닿지 않으면 벗깁니다. */
    private static void refreshEdge(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return;
        BlockState state = level.getBlockState(pos);
        GildedEdgeBlock edge = GoldBlocks.GILDED_EDGE.get();
        BlockState original = state.is(edge) ? edge.fallback(state) : state;
        BlockState next = edge.flowOver(level, pos, original);
        if (next == null) next = original;
        if (next != state) level.setBlock(pos, next, QUIET);
    }

    private static void restore(ServerLevel level, BlockPos pos) {
        GroundMemory memory = GroundMemory.of(level);
        BlockState gold = level.getBlockState(pos);
        BlockState original = memory.original(pos);
        if (original == null || !(gold.getBlock() instanceof Gilded)) {
            memory.forget(pos);
            return;
        }
        level.setBlock(pos, original, QUIET);
        if (original.getBlock() instanceof DoublePlantBlock && level.getBlockState(pos.above()).isAir()) {
            level.setBlock(pos.above(), original.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), QUIET);
        }
        if (!(gold.getBlock() instanceof GildedGroundBlock)) return;
        refreshEdge(level, pos);
        for (Direction side : Direction.Plane.HORIZONTAL) refreshEdge(level, pos.relative(side));
        if (level.random.nextInt(4) == 0) sparkle(level, pos);
    }

    private static void sparkle(ServerLevel level, BlockPos pos) {
        Vec3 top = Vec3.atBottomCenterOf(pos.above());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()),
                top.x, top.y + 0.1D, top.z, 3, 0.25D, 0.05D, 0.25D, 0.1D);
    }

    /** 자리마다 늘 같은 0~1 사이의 값 */
    private static float roll(int x, int y, int z) {
        long h = Mth.getSeed(x, y, z);
        h = (h ^ (h >>> 33)) * 0xff51afd7ed558ccdL;
        return ((h ^ (h >>> 33)) & 0xFFFFFF) / (float) 0x1000000;
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof ServerLevel level)) return;
        for (Iterator<Spread> it = SPREADS.iterator(); it.hasNext(); ) {
            Spread spread = it.next();
            if (spread.level != level) continue;
            while (!spread.steps.isEmpty() && spread.steps.peek().tick <= spread.tick) gild(spread, spread.steps.poll());
            spread.tick++;
            if (spread.steps.isEmpty()) it.remove();
        }
        if (level.getGameTime() % 10 == 0) GroundMemory.of(level).due(level).forEach(pos -> restore(level, pos));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SPREADS.clear();
    }
}
