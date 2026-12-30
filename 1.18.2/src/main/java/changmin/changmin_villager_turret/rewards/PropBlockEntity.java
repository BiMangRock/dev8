package changmin.changmin_villager_turret.rewards;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;

/** 장식 블록의 지금 동작. 서버가 {@link #play}를 부르면 근처 화면에서 그 동작을 한 번 틉니다. */
public class PropBlockEntity extends BlockEntity {

    public static final int CLIP_GET = 0;
    private static final String[] CLIPS = {"get"};
    private static final int EVENT_PLAY = 1;

    @Nullable
    private String clip;
    private long clipStart;

    protected PropBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static PropBlockEntity simple(BlockPos pos, BlockState state) {
        return new PropBlockEntity(RewardsModule.PROP_ENTITY.get(), pos, state);
    }

    /** 서버에서 부릅니다. */
    public void play(int clip) {
        if (this.level != null) this.level.blockEvent(this.worldPosition, this.getBlockState().getBlock(), EVENT_PLAY, clip);
    }

    @Override
    public boolean triggerEvent(int id, int value) {
        if (id != EVENT_PLAY || value < 0 || value >= CLIPS.length) return super.triggerEvent(id, value);
        this.playLocally(CLIPS[value]);
        return true;
    }

    protected void playLocally(String name) {
        this.clip = name;
        this.clipStart = this.level == null ? 0 : this.level.getGameTime();
    }

    /** 한 번 트는 동작. 없으면 null */
    @Nullable
    public String clip() {
        return this.clip;
    }

    public void clearClip() {
        this.clip = null;
    }

    /** 한 번 트는 동작이 시작되고 지난 시간(초) */
    public float clipSeconds(float partialTick) {
        return this.level == null ? 0.0F : (this.level.getGameTime() - this.clipStart + partialTick) / 20.0F;
    }

    /** 평소에 되풀이하는 동작 */
    public String baseClip() {
        return "idle";
    }

    /** 되풀이하는 동작의 시간(초). 나란히 세워도 똑같이 움직이지 않게 자리마다 어긋나게 합니다. */
    public float baseSeconds(float partialTick) {
        if (this.level == null) return 0.0F;
        int offset = Math.floorMod(this.worldPosition.hashCode() * 31, 240);
        return ((this.level.getGameTime() + offset) % 24000L + partialTick) / 20.0F;
    }

    /** 모델이 블록보다 크므로 블록이 화면 가장자리에 걸려도 사라지지 않게 넉넉히 잡습니다. */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(1.0D, 2.0D, 1.0D);
    }
}
