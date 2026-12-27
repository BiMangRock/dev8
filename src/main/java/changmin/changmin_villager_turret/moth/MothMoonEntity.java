package changmin.changmin_villager_turret.moth;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/**
 * 궁극기 보름달. 차오른 달이 나방 날개를 펼치고, 나방 떼를 쏟은 뒤 날갯짓과 함께 달빛 기둥을 내리꽂습니다.
 * 그림은 client/MoonShow가 그리고, 여기서는 그림의 때에 맞춰 피해를 줍니다.
 */
public class MothMoonEntity extends Entity {

    /** 도안의 때(초) */
    public static final double BEAM = 2.5D;
    public static final double GONE = 3.55D;
    public static final double END = 6.0D;
    /** 달빛이 닿는 반지름(블록) */
    public static final double RADIUS = 78.0D / 16.0D;
    private static final int SWARM_FROM = 26;
    private static final int SWARM_TO = 46;
    private static final int BEAM_TICK = 52;

    @Nullable
    private MothWitchEntity witch;
    private double power = 1.0D;

    public MothMoonEntity(EntityType<? extends MothMoonEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    static void rise(MothWitchEntity witch, Vec3 at) {
        MothMoonEntity moon = new MothMoonEntity(MothEntities.MOON.get(), witch.level);
        moon.witch = witch;
        moon.power = witch.moonPower();
        moon.moveTo(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(at.z - witch.getZ(), at.x - witch.getX())) - 90.0F, 0.0F);
        witch.level.addFreshEntity(moon);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level instanceof ServerLevel server)) return;
        int t = this.tickCount;
        if (t == 1) sound(SoundEvents.BEACON_ACTIVATE, 1.6F, 0.8F);
        if (t <= 17 && t % 2 == 1) sound(SoundEvents.AMETHYST_BLOCK_CHIME, 2.0F, 0.7F + t * 0.06F);
        if (t == 17 || t == 42) sound(SoundEvents.PHANTOM_FLAP, 2.4F, 0.6F);
        if (t == 40) sound(SoundEvents.BEACON_POWER_SELECT, 1.6F, 1.5F);
        if (t < BEAM_TICK && t % 5 == 1) {
            for (LivingEntity foe : foes(server)) foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 5, false, false));
        }
        if (t >= SWARM_FROM && t <= SWARM_TO && (t - SWARM_FROM) % 4 == 0) {
            for (LivingEntity foe : foes(server)) {
                // 달빛 기둥이 내리기 전에 달빛 밖으로 밀려나지 않게 합니다
                Vec3 speed = foe.getDeltaMovement();
                Foes.hurt(foe, this, this.witch, MothConfig.MOON_SWARM_DAMAGE.get() * this.power);
                foe.setDeltaMovement(speed);
                MothChainEntity.echo(foe);
                MothDust.burst(server, MothShotEntity.chest(foe), 8, 0.25D);
            }
            sound(SoundEvents.AMETHYST_BLOCK_HIT, 1.4F, 1.3F);
        }
        if (t == BEAM_TICK) strike(server);
        if (t == (int) (GONE * 20.0D)) {
            sound(SoundEvents.AMETHYST_CLUSTER_BREAK, 2.0F, 0.7F);
            sound(SoundEvents.PHANTOM_FLAP, 1.6F, 1.6F);
        }
        if (t >= END * 20.0D) this.discard();
    }

    private void strike(ServerLevel server) {
        sound(SoundEvents.GENERIC_EXPLODE, 1.6F, 0.7F);
        sound(SoundEvents.TRIDENT_THUNDER, 0.8F, 1.7F);
        sound(SoundEvents.AMETHYST_BLOCK_BREAK, 2.0F, 0.6F);
        MothDust.burst(server, this.position().add(0.0D, 0.6D, 0.0D), 30, 2.0D);
        for (LivingEntity foe : foes(server)) {
            double edge = Math.min(1.0D, foe.position().subtract(this.position()).horizontalDistance() / RADIUS);
            Foes.hurt(foe, this, this.witch, MothConfig.MOON_BEAM_DAMAGE.get() * this.power * (1.0D - 0.4D * edge));
            if (foe.isAlive() && !Foes.isBoss(foe)) Foes.fling(foe, this.position(), 0.55D, 0.42D);
        }
    }

    private java.util.List<LivingEntity> foes(ServerLevel server) {
        return Foes.around(server, this.position().add(0.0D, -1.0D, 0.0D), RADIUS, 7.0D, true);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.playSound(sound, volume, pitch);
    }

    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 96.0D * 96.0D; }
    @Override public AABB getBoundingBoxForCulling() { return this.getBoundingBox().inflate(8.0D, 12.0D, 8.0D); }
    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public Packet<?> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isAttackable() { return false; }
}
