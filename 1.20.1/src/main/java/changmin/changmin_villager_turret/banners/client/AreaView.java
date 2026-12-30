package changmin.changmin_villager_turret.banners.client;

import changmin.changmin_villager_turret.banners.BannerEntity;
import changmin.changmin_villager_turret.banners.BannerKind;
import changmin.changmin_villager_turret.banners.Banners;
import changmin.changmin_villager_turret.banners.BannersConfig;
import changmin.changmin_villager_turret.banners.area.AreaBlocks;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.ground.EdgeBlock;
import changmin.changmin_villager_turret.combat.ground.GroundBlock;
import changmin.changmin_villager_turret.combat.ground.PatternedGround;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.screens.prop.ClipEntity;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 서리, 독, 불 배너 둘레의 땅을 바꿔 보여 줍니다.
 *
 * 진짜 월드(서버)의 블록은 하나도 바꾸지 않고, 이 화면이 갖고 있는 블록만 겉모습용 블록으로 갈아 끼웁니다.
 * 그래서 배너를 뽑거나, 게임이 갑자기 꺼지거나, 모드를 지워도 원래 땅이 그대로 남습니다.
 *
 * 0.5초마다 보여야 할 모습을 처음부터 다시 셈하고 달라진 칸만 고칩니다. 청크를 새로 받거나 누가 땅을 파도 저절로 맞춰집니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class AreaView {

    private static final int INTERVAL = 10;
    private static final int NONE = Integer.MIN_VALUE;
    /** 만지고 있는 칸을 원래 모습으로 보여 주는 시간(틱) */
    private static final int REVEAL_TICKS = 40;
    /** 이웃에 알리지 않고 다시 그리기만 합니다. 알리면 옆의 풀이나 횃불이 저절로 떨어진 것처럼 보일 수 있습니다. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private record Pick(double share, RegistryObject<Block> block) {}

    private record Theme(RegistryObject<Block> main, RegistryObject<Block> core, RegistryObject<Block> edge,
                         double coreWidth, boolean coreAbove, Pick[] big, Pick[] small, Pick[] rim, List<RegistryObject<Block>> hang) {}

    private static Pick pick(double share, RegistryObject<Block> block) {
        return new Pick(share, block);
    }

    private static final Theme FROST = new Theme(AreaBlocks.PERMAFROST, AreaBlocks.PERMAFROST_DEEP, AreaBlocks.PERMAFROST_EDGE, 0.55D, true,
            new Pick[]{pick(0.3D, AreaBlocks.ICE_PEAK), pick(0.3D, AreaBlocks.ICE_CLUSTER), pick(0.25D, AreaBlocks.ICE_CROWN), pick(0.15D, AreaBlocks.ICE_RAFT)},
            new Pick[]{pick(0.05D, AreaBlocks.ICE_SHARD), pick(0.02D, AreaBlocks.ICE_FLOE), pick(0.02D, AreaBlocks.FROST_FLOWER)},
            new Pick[]{pick(0.14D, AreaBlocks.FROST_GRASS), pick(0.1D, AreaBlocks.SNOW_DRIFT), pick(0.05D, AreaBlocks.FROST_FLOWER)},
            List.of(AreaBlocks.ICICLE));
    private static final Theme POISON = new Theme(AreaBlocks.TOADSTOOL_SOIL, AreaBlocks.POISON_POOL, AreaBlocks.TOADSTOOL_EDGE, 0.38D, false,
            new Pick[]{pick(0.24D, AreaBlocks.GIANT_TOADSTOOL_STEM), pick(0.4D, AreaBlocks.GREAT_TOADSTOOL), pick(0.36D, AreaBlocks.TOADSTOOLS)},
            new Pick[]{pick(0.06D, AreaBlocks.TOADSTOOL_SPROUT), pick(0.025D, AreaBlocks.SPORE_POD), pick(0.025D, AreaBlocks.TOADSTOOLS)},
            new Pick[]{pick(0.1D, AreaBlocks.SPORE_STALK), pick(0.08D, AreaBlocks.MYCO_MOUND), pick(0.08D, AreaBlocks.TOADSTOOL_SPROUT)},
            List.of(AreaBlocks.GOO_DRIP, AreaBlocks.SHELF_FUNGUS));
    private static final Pick[] ASHES = {pick(0.24D, AreaBlocks.BURNT_GRASS), pick(0.06D, AreaBlocks.CINDER)};

    /** 지금 바꿔 보여 주는 칸과 그 자리의 진짜 블록 */
    private static final Long2ObjectOpenHashMap<BlockState> REAL = new Long2ObjectOpenHashMap<>();
    /** 잠시 원래 모습으로 두는 줄과 그 끝나는 때 */
    private static final Long2LongOpenHashMap REVEALED = new Long2LongOpenHashMap();
    private static final Map<BannerEntity, FireView> FIRES = new HashMap<>();
    @Nullable
    private static ClientLevel world;
    private static int ticks;

    private AreaView() {}

    static Iterable<FireView> fires() {
        return FIRES.values();
    }

    // ───────────────────── 때 맞춰 고치기 ─────────────────────

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level != world) {
            // 월드를 나가면 이 화면의 블록도 함께 버려지므로 되돌릴 것이 없습니다
            REAL.clear();
            REVEALED.clear();
            FIRES.values().forEach(FireView::close);
            FIRES.clear();
            world = level;
        }
        if (level == null || minecraft.isPaused()) return;
        if (minecraft.gameMode != null && minecraft.gameMode.isDestroying() && minecraft.hitResult instanceof BlockHitResult hit) {
            REVEALED.replace(column(hit.getBlockPos()), level.getGameTime() + REVEAL_TICKS);
        }
        if (++ticks % INTERVAL == 0) update(level);
    }

    private static void update(ClientLevel level) {
        List<BannerEntity> banners = new ArrayList<>();
        for (BannerEntity banner : Banners.in(level)) if (banner.kind().isArea() && !banner.isRemoved()) banners.add(banner);
        FIRES.entrySet().removeIf(entry -> {
            boolean gone = !banners.contains(entry.getKey()) || entry.getKey().kind() != BannerKind.FIRE;
            if (gone) entry.getValue().close();
            return gone;
        });
        if (banners.isEmpty() && REAL.isEmpty()) return;
        long now = level.getGameTime();
        REVEALED.values().removeIf((long until) -> until < now);
        banners.sort(Comparator.comparingInt(BannerEntity::planted).thenComparing(Entity::getUUID));

        Map<Long, Column> columns = claim(level, banners);
        Long2ObjectOpenHashMap<BlockState> want = new Long2ObjectOpenHashMap<>();
        LongSet occupied = occupied(level, banners);
        for (Map.Entry<Long, Column> entry : columns.entrySet()) {
            Column column = entry.getValue();
            if (column.top == NONE) continue;
            Painter painter = new Painter(level, columns, want, occupied, column);
            if (column.banner.kind() == BannerKind.FIRE) painter.fire(); else painter.ground(column.banner.kind() == BannerKind.FROST ? FROST : POISON);
        }
        apply(level, want);
        for (BannerEntity banner : banners) {
            if (banner.kind() != BannerKind.FIRE) continue;
            FireView view = FIRES.computeIfAbsent(banner, FireView::new);
            view.update(land(level, banner, columns));
            if (level.random.nextInt(8) == 0) {
                level.playLocalSound(banner.getX(), banner.getY(), banner.getZ(), SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 1.0F, 0.7F, false);
            }
        }
    }

    private static void apply(ClientLevel level, Long2ObjectOpenHashMap<BlockState> want) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (LongIterator it = REAL.keySet().iterator(); it.hasNext(); ) {
            long key = it.nextLong();
            if (want.containsKey(key)) continue;
            putBack(level, pos.set(key), REAL.get(key));
            it.remove();
        }
        want.long2ObjectEntrySet().fastForEach(entry -> {
            BlockState current = level.getBlockState(pos.set(entry.getLongKey()));
            // 서버가 새로 알려 준 블록이면 그것이 진짜입니다
            if (!AreaBlocks.isLook(current)) REAL.put(entry.getLongKey(), current);
            if (current != entry.getValue()) level.setBlock(pos.immutable(), entry.getValue(), QUIET);
        });
    }

    private static void putBack(ClientLevel level, BlockPos pos, BlockState real) {
        if (AreaBlocks.isLook(level.getBlockState(pos))) level.setBlock(pos.immutable(), real, QUIET);
    }

    // ───────────────────── 만지는 칸은 원래 모습으로 ─────────────────────

    private static long column(BlockPos pos) {
        return BlockPos.asLong(pos.getX(), 0, pos.getZ());
    }

    /** 이 줄을 잠시 원래대로 보여 줍니다. 캐는 속도와 놓는 자리가 서버와 어긋나지 않게 하려는 것입니다. */
    private static void reveal(BlockPos at) {
        if (world == null || !REAL.containsKey(at.asLong())) return;
        REVEALED.put(column(at), world.getGameTime() + REVEAL_TICKS);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (LongIterator it = REAL.keySet().iterator(); it.hasNext(); ) {
            long key = it.nextLong();
            if (BlockPos.getX(key) != at.getX() || BlockPos.getZ(key) != at.getZ()) continue;
            putBack(world, pos.set(key), REAL.get(key));
            it.remove();
        }
    }

    @SubscribeEvent
    public static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide) reveal(event.getPos());
    }

    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide && !event.getItemStack().isEmpty()) reveal(event.getPos());
    }

    /** 가운데 단추로 고를 때도 원래 블록이 골라지게 합니다. */
    @SubscribeEvent
    public static void onPick(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isPickBlock() && Minecraft.getInstance().hitResult instanceof BlockHitResult hit) reveal(hit.getBlockPos());
    }

    // ───────────────────── 땅 찾기 ─────────────────────

    /** 한 줄(x, z)에서 바꿀 땅. top이 NONE이면 바꾸지 않습니다. */
    private record Column(BannerEntity banner, int x, int z, double distance, int top) {}

    /** 줄마다 어느 배너의 땅인지 정합니다. 나중에 꽂은 배너가 이기고, 가장자리는 남의 안쪽을 덮지 않습니다. */
    private static Map<Long, Column> claim(ClientLevel level, List<BannerEntity> banners) {
        Map<Long, Column> columns = new HashMap<>();
        for (BannerEntity banner : banners) {
            BlockPos center = banner.blockPosition();
            double radius = Banners.radius(banner);
            boolean fire = banner.kind() == BannerKind.FIRE;
            double outer = fire ? radius + 2.0D : radius + 1.0D;
            int range = Mth.ceil(outer + 0.5D);
            for (int x = -range; x <= range; x++) {
                for (int z = -range; z <= range; z++) {
                    double d = fire ? Math.hypot(x, z) : Math.hypot(x, z) + (Noise.hash(x, 1, z) - 0.5D) * 0.7D;
                    if (d >= outer) continue;
                    long key = BlockPos.asLong(center.getX() + x, 0, center.getZ() + z);
                    if (d >= radius && columns.containsKey(key)) continue;
                    int top = REVEALED.containsKey(key) ? NONE : surface(level, center.getX() + x, center.getY(), center.getZ() + z);
                    columns.put(key, new Column(banner, x, z, d, top));
                }
            }
        }
        return columns;
    }

    private static BlockState real(ClientLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!AreaBlocks.isLook(state)) return state;
        BlockState real = REAL.get(pos.asLong());
        return real == null ? Blocks.AIR.defaultBlockState() : real;
    }

    /** 배너 높이에서 위아래로 몇 칸 안에 드러난 땅의 높이 */
    private static int surface(ClientLevel level, int x, int y, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y + BannersConfig.CLIMB, z);
        if (!level.hasChunkAt(pos) || !real(level, pos).getCollisionShape(level, pos).isEmpty()) return NONE;
        for (int i = 0; i <= BannersConfig.CLIMB * 2; i++) {
            pos.move(Direction.DOWN);
            BlockState state = real(level, pos);
            if (!state.getFluidState().isEmpty()) return NONE;
            if (!state.getCollisionShape(level, pos).isEmpty()) return covers(level, pos, state) ? pos.getY() : NONE;
        }
        return NONE;
    }

    /** 겉모습을 바꿔도 되는 땅: 속이 꽉 찬 보통 블록만. 상자나 화로, 나뭇잎, 이미 바뀐 영구동토와 독버섯 땅은 그대로 둡니다. */
    private static boolean covers(ClientLevel level, BlockPos pos, BlockState state) {
        return state.isSolidRender(level, pos) && !state.hasBlockEntity() && !state.is(BlockTags.LEAVES) && !(state.getBlock() instanceof PatternedGround);
    }

    /** 장식이 서지 않을 줄: 배너와 터렛, 상점처럼 서 있는 것의 자리 */
    private static LongSet occupied(ClientLevel level, List<BannerEntity> banners) {
        LongSet set = new LongOpenHashSet();
        for (BannerEntity banner : banners) {
            double range = Banners.radius(banner) + 1.0D;
            for (Entity entity : level.getEntities((Entity) null, new AABB(banner.position(), banner.position()).inflate(range, 4.0D, range),
                    e -> TurretOwnership.isOwnable(e) || e instanceof ClipEntity)) {
                AABB box = entity.getBoundingBox().inflate(0.35D, 0.0D, 0.35D);
                for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX); x++) {
                    for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ); z++) set.add(BlockPos.asLong(x, 0, z));
                }
            }
        }
        return set;
    }

    private static FirePlate.Land land(ClientLevel level, BannerEntity banner, Map<Long, Column> columns) {
        BlockPos center = banner.blockPosition();
        double radius = Banners.radius(banner);
        int reach = Mth.ceil(radius) + FirePlate.MARGIN, width = 2 * reach + 1;
        FirePlate.Land land = new FirePlate.Land(radius, reach, new int[width * width], new boolean[width * width], new int[width * width]);
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                int index = land.index(x, z);
                Column column = columns.get(BlockPos.asLong(center.getX() + x, 0, center.getZ() + z));
                if (column == null || column.banner != banner || column.top == NONE) {
                    land.height()[index] = FirePlate.Land.NONE;
                    continue;
                }
                land.height()[index] = (column.top + 1 - center.getY()) * 16;
                land.cut()[index] = FirePlate.isCut(x, z, radius);
                land.light()[index] = LevelRenderer.getLightColor(level, new BlockPos(center.getX() + x, column.top + 1, center.getZ() + z));
            }
        }
        return land;
    }

    // ───────────────────── 한 줄 칠하기 ─────────────────────

    private static final class Painter {
        private final ClientLevel level;
        private final Map<Long, Column> columns;
        private final Long2ObjectOpenHashMap<BlockState> want;
        private final LongSet occupied;
        private final Column at;
        private final BlockPos pos;
        private final double radius;

        Painter(ClientLevel level, Map<Long, Column> columns, Long2ObjectOpenHashMap<BlockState> want, LongSet occupied, Column at) {
            this.level = level;
            this.columns = columns;
            this.want = want;
            this.occupied = occupied;
            this.at = at;
            BlockPos center = at.banner.blockPosition();
            this.pos = new BlockPos(center.getX() + at.x, at.top, center.getZ() + at.z);
            this.radius = Banners.radius(at.banner);
        }

        @Nullable
        private Column near(int dx, int dz) {
            Column column = this.columns.get(BlockPos.asLong(this.pos.getX() + dx, 0, this.pos.getZ() + dz));
            return column == null || column.banner != this.at.banner ? null : column;
        }

        private void set(BlockPos pos, BlockState state) {
            this.want.put(pos.asLong(), state);
        }

        // ── 서리와 독 ──

        void ground(Theme theme) {
            boolean clear = this.clearAbove();
            boolean main = this.isMain();
            boolean core = main && this.isCore(theme);
            if (core) {
                this.set(this.pos, this.core(theme));
            } else if (main) {
                this.set(this.pos, patterned(theme.main, this.pos).setValue(GroundBlock.CAP, true));
            } else {
                int stage = this.at.distance < this.radius ? 3 : this.at.distance < this.radius + 0.5D ? 2 : 1;
                this.set(this.pos, patterned(theme.edge, this.pos).setValue(EdgeBlock.STAGE, stage)
                        .setValue(EdgeBlock.BASE, EdgeBlock.Base.like(real(this.level, this.pos))));
            }
            if (main) this.cliff(theme);
            if (clear && !core && !this.occupied.contains(column(this.pos))) this.decorate(theme, main);
        }

        private boolean isMain() {
            return this.at.distance < this.radius - 0.6D && (this.at.x != 0 || this.at.z != 0);
        }

        /** 깊은 얼음과 독 웅덩이: 배너와 같은 높이의 평평한 땅에만 물길 무늬로 놓입니다. */
        private boolean isCore(Theme theme) {
            int x = this.at.x, z = this.at.z;
            if (this.at.distance < 1.9D || this.at.distance > this.radius - 1.35D || this.at.top != this.at.banner.blockPosition().getY() - 1) return false;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                Column next = this.near(side.getStepX(), side.getStepZ());
                if (next == null || next.top != this.at.top || next.distance >= this.radius - 0.6D) return false;
            }
            double a = Math.sin(x * 0.52D + 1.1D) + Math.sin(z * 0.47D + 0.6D) + Math.sin((x - z) * 0.33D + 2.0D);
            return theme.coreAbove ? a > theme.coreWidth : Math.abs(a + 0.35D) < theme.coreWidth;
        }

        private BlockState core(Theme theme) {
            BlockState state = patterned(theme.core, this.pos);
            if (state.hasProperty(GroundBlock.CAP)) return state.setValue(GroundBlock.CAP, true);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                Column next = this.near(side.getStepX(), side.getStepZ());
                boolean joined = next != null && next.top != NONE && new Painter(this.level, this.columns, this.want, this.occupied, next).isCore(theme);
                state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), joined);
            }
            return state;
        }

        private static BlockState patterned(RegistryObject<Block> block, BlockPos pos) {
            return ((PatternedGround) block.get()).pattern(block.get().defaultBlockState(), pos);
        }

        /** 층이 진 곳에서 드러난 옆면도 바꾸고 고드름을 답니다. */
        private void cliff(Theme theme) {
            int low = this.pos.getY();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                Column next = this.near(side.getStepX(), side.getStepZ());
                if (next == null || next.top == NONE || next.top >= this.pos.getY()) continue;
                low = Math.min(low, next.top);
                BlockPos beside = this.pos.relative(side);
                if (Noise.hash(this.at.x, this.pos.getY(), this.at.z, 3) < 0.7D && real(this.level, beside).isAir() && !this.want.containsKey(beside.asLong())) {
                    Block hang = theme.hang.get((int) (Noise.hash(this.at.x, 9, this.at.z) * theme.hang.size())).get();
                    this.set(beside, hang.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, side));
                }
            }
            for (int y = this.pos.getY() - 1; y >= low; y--) {
                BlockPos below = new BlockPos(this.pos.getX(), y, this.pos.getZ());
                if (!covers(this.level, below, real(this.level, below))) return;
                this.set(below, patterned(theme.main, below).setValue(GroundBlock.CAP, false));
            }
        }

        private void decorate(Theme theme, boolean main) {
            int x = this.at.x, z = this.at.z;
            if (Math.hypot(x, z) < 1.6D) return;
            Pick[] picks = main ? theme.small : theme.rim;
            double roll = Noise.hash(x, main ? 23 : 24, z);
            if (this.at.distance < this.radius - 0.3D && Math.hypot(x, z) > 2.1D && this.leads()) {
                picks = theme.big;
                roll = Noise.hash(x, 22, z);
            }
            Block decor = choose(picks, roll);
            if (decor == null) return;
            BlockPos above = this.pos.above();
            Block top = decor == AreaBlocks.ICE_PEAK.get() ? AreaBlocks.ICE_PEAK_TOP.get()
                    : decor == AreaBlocks.GIANT_TOADSTOOL_STEM.get() ? AreaBlocks.GIANT_TOADSTOOL_CAP.get() : null;
            if (top != null) {
                if (!real(this.level, above.above()).isAir()) return;
                this.set(above.above(), top.defaultBlockState());
            }
            this.set(above, decor.defaultBlockState());
        }

        /** 큰 장식은 둘레 다섯 칸에서 값이 가장 큰 한 곳에만 섭니다. */
        private boolean leads() {
            double own = Noise.hash(this.at.x, 21, this.at.z);
            for (int a = -2; a <= 2; a++) {
                for (int c = -2; c <= 2; c++) if ((a != 0 || c != 0) && Noise.hash(this.at.x + a, 21, this.at.z + c) > own) return false;
            }
            return true;
        }

        // ── 불 ──

        void fire() {
            boolean clear = this.clearAbove();
            int x = this.at.x, z = this.at.z;
            double d = Math.hypot(x, z);
            if (FirePlate.isCut(x, z, this.radius)) {
                double k = d / this.radius;
                this.set(this.pos, AreaBlocks.PIT.get().defaultBlockState().setValue(AreaBlocks.Pit.GLOW, k < 0.45D ? 3 : k < 0.75D ? 2 : 1));
            } else if (clear && d > this.radius - 1.2D && d < this.radius + 1.1D && !this.occupied.contains(column(this.pos))) {
                Block ash = choose(ASHES, Noise.hash(x, 24, z));
                if (ash != null) this.set(this.pos.above(), ash.defaultBlockState());
            }
        }

        // ── 함께 쓰는 것 ──

        @Nullable
        private static Block choose(Pick[] picks, double roll) {
            for (Pick pick : picks) {
                if (roll < pick.share) return pick.block.get();
                roll -= pick.share;
            }
            return null;
        }

        /** 풀과 꽃, 얇은 눈을 가립니다. 횃불이나 레일처럼 놓아 둔 물건이 있으면 그대로 두고 false */
        private boolean clearAbove() {
            BlockPos above = this.pos.above();
            for (int i = 0; i < 2; i++, above = above.above()) {
                BlockState state = real(this.level, above);
                if (state.isAir()) return true;
                if (!isWild(state)) return i > 0;
                this.set(above, AreaBlocks.HIDDEN.get().defaultBlockState());
            }
            return true;
        }

        private static boolean isWild(BlockState state) {
            return state.is(Blocks.GRASS) || state.is(Blocks.FERN) || state.is(Blocks.DEAD_BUSH) || state.is(Blocks.TALL_GRASS)
                    || state.is(Blocks.LARGE_FERN) || state.is(Blocks.VINE) || state.is(Blocks.GLOW_LICHEN) || state.is(BlockTags.FLOWERS) || state.is(Blocks.SNOW);
        }
    }
}
