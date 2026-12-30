package changmin.changmin_villager_turret.moth;

import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;

/** 달빛 등불. 둘레의 적을 꾀어내어 걸어오게 하고, 마지막에 터집니다. */
public class MothLanternEntity extends Entity {

    static final int RISE_TICKS = 18;
    public static final int BURST_TICKS = 100;
    /** 터지는 빛이 다 사라질 때 */
    private static final int LIFE_TICKS = 118;
    private static final double BURST_RADIUS = 3.6D;
    private static final double STEP = 0.11D;

    @Nullable
    private MothWitchEntity witch;
    private double damage;

    public MothLanternEntity(EntityType<? extends MothLanternEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static void raise(MothWitchEntity witch, Vec3 at) {
        MothLanternEntity lantern = new MothLanternEntity(MothEntities.LANTERN.get(), witch.level());
        lantern.witch = witch;
        lantern.damage = witch.lanternDamage();
        lantern.moveTo(at.x, at.y, at.z, witch.yBodyRot, 0.0F);
        witch.level().addFreshEntity(lantern);
        lantern.playSound(HeroSounds.MOTH_LANTERN.get(), 1.2F, 1.0F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel server)) return;
        if (this.tickCount >= RISE_TICKS && this.tickCount < BURST_TICKS) lure(server);
        if (this.tickCount == BURST_TICKS) burst(server);
        if (this.tickCount >= LIFE_TICKS) this.discard();
    }

    private void lure(ServerLevel server) {
        double range = MothConfig.LANTERN_RANGE.get();
        List<LivingEntity> near = Foes.around(server, this.position().add(0.0D, -2.0D, 0.0D), range, 6.0D, true);
        near.removeIf(foe -> Foes.isBoss(foe) || MothSleep.isAsleep(foe));
        near.sort(Comparator.comparingDouble(this::distanceToSqr));
        for (LivingEntity foe : near.subList(0, Math.min(near.size(), MothConfig.LANTERN_LIMIT.get()))) {
            Vec3 way = this.position().subtract(foe.position()).multiply(1.0D, 0.0D, 1.0D);
            double distance = way.length();
            Foes.hold(foe);
            foe.setYRot((float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0F);
            foe.setYHeadRot(foe.getYRot());
            if (distance > 1.5D) {
                // 등불 쪽으로 걷기. 떨어지는 속도는 그대로 둡니다
                foe.setDeltaMovement(way.x / distance * STEP, foe.getDeltaMovement().y, way.z / distance * STEP);
                foe.hurtMarked = true;
            }
        }
        if (this.tickCount % 24 == 0) this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 0.7F + this.tickCount * 0.006F);
        if (this.tickCount % 4 == 0) {
            server.sendParticles(MothDust.GOLD.get(), getX(), getY() + 1.5D, getZ(), 3, 1.6D, 0.8D, 1.6D, 0.0D);
        }
    }

    private void burst(ServerLevel server) {
        this.playSound(HeroSounds.MOTH_LANTERN_BURST.get(), 1.5F, 1.0F);
        MothDust.burst(server, this.position().add(0.0D, 1.4D, 0.0D), 120, 1.3D);
        for (LivingEntity foe : Foes.around(server, this.position().add(0.0D, -1.0D, 0.0D), BURST_RADIUS, 5.0D, true)) {
            Foes.hurt(foe, this, this.witch, this.damage);
            if (foe.isAlive() && !Foes.isBoss(foe)) Foes.fling(foe, this.position(), 0.5D, 0.32D);
        }
    }

    @Override public AABB getBoundingBoxForCulling() { return this.getBoundingBox().inflate(5.0D, 2.0D, 5.0D); }
    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isAttackable() { return false; }
}
