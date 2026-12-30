package changmin.changmin_villager_turret.screens.flag;

import changmin.changmin_villager_turret.screens.prop.ClipEntity;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.Set;

/** 먼저 공격할 적을 따라다니는 표시 */
public class AttackMarkEntity extends ClipEntity {

    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(AttackMarkEntity.class, EntityDataSerializers.INT);

    public AttackMarkEntity(EntityType<? extends AttackMarkEntity> type, Level level) {
        super(type, level);
    }

    @Override protected String firstClip() { return "appear"; }
    @Override protected Set<String> loops() { return Set.of("hold"); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(TARGET, -1);
    }

    public void follow(LivingEntity target) {
        this.entityData.set(TARGET, target.getId());
        this.setPos(target.position());
    }

    /** 적이 쓰러졌을 때 */
    public void finish() {
        if (!this.clip().equals("hit")) this.play("hit");
    }

    @Override
    public void tick() {
        super.tick();
        Entity target = this.level().getEntity(this.entityData.get(TARGET));
        if (target != null) this.setPos(target.position());
        if (this.level().isClientSide) return;
        if (this.clip().equals("appear") && this.clipTicks() >= 14) this.play("hold");
        if (this.clip().equals("hit") && this.clipTicks() >= 10) this.discard();
        if (target == null && !this.clip().equals("hit")) this.discard();
    }

    @Override public boolean shouldBeSaved() { return false; }
}
