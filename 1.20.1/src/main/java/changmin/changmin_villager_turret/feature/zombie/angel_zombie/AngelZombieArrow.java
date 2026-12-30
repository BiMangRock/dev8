package changmin.changmin_villager_turret.feature.zombie.angel_zombie;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.Level;

public class AngelZombieArrow extends Arrow implements GeoEntity {

    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);
    // 레지스트리 등록을 위한 생성자
    public AngelZombieArrow(EntityType<? extends Arrow> type, Level level) {
        super(type, level);
    }

    // 소환 시 사용할 생성자
    public AngelZombieArrow(Level level, LivingEntity shooter) {
        super(ModEntityTypes.ANGEL_ZOMBIE_ARROW.get(), level);
        this.setOwner(shooter);
        this.setPos(shooter.getX(), shooter.getEyeY() - 0.1D, shooter.getZ());
    }

    @Override
    public void tick() {
        super.tick();
        // 서버 측에서 100틱(5초) 지나면 삭제
        if (!this.level().isClientSide) {
            if (this.tickCount >= 100) {
                this.discard();
            }
        }
    }

    // ── 날아가는 동작 ──
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar data) {
        data.add(new AnimationController<>(this, "main", 0, event -> {
            event.getController().setAnimation(FLY);
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.factory;
    }
}
