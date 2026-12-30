package changmin.changmin_villager_turret.feature.zombie.zombie1;

import software.bernie.geckolib.animatable.GeoEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.world.entity.EntityType;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.Level;

public class ZombieBossArrow extends Arrow implements GeoEntity {

    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);
    private int ticksAlive = 0;
    private int maxLifeTicks = 100; // 💡 [추가] 기본 수명을 5초(100틱)로 설정 [2]

    public ZombieBossArrow(EntityType<? extends Arrow> type, Level level) {
        super(type, level);
    }

    public ZombieBossArrow(Level level, LivingEntity shooter) {
        super(ModEntityTypes.ZOMBIE_BOSS_ARROW.get(), level);
        this.setOwner(shooter);
        this.setPos(shooter.getX(), shooter.getEyeY() - 0.1D, shooter.getZ());
    }

    // 💡 [추가] 특정 특수 화살만 수명을 개별적으로 덮어쓸 수 있도록 세터 메서드 추가 [2]
    public void setMaxLifeTicks(int maxLifeTicks) {
        this.maxLifeTicks = maxLifeTicks;
    }

    @Override
    public void tick() {
        super.tick();

        // 서버 측에서 화살의 수명을 계산하여 지정된 수명이 되면 자동 폐기 처리합니다 [2]
        if (!this.level().isClientSide) {
            this.ticksAlive++;
            if (this.ticksAlive >= this.maxLifeTicks) { // 💡 [수정] 고정값이 아닌 유동적인 변수 기준으로 작동합니다 [2]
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
