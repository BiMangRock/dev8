package changmin.changmin_villager_turret.feature.turret.lightning_wizard;

import software.bernie.geckolib.animatable.GeoEntity;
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
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

/** 번개탄에 맞은 대상 몸에 잠깐 흐르는 전기. 보이기만 하고 피해는 주지 않으며 저장되지 않습니다. */
public class LightningShockEntity extends Entity implements GeoEntity {

    /** 도안 길이 1.3초 */
    private static final int LIFE_TICKS = 25;
    private static final RawAnimation PLAY = RawAnimation.begin().thenPlayAndHold("play");
    private static final EntityDataAccessor<Integer> VICTIM = SynchedEntityData.defineId(LightningShockEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);

    public LightningShockEntity(EntityType<? extends LightningShockEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void attach(LivingEntity victim) {
        LightningShockEntity shock = new LightningShockEntity(ModEntityTypes.LIGHTNING_SHOCK.get(), victim.level());
        shock.entityData.set(VICTIM, victim.getId());
        shock.setPos(victim.position());
        victim.level().addFreshEntity(shock);
    }

    @Override
    public void tick() {
        super.tick();
        Entity victim = this.level().getEntity(this.entityData.get(VICTIM));
        if (victim != null) this.setPos(victim.position());
        if (!this.level().isClientSide && this.tickCount >= LIFE_TICKS) this.discard();
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(VICTIM, 0);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar data) {
        data.add(new AnimationController<>(this, "main", 0, event -> {
            event.getController().setAnimation(PLAY);
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.factory;
    }
}
