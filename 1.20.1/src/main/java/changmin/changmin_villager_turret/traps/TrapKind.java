package changmin.changmin_villager_turret.traps;

import net.minecraft.util.RandomSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/** 함정의 종류. 이름은 아이템, 엔티티, 모델 파일의 이름과 같습니다. */
public enum TrapKind {
    SPIKE("spike_trap", 6, false),
    STICKY("sticky_trap", 6, false),
    BARREL("bomb_barrel", 4, true),
    SPRING("spring_pad", 4, false),
    BOULDER("boulder_ramp", 1, true),
    PLANT("snap_plant", 2, true),
    DUMMY("decoy_dummy", 1, true);

    public final String id;
    /** 함정 터렛이 고를 때의 무게 */
    private final int weight;
    /** 함정 터렛의 좋은 함정 업그레이드로 더 자주 나오는 함정 */
    private final boolean fine;

    TrapKind(String id, int weight, boolean fine) {
        this.id = id;
        this.weight = weight;
        this.fine = fine;
    }

    public Item item() {
        return TrapsItems.TRAPS.get(this).get();
    }

    EntityType<?> type() {
        return TrapsEntities.TRAPS.get(this).get();
    }

    static TrapKind random(RandomSource random, int luck) {
        int total = 0;
        for (TrapKind kind : values()) total += kind.weight(luck);
        int roll = random.nextInt(total);
        for (TrapKind kind : values()) if ((roll -= kind.weight(luck)) < 0) return kind;
        return SPIKE;
    }

    private int weight(int luck) {
        return this.fine ? this.weight + luck : this.weight;
    }

    // ── 자리 ──

    static boolean isTrap(Entity entity) {
        return entity instanceof Trap || entity instanceof DecoyDummyEntity;
    }

    /** 이 칸에 놓인 함정 */
    @Nullable
    static Entity at(Level level, Vec3 tile) {
        AABB box = new AABB(tile.x - 0.45D, tile.y - 0.4D, tile.z - 0.45D, tile.x + 0.45D, tile.y + 0.6D, tile.z + 0.45D);
        List<Entity> found = level.getEntitiesOfClass(Entity.class, box, trap -> isTrap(trap) && trap.isAlive()
                && Math.abs(trap.getX() - tile.x) < 0.5D && Math.abs(trap.getZ() - tile.z) < 0.5D);
        return found.isEmpty() ? null : found.get(0);
    }

    /** 이 블록 위에 함정을 놓을 수 있으면 놓을 자리. 높이는 밟는 면입니다. */
    @Nullable
    static Vec3 floor(Level level, BlockPos pos) {
        if (!level.getFluidState(pos).isEmpty() || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return null;
        BlockPos below = pos.below();
        VoxelShape ground = level.getBlockState(below).getCollisionShape(level, below);
        double top = ground.max(Direction.Axis.Y);
        return ground.isEmpty() || top < 0.5D || top > 1.0D ? null : new Vec3(pos.getX() + 0.5D, below.getY() + top, pos.getZ() + 0.5D);
    }

    /** 이 칸의 위아래 두 칸 안에서 가장 가까운 바닥 */
    @Nullable
    static Vec3 floorNear(Level level, BlockPos pos) {
        for (int dy : new int[]{0, 1, -1, 2, -2}) {
            Vec3 floor = floor(level, pos.above(dy));
            if (floor != null) return floor;
        }
        return null;
    }
}
