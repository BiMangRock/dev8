package changmin.changmin_villager_turret.allies.staff;

import software.bernie.geckolib.animatable.GeoEntity;
import changmin.changmin_villager_turret.allies.AlliesConfig;
import changmin.changmin_villager_turret.allies.AlliesEntities;
import changmin.changmin_villager_turret.allies.gold.GoldRules;
import changmin.changmin_villager_turret.allies.gold.GoldenGround;
import org.joml.Vector3f;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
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
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.network.NetworkHooks;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

/** 황금 지팡이가 쏘는 빛. 땅에 맞으면 그 둘레가, 적에게 맞으면 그 적이 황금이 됩니다. */
public class GildBoltEntity extends ThrowableProjectile implements GeoEntity {

    private static final int LIFE_TICKS = 60;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final DustParticleOptions GLITTER = new DustParticleOptions(new Vector3f(0.98F, 0.85F, 0.39F), 0.8F);

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);

    public GildBoltEntity(EntityType<? extends GildBoltEntity> type, Level level) {
        super(type, level);
    }

    GildBoltEntity(Level level, LivingEntity shooter) {
        super(AlliesEntities.GILD_BOLT.get(), shooter, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            for (int i = 0; i < 2; i++) {
                this.level().addParticle(GLITTER, this.getRandomX(0.6D), this.getRandomY(), this.getRandomZ(0.6D), 0.0D, 0.0D, 0.0D);
            }
        } else if (this.tickCount >= LIFE_TICKS) {
            this.discard();
        }
    }

    /** 아군과 가축, 이미 굳은 몹은 그냥 지나갑니다. */
    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && GoldRules.isEnemy(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(this.level() instanceof ServerLevel server) || !(result.getEntity() instanceof LivingEntity target)) return;
        if (!GoldRules.gild(server, target, 0)) {
            target.hurt(this.damageSources().indirectMagic(this, this.getOwner()), AlliesConfig.STAFF_BOSS_DAMAGE.get().floatValue());
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level() instanceof ServerLevel server) {
            GoldenGround.spread(server, result.getBlockPos(), AlliesConfig.GROUND_RADIUS.get(), AlliesConfig.STAFF_GROUND_SECONDS.get() * 20);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(this.level() instanceof ServerLevel server)) return;
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()),
                result.getLocation().x, result.getLocation().y, result.getLocation().z, 30, 0.1D, 0.1D, 0.1D, 0.2D);
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 1.3F);
        this.playSound(SoundEvents.ARMOR_EQUIP_GOLD, 1.2F, 1.0F);
        this.discard();
    }

    @Override protected float getGravity() { return 0.0F; }
    @Override protected void defineSynchedData() {}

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
