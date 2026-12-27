package changmin.changmin_villager_turret.feature.turret.lightning_wizard;

import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType.EDefaultLoopTypes;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.util.GeckoLibUtil;

/** 번개탄에 맞은 대상 몸에 잠깐 흐르는 전기. 보이기만 하고 피해는 주지 않으며 저장되지 않습니다. */
public class LightningShockEntity extends Entity implements IAnimatable {

    /** 도안 길이 1.3초 */
    private static final int LIFE_TICKS = 25;
    private static final AnimationBuilder PLAY = new AnimationBuilder().addAnimation("play", EDefaultLoopTypes.HOLD_ON_LAST_FRAME);
    private static final EntityDataAccessor<Integer> VICTIM = SynchedEntityData.defineId(LightningShockEntity.class, EntityDataSerializers.INT);

    private final AnimationFactory factory = GeckoLibUtil.createFactory(this);

    public LightningShockEntity(EntityType<? extends LightningShockEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void attach(LivingEntity victim) {
        LightningShockEntity shock = new LightningShockEntity(ModEntityTypes.LIGHTNING_SHOCK.get(), victim.level);
        shock.entityData.set(VICTIM, victim.getId());
        shock.setPos(victim.position());
        victim.level.addFreshEntity(shock);
    }

    @Override
    public void tick() {
        super.tick();
        Entity victim = this.level.getEntity(this.entityData.get(VICTIM));
        if (victim != null) this.setPos(victim.position());
        if (!this.level.isClientSide && this.tickCount >= LIFE_TICKS) this.discard();
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(VICTIM, 0);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public Packet<?> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimationData data) {
        data.addAnimationController(new AnimationController<>(this, "main", 0, event -> {
            event.getController().setAnimation(PLAY);
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimationFactory getFactory() {
        return this.factory;
    }
}
