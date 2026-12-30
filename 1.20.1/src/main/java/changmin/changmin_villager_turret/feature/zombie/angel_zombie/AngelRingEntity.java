package changmin.changmin_villager_turret.feature.zombie.angel_zombie;

import software.bernie.geckolib.animatable.GeoEntity;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashSet;
import java.util.Set;

/**
 * 천사의 손바닥에서 나가는 충격파. 날아가는 쪽을 보고 선 고리가 곧게 나아가며 커집니다.
 * 고리가 지나간 적은 한 번씩만 맞고, 블록에 닿으면 사라집니다.
 */
public abstract class AngelRingEntity extends Projectile implements GeoEntity {

    /** 가장 오래 나는 시간(틱). tools/zombies/import_art.py의 LIFE와 같아야 합니다. */
    private static final int LIFE = 80;
    public static final int FADE = 6;
    private static final byte FADE_EVENT = 3;

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);
    private final Set<Integer> struck = new HashSet<>();
    private int age = 0;
    private int fade = 0;

    protected AngelRingEntity(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** 한 틱에 가는 거리(블록) */
    protected abstract double speed();

    protected abstract float damage();

    /** 날아간 거리(블록)에 따른 고리 반지름. 모델과 맞추려면 tools/zombies/import_art.py의 radius와 같아야 합니다. */
    static double radius(double travelled) {
        return 0.19D + 1.45D * (1.0D - Math.exp(-travelled / 5.0D));
    }

    /**
     * 손바닥에서 적의 몸 가운데로 쏩니다.
     *
     * @param palmHeight 발끝에서 손바닥까지의 높이(블록)
     */
    public void launch(LivingEntity angel, LivingEntity target, double palmHeight) {
        Vec3 flat = target.position().subtract(angel.position()).multiply(1.0D, 0.0D, 1.0D);
        Vec3 ahead = flat.lengthSqr() < 0.01D ? Vec3.directionFromRotation(0.0F, angel.yBodyRot) : flat.normalize();
        Vec3 palm = angel.position().add(ahead).add(0.0D, palmHeight, 0.0D);
        Vec3 way = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D).subtract(palm);
        if (way.lengthSqr() < 0.25D) way = ahead;
        this.setOwner(angel);
        this.setPos(palm);
        this.shoot(way.x, way.y, way.z, (float) this.speed(), 0.0F);
        this.level().addFreshEntity(this);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 from = this.position();
        Vec3 step = this.getDeltaMovement();
        this.setPos(from.x + step.x, from.y + step.y, from.z + step.z);
        this.age++;
        if (this.fade > 0) this.fade++;
        if (this.level().isClientSide) return;

        if (this.fade == 0) {
            strike(step);
            if (this.age >= LIFE - FADE || touchesBlock(from)) {
                this.fade = 1;
                this.level().broadcastEntityEvent(this, FADE_EVENT);
            }
        } else if (this.fade > FADE) {
            this.discard();
        }
    }

    private boolean touchesBlock(Vec3 from) {
        return this.level().clip(new ClipContext(from, this.position(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getType() != HitResult.Type.MISS;
    }

    /** 이번 틱에 고리가 훑고 지나간 적을 때립니다. */
    private void strike(Vec3 step) {
        double radius = radius(this.age * this.speed());
        Vec3 way = step.normalize();
        Entity owner = this.getOwner();
        Vec3 here = this.position();
        AABB area = new AABB(here, here.subtract(step)).inflate(radius + 0.3D);
        for (LivingEntity target : this.level().getEntitiesOfClass(LivingEntity.class, area)) {
            if (target == owner || !target.isAlive() || IZombieTribe.isZombieTribe(target) || this.struck.contains(target.getId())) continue;
            AABB box = target.getBoundingBox();
            Vec3 near = new Vec3(Mth.clamp(here.x, box.minX, box.maxX), Mth.clamp(here.y, box.minY, box.maxY), Mth.clamp(here.z, box.minZ, box.maxZ)).subtract(here);
            double along = near.dot(way);
            if (along > 0.3D || along < -step.length() - 0.3D || near.subtract(way.scale(along)).lengthSqr() > radius * radius) continue;
            this.struck.add(target.getId());
            target.hurt(owner instanceof LivingEntity living ? living.damageSources().mobAttack(living) : target.damageSources().magic(), this.damage());
            target.push(way.x * 0.5D, 0.1D, way.z * 0.5D);
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == FADE_EVENT) this.fade = 1;
        else super.handleEntityEvent(id);
    }

    /** 사라지는 동안 1에서 0으로 줄어드는 크기 */
    public float fadeScale(float partialTick) {
        return this.fade == 0 ? 1.0F : Mth.clamp(1.0F - (this.fade - 1 + partialTick) / FADE, 0.0F, 1.0F);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(3.0D);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar data) {
        data.add(new AnimationController<>(this, "main", 0, event -> {
            event.getController().setAnimation(RawAnimation.begin().thenPlayAndHold("play"));
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.factory;
    }
}
