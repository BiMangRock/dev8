package changmin.changmin_villager_turret.genie.wish;

import changmin.changmin_villager_turret.genie.GenieConfig;
import changmin.changmin_villager_turret.genie.GenieModule;
import changmin.changmin_villager_turret.genie.GeniePropEntity;
import changmin.changmin_villager_turret.screens.prop.ClipEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Set;
import java.util.UUID;

/** 금화 비를 내리는 구름. 남은 보물을 저장하므로 도중에 나갔다 와도 마저 내립니다. */
public class TreasureCloudEntity extends ClipEntity {

    private static final int GROW = 16;
    private static final int RAIN_TICKS = 100;
    private static final double WIDE = 5.0D;
    private static final double DEEP = 2.4D;
    private static final double LOWEST = 2.5D;

    private int nuggets;
    private int ingots;
    private int emeralds;
    /** 한 틱에 떨어질 수 */
    private double pace;
    private double due;
    @Nullable
    private UUID owner;

    public TreasureCloudEntity(EntityType<? extends TreasureCloudEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static void summon(ServerLevel level, Vec3 pos, @Nullable Player owner) {
        TreasureCloudEntity cloud = new TreasureCloudEntity(GenieModule.CLOUD.get(), level);
        cloud.nuggets = GenieConfig.RAIN_NUGGETS.get();
        cloud.ingots = GenieConfig.RAIN_INGOTS.get();
        cloud.emeralds = GenieConfig.RAIN_EMERALDS.get();
        cloud.pace = cloud.left() / (double) RAIN_TICKS;
        cloud.owner = owner == null ? null : owner.getUUID();
        cloud.setPos(underCeiling(level, pos));
        level.addFreshEntity(cloud);
    }

    /** 지붕이 낮으면 그 아래에 뜹니다. */
    private static Vec3 underCeiling(ServerLevel level, Vec3 pos) {
        Vec3 from = pos.add(0.0D, LOWEST - 6.5D, 0.0D);
        HitResult hit = level.clip(new ClipContext(from, pos.add(0.0D, 1.0D, 0.0D), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        return hit.getType() == HitResult.Type.MISS ? pos : hit.getLocation().subtract(0.0D, 1.0D, 0.0D);
    }

    @Override protected String firstClip() { return "idle"; }
    @Override protected Set<String> loops() { return Set.of("idle"); }

    /** 피어오르는 크기 0~1 */
    public float grown(float partialTick) {
        return Math.min(1.0F, (this.tickCount + partialTick) / GROW);
    }

    private int left() {
        return this.nuggets + this.ingots + this.emeralds;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level) || this.tickCount <= GROW) return;
        for (this.due += this.pace; this.due >= 1.0D && this.left() > 0; this.due--) {
            Vec3 from = this.position().add((this.random.nextDouble() - 0.5D) * WIDE, -0.3D, (this.random.nextDouble() - 0.5D) * DEEP);
            TreasureEntity.drop(level, from, new ItemStack(this.next()), this.owner);
        }
        if (this.left() == 0) {
            GeniePropEntity.poof(level, this.position().add(0.0D, 0.2D, 0.0D), 2.2F);
            this.discard();
        }
    }

    private Item next() {
        int roll = this.random.nextInt(this.left());
        if (roll < this.nuggets) {
            this.nuggets--;
            return Items.GOLD_NUGGET;
        }
        if (roll < this.nuggets + this.ingots) {
            this.ingots--;
            return Items.GOLD_INGOT;
        }
        this.emeralds--;
        return Items.EMERALD;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(2.0D);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Nuggets", this.nuggets);
        tag.putInt("Ingots", this.ingots);
        tag.putInt("Emeralds", this.emeralds);
        tag.putDouble("Pace", this.pace);
        if (this.owner != null) tag.putUUID("Owner", this.owner);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.nuggets = tag.getInt("Nuggets");
        this.ingots = tag.getInt("Ingots");
        this.emeralds = tag.getInt("Emeralds");
        this.pace = tag.getDouble("Pace");
        if (tag.hasUUID("Owner")) this.owner = tag.getUUID("Owner");
    }
}
