package changmin.changmin_villager_turret.genie;

import changmin.changmin_villager_turret.genie.wish.Wish;
import changmin.changmin_villager_turret.screens.prop.ClipEntity;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** 램프에서 나온 지니의 모습. 무엇을 할지는 모두 램프가 정하고, 저장하지 않습니다. */
public class GenieEntity extends ClipEntity {

    private static final EntityDataAccessor<String> ORBS = SynchedEntityData.defineId(GenieEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> CHOSEN = SynchedEntityData.defineId(GenieEntity.class, EntityDataSerializers.INT);

    @Nullable
    private GenieLampEntity lamp;

    public GenieEntity(EntityType<? extends GenieEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    void bind(GenieLampEntity lamp) {
        this.lamp = lamp;
    }

    void show(String clip) {
        this.play(clip);
    }

    /** 떠 있는 소원 구슬의 모양. 몇 번째를 골랐는지는 아직이면 -1 */
    void setOrbs(List<Wish> wishes, int chosen) {
        this.entityData.set(ORBS, wishes.stream().map(wish -> wish.grade.look).collect(Collectors.joining(",")));
        this.entityData.set(CHOSEN, chosen);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ORBS, "");
        this.entityData.define(CHOSEN, -1);
    }

    @Override protected String firstClip() { return "emerge"; }
    @Override protected Set<String> loops() { return Set.of("idle", "present"); }

    public String[] orbs() { return this.entityData.get(ORBS).split(","); }
    public int chosenOrb() { return this.entityData.get(CHOSEN); }
    /** 지금 동작을 튼 뒤로 지난 초 */
    public float clipSeconds(float partialTick) { return (this.clipTicks() + partialTick) / 20.0F; }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && (this.lamp == null || this.lamp.isRemoved())) this.discard();
    }

    @Override public boolean isPickable() { return !this.isRemoved(); }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (this.level().isClientSide) return InteractionResult.SUCCESS;
        return this.lamp == null ? InteractionResult.PASS : this.lamp.interact(player, hand);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(1.0D);
    }
}
