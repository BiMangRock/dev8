package changmin.changmin_villager_turret.feature.turret.trident_turret;

import software.bernie.geckolib.animatable.GeoEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.trail.Impact;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

/** 삼지창 터렛이 던지는 삼지창. 바닐라 삼지창과 규칙은 같고 새 모습으로 그립니다. */
public class TurretTridentEntity extends ThrownTrident implements GeoEntity {

    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");

    private static final RawAnimation STUCK = RawAnimation.begin().thenPlayAndHold("stuck");

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);

    public TurretTridentEntity(EntityType<? extends ThrownTrident> type, Level level) {
        super(type, level);
    }

    public TurretTridentEntity(Level level, LivingEntity shooter) {
        this(ModEntityTypes.TURRET_TRIDENT.get(), level);
        this.setOwner(shooter);
        this.setPos(shooter.getX(), shooter.getEyeY() - 0.1D, shooter.getZ());
    }

    public boolean isStuck() {
        return this.inGround;
    }

    /** 맞은 적의 발밑에서 물기둥이 솟게 합니다. */
    public void splash(Entity target) {
        Impact.WAVE.at(this.level(), target.position(), 0, Math.max(1.0D, Math.min(2.2D, target.getBbWidth() / 0.7D)));
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        this.splash(result.getEntity());
        super.onHitEntity(result);
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        Impact.SPLASH.at(this.level(), result.getLocation(), 0, 1.0D);
        super.onHitBlock(result);
    }

    // ── 날아가는 동작 ──
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar data) {
        data.add(new AnimationController<>(this, "main", 0, event -> {
            event.getController().setAnimation(this.inGround ? STUCK : FLY);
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
