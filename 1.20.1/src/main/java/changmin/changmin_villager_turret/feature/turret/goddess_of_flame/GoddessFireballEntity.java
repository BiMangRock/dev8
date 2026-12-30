package changmin.changmin_villager_turret.feature.turret.goddess_of_flame;

import software.bernie.geckolib.animatable.GeoEntity;
import changmin.changmin_villager_turret.effects.ModParticles;
import changmin.changmin_villager_turret.api.ModSounds;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class GoddessFireballEntity extends ThrowableItemProjectile implements GeoEntity {

    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);
    /** 여신의 레벨만큼 더해지는 피해 */
    private float extraDamage;

    public GoddessFireballEntity(EntityType<? extends GoddessFireballEntity> type, Level level) {
        super(type, level);
    }

    public GoddessFireballEntity(Level level, LivingEntity shooter, float extraDamage) {
        super(ModEntityTypes.GODDESS_FIREBALL.get(), shooter, level);
        this.extraDamage = extraDamage;
    }

    @Override
    protected Item getDefaultItem() {
        // 별도의 geo/animation 모델 없이, 바닐라 화염구(Fire Charge) 아이템 렌더러를 상속하여 리소스 관리 최소화
        return Items.FIRE_CHARGE;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) {
            // 무한 비행을 방지하기 위해 5초(100틱) 후 소멸
            if (this.tickCount >= 100) {
                this.discard();
            }
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!this.level().isClientSide) {
            if (result.getEntity() instanceof LivingEntity target) {
                // 아군, 플레이어, 자신은 피해 대상에서 제외 (오사 차단)
                if (target == this.getOwner() || IAlly.isAllyEntity(target)) {
                    return;
                }

                // 좀비 진형만 공격 및 화염 피해 부여
                if (IZombieTribe.isZombieTribe(target)) {
                    boolean hurt = target.hurt(this.damageSources().thrown(this, this.getOwner()), 5.0F + this.extraDamage); // 5 데미지 가량 타격
                    if (hurt && this.getOwner() instanceof GoddessOfFlameEntity goddess) goddess.addXp(1);
                    target.setRemainingFireTicks(60); // 3초간 화염 유발
                    this.discard();
                }
            }
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide) {
            // 몹에 맞으면 맞은 위치가 발밑으로 오므로 몸 가운데에서 터뜨립니다.
            Vec3 at = result instanceof EntityHitResult hit ? hit.getEntity().getBoundingBox().getCenter() : result.getLocation();
            ((ServerLevel) this.level()).sendParticles(ModParticles.FLAME_BURST.get(), at.x, at.y, at.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            this.playSound(ModSounds.PROJECTILE_FIREBALL_HIT.get(), 0.8F, 1.0F);
            this.discard(); // 블록 충돌 시 소멸
        }
    }

    @Override
    protected float getGravity() {
        return 0.0F; // 무중력 비행 설정
    }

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
}
