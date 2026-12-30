package changmin.changmin_villager_turret.feature.turret.villager_turret;

import software.bernie.geckolib.animatable.GeoEntity;
import changmin.changmin_villager_turret.effects.ModParticles;
import changmin.changmin_villager_turret.api.ModSounds;
import net.minecraft.sounds.SoundEvent;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.world.entity.EntityType;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import changmin.changmin_villager_turret.config.TurretConfig;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.Level;

/**
 * 🏹 주민 터렛 전용 화살
 *
 * 예전에는 "turret_arrow", "poison_3" 같은 문자열 태그를 화살에 붙이고 맞을 때마다 parseInt로 다시 읽었습니다.
 * 이제는 필드로 바로 들고 다니므로 오타 위험과 문자열 파싱 비용이 사라집니다.
 *
 * 새 화살 모습으로 그리기 위해 바닐라 화살과 다른 엔티티 종류(turret_arrow)를 씁니다.
 *
 * 수명이 다하면 스스로 사라지므로, 월드 전체 엔티티를 1초마다 순회하던 정리 루프가 필요 없습니다.
 */
public class TurretArrow extends Arrow implements GeoEntity {

    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);

    /** 사격 모드: 0 일반, 1 부채꼴, 2 점사, 3 넉백, 4 동시 강공격 */
    private int shotMode = 0;
    private boolean passBlocks = false;
    private int poisonLevel = 0;
    private int witherLevel = 0;
    private int slownessLevel = 0;
    private int weaknessLevel = 0;
    private int maxLifeTicks = 200;

    public TurretArrow(EntityType<? extends Arrow> type, Level level) {
        super(type, level);
    }

    public TurretArrow(Level level, LivingEntity shooter) {
        super(ModEntityTypes.TURRET_ARROW.get(), level);
        this.setOwner(shooter);
        this.setPos(shooter.getX(), shooter.getEyeY() - 0.1D, shooter.getZ());
        this.maxLifeTicks = TurretConfig.arrowLifetime();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide && !this.inGround && this.tickCount > 1) {
            this.level().addParticle(ModParticles.ARROW_SPARK.get(), this.getX(), this.getY(), this.getZ(), 0.0D, 0.0D, 0.0D);
        }
        // 수명 초과 시 자동 소멸 (서버 전용)
        if (!this.level().isClientSide && this.tickCount > this.maxLifeTicks) {
            this.discard();
        }
    }

    // 넉백(3)·강공격(4) 화살은 맞힌 몹의 무적 시간을 리셋합니다.
    public boolean resetsInvulnerability() { return this.shotMode == 3 || this.shotMode == 4; }

    public int getShotMode() { return shotMode; }
    public void setShotMode(int shotMode) { this.shotMode = shotMode; }
    public boolean isPassBlocks() { return passBlocks; }
    public void setPassBlocks(boolean passBlocks) { this.passBlocks = passBlocks; }
    public int getPoisonLevel() { return poisonLevel; }
    public void setPoisonLevel(int poisonLevel) { this.poisonLevel = poisonLevel; }
    public int getWitherLevel() { return witherLevel; }
    public void setWitherLevel(int witherLevel) { this.witherLevel = witherLevel; }
    public int getSlownessLevel() { return slownessLevel; }
    public void setSlownessLevel(int slownessLevel) { this.slownessLevel = slownessLevel; }
    public int getWeaknessLevel() { return weaknessLevel; }
    public void setWeaknessLevel(int weaknessLevel) { this.weaknessLevel = weaknessLevel; }

    // 🛡️ 아군(플레이어·주민·터렛)은 맞히지 않고 그대로 통과합니다.
    @Override
    protected boolean canHitEntity(net.minecraft.world.entity.Entity entity) {
        return super.canHitEntity(entity) && !changmin.changmin_villager_turret.ally.IAlly.isAllyEntity(entity);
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

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return ModSounds.PROJECTILE_ARROW_HIT.get();
    }
}
