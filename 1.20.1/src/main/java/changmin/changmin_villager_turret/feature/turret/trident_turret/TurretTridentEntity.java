package changmin.changmin_villager_turret.feature.turret.trident_turret;

import software.bernie.geckolib.animatable.GeoEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

/** 삼지창 터렛이 던지는 삼지창. 바닐라 삼지창과 규칙은 같고 새 모습으로 그립니다. */
public class TurretTridentEntity extends ThrownTrident implements GeoEntity {

    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);

    public TurretTridentEntity(EntityType<? extends ThrownTrident> type, Level level) {
        super(type, level);
    }

    public TurretTridentEntity(Level level, LivingEntity shooter) {
        this(ModEntityTypes.TURRET_TRIDENT.get(), level);
        this.setOwner(shooter);
        this.setPos(shooter.getX(), shooter.getEyeY() - 0.1D, shooter.getZ());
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

    /** 바닐라 삼지창이 맞는 소리를 이 모드의 소리로 바꿉니다. */
    @Override
    public void playSound(SoundEvent sound, float volume, float pitch) {
        super.playSound(sound == SoundEvents.TRIDENT_HIT ? ModSounds.PROJECTILE_TRIDENT_HIT.get() : sound, volume, pitch);
    }
}
