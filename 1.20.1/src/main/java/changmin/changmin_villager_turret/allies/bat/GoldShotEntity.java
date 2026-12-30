package changmin.changmin_villager_turret.allies.bat;

import software.bernie.geckolib.animatable.GeoEntity;
import changmin.changmin_villager_turret.allies.AlliesEntities;
import changmin.changmin_villager_turret.allies.gold.GoldRules;
import org.joml.Vector3f;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.Comparator;

/** 황금 박쥐가 뱉는 금. 노린 적을 따라갑니다. 큰 금화는 한 번 더 튀고, 자수정 창은 둘레의 적까지 굳힙니다. */
public class GoldShotEntity extends ThrowableProjectile implements GeoEntity {

    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(GoldShotEntity.class, EntityDataSerializers.INT);
    private static final double SPEED = 0.62D;
    private static final int LIFE_TICKS = 80;
    private static final double BOUNCE_RANGE = 8.0D;
    private static final double BLAST_RANGE = 3.1D;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final DustParticleOptions GOLD_DUST = new DustParticleOptions(new Vector3f(0.98F, 0.85F, 0.39F), 0.7F);
    private static final DustParticleOptions VIOLET_DUST = new DustParticleOptions(new Vector3f(0.69F, 0.42F, 0.95F), 0.8F);

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);
    @Nullable
    private LivingEntity target;
    private int bounces = 0;

    public GoldShotEntity(EntityType<? extends GoldShotEntity> type, Level level) {
        super(type, level);
    }

    GoldShotEntity(Level level, GoldenBatEntity bat, BatStage stage, LivingEntity target) {
        super(AlliesEntities.GOLD_SHOT.get(), bat, level);
        this.entityData.set(STAGE, stage.ordinal());
        this.target = target;
        this.bounces = stage == BatStage.CROWNED ? 1 : 0;
    }

    public BatStage stage() {
        return BatStage.byIndex(this.entityData.get(STAGE));
    }

    void aim() {
        if (this.target == null || !this.target.isAlive()) return;
        Vec3 way = this.target.position().add(0.0D, this.target.getBbHeight() * 0.55D, 0.0D).subtract(this.position());
        this.shoot(way.x, way.y, way.z, (float) SPEED, 0.0F);
    }

    @Override
    public void tick() {
        if (!this.level().isClientSide) aim();
        super.tick();
        if (this.level().isClientSide) {
            boolean violet = stage() == BatStage.AMETHYST && this.random.nextBoolean();
            this.level().addParticle(violet ? VIOLET_DUST : GOLD_DUST, this.getRandomX(0.5D), this.getRandomY(), this.getRandomZ(0.5D), 0.0D, 0.0D, 0.0D);
        } else if (this.tickCount >= LIFE_TICKS) {
            this.discard();
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && GoldRules.isEnemy(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(this.level() instanceof ServerLevel server) || !(result.getEntity() instanceof LivingEntity victim)) return;
        burst(server);
        if (stage() == BatStage.AMETHYST) {
            for (LivingEntity near : server.getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(BLAST_RANGE),
                    e -> e != victim && GoldRules.isEnemy(e) && e.distanceTo(victim) <= BLAST_RANGE)) touch(near);
        }
        touch(victim);
        LivingEntity next = this.bounces > 0 ? nextTarget(victim) : null;
        if (next == null) {
            this.discard();
            return;
        }
        this.bounces--;
        this.target = next;
        aim();
    }

    private void touch(LivingEntity victim) {
        if (!(this.getOwner() instanceof GoldenBatEntity bat) || bat.gild(victim)) return;
        victim.hurt(this.damageSources().mobProjectile(this, bat), bat.bossDamage());
    }

    @Nullable
    private LivingEntity nextTarget(LivingEntity last) {
        return this.level().getEntitiesOfClass(LivingEntity.class, last.getBoundingBox().inflate(BOUNCE_RANGE),
                        e -> e != last && GoldRules.isEnemy(e) && last.hasLineOfSight(e)).stream()
                .min(Comparator.comparingDouble(last::distanceToSqr)).orElse(null);
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!(this.level() instanceof ServerLevel server)) return;
        burst(server);
        this.discard();
    }

    private void burst(ServerLevel server) {
        boolean amethyst = stage() == BatStage.AMETHYST;
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()),
                this.getX(), this.getY(), this.getZ(), amethyst ? 30 : 10, 0.1D, 0.1D, 0.1D, 0.2D);
        if (amethyst) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()),
                    this.getX(), this.getY(), this.getZ(), 40, 0.6D, 0.4D, 0.6D, 0.3D);
            this.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.5F, 0.8F);
        }
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.4F);
    }

    @Override protected float getGravity() { return 0.0F; }
    @Override protected void defineSynchedData() { this.entityData.define(STAGE, 0); }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar data) {
        data.add(new AnimationController<>(this, "main", 0, event -> {
            event.getController().setAnimation(IDLE);
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.factory;
    }
}
