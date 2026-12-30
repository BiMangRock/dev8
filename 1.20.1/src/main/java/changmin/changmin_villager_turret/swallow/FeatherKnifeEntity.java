package changmin.changmin_villager_turret.swallow;

import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/** 던진 깃털 단검. 적을 쫓아가 박히고, 잠시 박혀 있다가 깃털이 되어 흩어집니다. */
public class FeatherKnifeEntity extends Entity {

    private static final EntityDataAccessor<Float> YAW = SynchedEntityData.defineId(FeatherKnifeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PITCH = SynchedEntityData.defineId(FeatherKnifeEntity.class, EntityDataSerializers.FLOAT);
    private static final double SPEED = 1.5D;
    private static final int FLIGHT_LIMIT = 40;
    private static final int STUCK_TICKS = 12;

    @Nullable
    private NightSwallowEntity hero;
    @Nullable
    private LivingEntity target;
    private Vec3 way = Vec3.ZERO;
    private double damage;
    private int flown;
    private int stuck;
    private Vec3 wound = Vec3.ZERO;

    public FeatherKnifeEntity(EntityType<? extends FeatherKnifeEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static void toss(NightSwallowEntity hero, Vec3 from, LivingEntity target) {
        FeatherKnifeEntity knife = new FeatherKnifeEntity(SwallowEntities.KNIFE.get(), hero.level());
        knife.hero = hero;
        knife.target = target;
        knife.damage = hero.knifeDamage();
        knife.setPos(from);
        knife.aim(chest(target).subtract(from));
        hero.level().addFreshEntity(knife);
    }

    static Vec3 chest(LivingEntity target) {
        return target.position().add(0.0D, target.getBbHeight() * 0.7D, 0.0D);
    }

    private void aim(Vec3 to) {
        if (to.lengthSqr() < 1.0E-4D) return;
        this.way = to.normalize();
        this.entityData.set(YAW, SwallowLeap.yaw(this.way));
        this.entityData.set(PITCH, (float) (-Math.asin(Mth.clamp(this.way.y, -1.0D, 1.0D)) * Mth.RAD_TO_DEG));
    }

    public float aimYaw() { return this.entityData.get(YAW); }
    public float aimPitch() { return this.entityData.get(PITCH); }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;
        if (this.hero == null || this.target == null) {
            this.discard();
            return;
        }
        if (this.stuck > 0) {
            if (--this.stuck == 0 || !this.target.isAlive()) this.discard();
            else this.setPos(this.target.position().add(this.wound));
            return;
        }
        if (!this.target.isAlive() || ++this.flown > FLIGHT_LIMIT) {
            this.discard();
            return;
        }
        Vec3 left = chest(this.target).subtract(this.position());
        aim(left);
        double stop = SPEED + this.target.getBbWidth() * 0.5D;
        if (left.length() > stop) {
            this.setPos(this.position().add(this.way.scale(SPEED)));
            return;
        }
        // 칼날이 몸에 반쯤 박힌 자리
        this.setPos(chest(this.target).subtract(this.way.scale(this.target.getBbWidth() * 0.5D + 0.2D)));
        this.wound = this.position().subtract(this.target.position());
        this.stuck = STUCK_TICKS;
        if (Foes.isEnemy(this.target)) Foes.hurt(this.target, this, this.hero, this.damage);
        this.playSound(HeroSounds.SWALLOW_CUT.get(), 0.5F, 1.25F);
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        SwallowFeather.scatter(this.level(), this.position(), 4, 0.12D);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(YAW, 0.0F);
        this.entityData.define(PITCH, 0.0F);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isAttackable() { return false; }
}
