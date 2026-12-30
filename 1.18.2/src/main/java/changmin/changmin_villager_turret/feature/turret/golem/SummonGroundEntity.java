package changmin.changmin_villager_turret.feature.turret.golem;

import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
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

/** 수호 철골렘이 솟아날 때 갈라져 열리는 땅. 보이기만 하는 효과이고 저장되지 않습니다. */
public class SummonGroundEntity extends Entity implements IAnimatable {

    /** 도안 길이 3.8초 */
    private static final int LIFE_TICKS = 75;
    private static final AnimationBuilder OPEN = new AnimationBuilder().addAnimation("open", EDefaultLoopTypes.HOLD_ON_LAST_FRAME);

    private final AnimationFactory factory = GeckoLibUtil.createFactory(this);

    public SummonGroundEntity(EntityType<? extends SummonGroundEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static void open(Entity golem) {
        SummonGroundEntity ground = new SummonGroundEntity(ModEntityTypes.SUMMON_GROUND.get(), golem.level);
        ground.moveTo(golem.getX(), golem.getY(), golem.getZ(), golem.getYRot(), 0.0F);
        golem.level.addFreshEntity(ground);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level.isClientSide && this.tickCount >= LIFE_TICKS) this.discard();
    }

    @Override
    protected void defineSynchedData() {}

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public Packet<?> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimationData data) {
        data.addAnimationController(new AnimationController<>(this, "main", 0, event -> {
            event.getController().setAnimation(OPEN);
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimationFactory getFactory() {
        return this.factory;
    }
}
