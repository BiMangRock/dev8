package changmin.changmin_villager_turret.feature.turret.golem;

import software.bernie.geckolib.animatable.GeoEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

/** 수호 철골렘이 솟아날 때 갈라져 열리는 땅. 보이기만 하는 효과이고 저장되지 않습니다. */
public class SummonGroundEntity extends Entity implements GeoEntity {

    /** 도안 길이 3.8초 */
    private static final int LIFE_TICKS = 75;
    private static final RawAnimation OPEN = RawAnimation.begin().thenPlayAndHold("open");

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);

    public SummonGroundEntity(EntityType<? extends SummonGroundEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static void open(Entity golem) {
        SummonGroundEntity ground = new SummonGroundEntity(ModEntityTypes.SUMMON_GROUND.get(), golem.level());
        ground.moveTo(golem.getX(), golem.getY(), golem.getZ(), golem.getYRot(), 0.0F);
        golem.level().addFreshEntity(ground);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.tickCount >= LIFE_TICKS) this.discard();
    }

    @Override
    protected void defineSynchedData() {}

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar data) {
        data.add(new AnimationController<>(this, "main", 0, event -> {
            event.getController().setAnimation(OPEN);
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.factory;
    }
}
