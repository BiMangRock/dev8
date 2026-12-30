package changmin.changmin_villager_turret.feature.turret.lightning_wizard;

import software.bernie.geckolib.animatable.GeoEntity;
import changmin.changmin_villager_turret.effects.ModParticles;
import changmin.changmin_villager_turret.api.ModSounds;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.registry.ModEffects;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

public class LightningProjectileEntity extends AbstractArrow implements GeoEntity {

    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);

    public LightningProjectileEntity(EntityType<? extends AbstractArrow> type, Level level) {
        super(type, level);
    }

    public LightningProjectileEntity(Level level, LivingEntity shooter) {
        super(ModEntityTypes.LIGHTNING_PROJECTILE.get(), shooter, level);
        this.setNoGravity(true); // 마법 탄환처럼 일직선 비행
    }

    @Override
    protected ItemStack getPickupItem() {
        return new ItemStack(Items.AIR); // 화살 아이템 주울 수 없음
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            // 전기 불꽃 꼬리
            this.level().addParticle((this.tickCount % 2 == 0 ? ModParticles.LIGHTNING_SPARK : ModParticles.LIGHTNING_GLOW).get(), this.getX(), this.getY() + 0.1D, this.getZ(), 0.0D, 0.0D, 0.0D);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity();
        if (!this.level().isClientSide) {
            Entity owner = this.getOwner();
            if (target instanceof LivingEntity livingTarget) {
                // 아군 오사 방지
                if (owner instanceof IAlly && IAlly.isAllyEntity(livingTarget)) { // 플레이어·주민 포함
                    this.discard();
                    return;
                }

                // 피해 가하기
                livingTarget.hurt(this.damageSources().indirectMagic(this, owner == null ? this : owner), 6.0F);

                // 마법사 정보 기반 기절 시간 및 궁극기 쿨타임 단축 적용
                int stunDuration = 40; // 기본 2초
                if (owner instanceof LightningWizardEntity wizard) {
                    stunDuration += wizard.getStunDurationLevel() * 10; // 레벨당 0.5초 증가
                    wizard.reduceUltCooldown(60); // 적중 성공 시 궁극기 대기 시간 3초 감소!
                }

                // 기절 포션 효과 주입
                livingTarget.addEffect(new MobEffectInstance(ModEffects.STUN.get(), stunDuration));

                // 맞은 대상 몸에 전기가 흐름
                LightningShockEntity.attach(livingTarget);

                // 적중 이펙트 터뜨리기
                if (this.level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ModParticles.LIGHTNING_BURST.get(), livingTarget.getX(), livingTarget.getY(0.6D), livingTarget.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
                }
                this.playSound(ModSounds.PROJECTILE_LIGHTNING_HIT.get(), 1.0F, 1.0F);
            }
            this.discard();
        }
    }

    // 땅이나 벽에 맞으면 화살처럼 박히지 않고 불꽃을 튀기며 사라집니다.
    @Override
    protected void onHitBlock(BlockHitResult result) {
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ModParticles.LIGHTNING_SPARK.get(), result.getLocation().x, result.getLocation().y, result.getLocation().z, 5, 0.2D, 0.2D, 0.2D, 0.05D);
            this.discard();
        }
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
